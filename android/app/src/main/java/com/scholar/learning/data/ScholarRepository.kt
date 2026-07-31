package com.scholar.learning.data

import android.content.Context
import androidx.room.withTransaction
import com.scholar.learning.data.db.ChatDao
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.llm.ChatMessageDto
import com.scholar.learning.data.llm.LlmClient
import com.scholar.learning.data.llm.ProviderPreset
import com.scholar.learning.data.llm.ProviderPresets
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.Difficulty
import com.scholar.learning.data.model.GeneratedBlock
import com.scholar.learning.data.model.GeneratedCourse
import com.scholar.learning.data.model.GeneratedLesson
import com.scholar.learning.data.model.GeneratedModule
import com.scholar.learning.data.model.LessonEntity
import com.scholar.learning.data.model.NodeState
import com.scholar.learning.data.model.NodeType
import com.scholar.learning.data.model.ReviewItemEntity
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

/**
 * ScholarRepository — single facade over Room + DataStore + LLM client.
 * Fresh-start storage (discovery decision 4); hybrid providers (decision 3).
 */
class ScholarRepository(
    private val context: Context,
    private val db: ScholarDatabase = ScholarDatabase.get(context),
    private val prefs: ScholarPrefs = ScholarPrefs(context),
    private val chatDao: ChatDao? = null,
    private val llm: LlmClient = LlmClient(),
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    // Injectable chat DAO seam (tests simulate persist failures); default = real.
    private val chat: ChatDao = chatDao ?: db.chatDao()

    // ── Courses ──────────────────────────────────────────────────────────────
    fun observeCourses(): Flow<List<CourseEntity>> = db.courseDao().observeAll()
    fun observeCourse(id: Long): Flow<CourseEntity?> = db.courseDao().observeById(id)
    suspend fun getCourse(id: Long): CourseEntity? = db.courseDao().getById(id)
    fun observeCompleted(): Flow<List<CourseEntity>> = db.courseDao().observeCompleted()
    fun observeLessons(courseId: Long): Flow<List<LessonEntity>> = db.lessonDao().observeForCourse(courseId)
    suspend fun getLesson(lessonId: Long): LessonEntity? = db.lessonDao().getById(lessonId)

    // ── Review ───────────────────────────────────────────────────────────────
    fun observeReviewDue(): Flow<List<ReviewItemEntity>> = db.reviewDao().observeDue(System.currentTimeMillis())
    fun observeWeakAreas(): Flow<List<ReviewItemEntity>> = db.reviewDao().observeWeak()
    fun observeMastered(): Flow<List<ReviewItemEntity>> = db.reviewDao().observeMastered()

    suspend fun reviewDueNow(): List<ReviewItemEntity> = db.reviewDao().due(System.currentTimeMillis())

    /** SM-2 grade: quality 0-3 (again/hard/good/easy) → interval + ease update. */
    suspend fun gradeReview(itemId: Long, quality: Int) {
        val item = db.reviewDao().getById(itemId) ?: return
        val now = System.currentTimeMillis()
        val intervalDays = when {
            quality <= 0 -> 0 // again → due immediately
            quality == 1 -> item.intervalDays.coerceAtLeast(1)
            quality == 2 -> (item.intervalDays * 2).coerceAtLeast(1)
            else -> (item.intervalDays * 3).coerceAtLeast(2)
        }
        db.reviewDao().grade(itemId, quality, intervalDays, now + intervalDays * 86_400_000L, now)
    }

    suspend fun gradeReview(itemId: Long, confidence: Int, intervalDays: Int) {
        val now = System.currentTimeMillis()
        db.reviewDao().grade(itemId, confidence, intervalDays, now + intervalDays * 86_400_000L, now)
    }

    suspend fun addReviewItem(item: ReviewItemEntity) = db.reviewDao().upsert(item)

    // ── Chat ─────────────────────────────────────────────────────────────────
    fun observeChat(): Flow<List<com.scholar.learning.data.model.ChatMessageEntity>> = chat.observeRecent()

    suspend fun saveChatMessage(role: String, content: String, courseId: Long? = null, lessonId: Long? = null) {
        chat.insert(
            com.scholar.learning.data.model.ChatMessageEntity(
                role = role, content = content, courseId = courseId, lessonId = lessonId
            )
        )
        chat.prune() // keep history bounded at the newest 200 rows
    }

    // ── Streak / XP ──────────────────────────────────────────────────────────
    suspend fun touchStreak(): Int = prefs.touchStreak()

    /** Record a completed lesson: course progress, daily goal, XP. */
    suspend fun completeLesson(courseId: Long, lessonId: Long) {
        val lesson = db.lessonDao().getById(lessonId) ?: return
        if (lesson.state == com.scholar.learning.data.model.NodeState.COMPLETED) return
        db.lessonDao().setState(lessonId, com.scholar.learning.data.model.NodeState.COMPLETED)

        // Unlock the next lesson in sequence.
        val lessons = db.lessonDao().listForCourse(courseId)
        val idx = lessons.indexOfFirst { it.id == lessonId }
        val next = lessons.getOrNull(idx + 1)
        if (next != null && next.state == com.scholar.learning.data.model.NodeState.LOCKED) {
            db.lessonDao().setState(next.id, com.scholar.learning.data.model.NodeState.CURRENT)
        }

        // Course progress + completion.
        val completed = db.lessonDao().completedCount(courseId)
        val total = db.lessonDao().totalCount(courseId)
        db.courseDao().updateProgress(courseId, completed, total)
        if (completed >= total) db.courseDao().markCompleted(courseId)

        // Daily goal + XP.
        prefs.recordLessonComplete()
    }

    /** Generic learning-assistant call (lesson context + optional question). */
    suspend fun askAi(
        question: String,
        courseTitle: String,
        lessonTitle: String? = null,
        instructions: String = ""
    ): String {
        val settings = prefs.current()
        val preset = ProviderPresets.byId(settings.provider).copy(
            baseUrl = settings.baseUrl.ifBlank { ProviderPresets.byId(settings.provider).baseUrl }
        )
        val contextHeader = buildString {
            append("Course: $courseTitle")
            if (lessonTitle != null) append(" · Lesson: $lessonTitle")
            append("\n")
        }
        return llm.completeStreamingText(
            preset = preset,
            apiKey = settings.apiKey,
            configuredModel = settings.model,
            messages = listOf(
                ChatMessageDto("system", AI_HELPER_SYSTEM),
                ChatMessageDto("user", contextHeader + question)
            ),
            temperature = settings.temperature / 100.0
        )
    }

    /** Token-level SSE stream for AI Help chat (the askAi path, streamed). */
    suspend fun streamChatAnswer(question: String, courseTitle: String): Flow<String> {
        val settings = prefs.current()
        val preset = ProviderPresets.byId(settings.provider).copy(
            baseUrl = settings.baseUrl.ifBlank { ProviderPresets.byId(settings.provider).baseUrl }
        )
        val contextHeader = buildString {
            append("Course: $courseTitle")
            append("\n")
        }
        return llm.stream(
            preset = preset,
            apiKey = settings.apiKey,
            configuredModel = settings.model,
            messages = listOf(
                ChatMessageDto("system", AI_HELPER_SYSTEM),
                ChatMessageDto("user", contextHeader + question)
            ),
            temperature = settings.temperature / 100.0
        )
    }

    // ── Course generation ────────────────────────────────────────────────────

    /**
     * Generate a full course (modules → lessons → blocks) from the create-flow
     * wizard answers. Parses the LLM's JSON into GeneratedCourse and persists it.
     */
    suspend fun generateCourse(
        topic: String,
        level: String,
        goal: String,
        intensity: String,
        dailyMinutes: Int,
        learningStyles: List<String>
    ): CourseEntity {
        val settings = prefs.current()
        // Hybrid provider model: custom provider's base URL comes from prefs.
        val preset = ProviderPresets.byId(settings.provider).copy(
            baseUrl = settings.baseUrl.ifBlank { ProviderPresets.byId(settings.provider).baseUrl }
        )
        val prompt = buildGenerationPrompt(topic, level, goal, intensity, dailyMinutes, learningStyles)

        // Course generation uses the non-streaming path: the JSON payload is
        // parsed whole, and the UI shows staged progress (not token-by-token).
        val raw = llm.complete(
            preset = preset,
            apiKey = settings.apiKey,
            configuredModel = settings.model,
            messages = listOf(
                ChatMessageDto("system", COURSE_GENERATION_SYSTEM),
                ChatMessageDto("user", prompt)
            ),
            temperature = settings.temperature / 100.0,
            maxTokens = 4096
        )

        val course = parseGeneratedCourse(raw, topic)
        return persistCourse(course, topic)
    }

    private suspend fun persistCourse(course: GeneratedCourse, topic: String): CourseEntity {
        val difficulty = when (course.difficulty.lowercase()) {
            "beginner", "easy" -> Difficulty.EASY
            "advanced", "hard" -> Difficulty.HARD
            else -> Difficulty.MEDIUM
        }
        val totalLessons = course.modules.sumOf { it.lessons.size }
        val entity = CourseEntity(
            title = course.title.ifBlank { topic },
            description = course.description,
            topic = topic,
            difficulty = difficulty,
            totalLessons = totalLessons,
            estimatedMinutes = course.estimatedMinutes
        )
        // Atomic: course + lessons persist or nothing does (no orphan courses).
        val courseId = db.withTransaction {
            val id = db.courseDao().upsert(entity)
            val lessons = mutableListOf<LessonEntity>()
            course.modules.forEachIndexed { moduleIdx, module ->
                module.lessons.forEachIndexed { lessonIdx, lesson ->
                    lessons += LessonEntity(
                        courseId = id,
                        moduleIndex = moduleIdx,
                        lessonIndex = lessonIdx,
                        title = lesson.title,
                        type = parseNodeType(lesson.type),
                        state = if (moduleIdx == 0 && lessonIdx == 0) NodeState.CURRENT else NodeState.LOCKED,
                        objective = lesson.objective,
                        contentJson = json.encodeToString(lesson.blocks.ifEmpty { defaultBlocks(lesson) })
                    )
                }
            }
            db.lessonDao().insertAll(lessons)
            id
        }
        return entity.copy(id = courseId)
    }

    private fun parseNodeType(raw: String): NodeType = when (raw.lowercase()) {
        "quiz" -> NodeType.QUIZ
        "practice" -> NodeType.PRACTICE
        "project" -> NodeType.PROJECT
        "review" -> NodeType.REVIEW
        "milestone", "challenge" -> NodeType.MILESTONE
        else -> NodeType.LESSON
    }

    private fun defaultBlocks(lesson: GeneratedLesson): List<GeneratedBlock> = listOf(
        GeneratedBlock("explanation", lesson.objective.ifBlank { "Learn ${lesson.title}." }),
        GeneratedBlock("summary", "Review what you learned in ${lesson.title}.")
    )

    private fun parseGeneratedCourse(raw: String, topic: String): GeneratedCourse {
        // Extract the first JSON object (LLMs sometimes wrap in fences/prose).
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start) {
            runCatching {
                return json.decodeFromString<GeneratedCourse>(raw.substring(start, end + 1))
            }
        }
        // Fallback: minimal course with one lesson so generation never dead-ends.
        return GeneratedCourse(
            title = topic,
            description = "A course about $topic",
            difficulty = "medium",
            estimatedMinutes = 30,
            modules = listOf(
                GeneratedModule("Foundations", listOf(GeneratedLesson("Introduction to $topic", "lesson", "Understand the basics of $topic.")))
            )
        )
    }

    // ── Prompt construction ──────────────────────────────────────────────────

    private fun buildGenerationPrompt(
        topic: String,
        level: String,
        goal: String,
        intensity: String,
        dailyMinutes: Int,
        learningStyles: List<String>
    ): String = """
        Topic: $topic
        Current level: $level
        Learning goal: $goal
        Course intensity: $intensity
        Daily commitment: $dailyMinutes minutes
        Preferred learning styles: ${learningStyles.joinToString(", ")}

        Build the course now. Respond ONLY with valid JSON matching:
        {"title": "...", "description": "...", "difficulty": "beginner|intermediate|advanced",
         "estimatedMinutes": N,
         "modules": [{"title": "...", "lessons": [{"title": "...", "type": "lesson|quiz|practice|project|review|milestone",
           "objective": "...", "blocks": [{"kind": "explanation|example|question|summary", "text": "...",
           "options": ["..."], "answer": "...", "explanation": "..."}]}]}]}
        Adapt depth to "$intensity" and lesson count to "$dailyMinutes" minutes/day.
    """.trimIndent()

    private companion object {
        const val COURSE_GENERATION_SYSTEM =
            "You are Scholar, an expert curriculum designer. You build structured, " +
            "progressive courses with clear objectives, engaging explanations, worked " +
            "examples, and checkpoints. JSON only. No markdown fences."

        const val AI_HELPER_SYSTEM =
            "You are Scholar's learning assistant. You explain concepts clearly, " +
            "give concrete examples, test understanding, and correct reasoning gently. " +
            "Keep answers focused and structured. Never condescend."
    }
}
