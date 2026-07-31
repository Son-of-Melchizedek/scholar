package com.scholar.learning.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ─── Enums ──────────────────────────────────────────────────────────────────

enum class CourseStatus { IN_PROGRESS, COMPLETED }

enum class Difficulty { EASY, MEDIUM, HARD }

/** Learning path node type (§12). */
enum class NodeType { LESSON, QUIZ, PRACTICE, PROJECT, REVIEW, MILESTONE }

enum class NodeState { LOCKED, CURRENT, COMPLETED, OPTIONAL, BONUS }

/** Confidence scoring (§14): Again / Hard / Good / Easy */
enum class ReviewGrade(val weight: Int) { AGAIN(0), HARD(1), GOOD(2), EASY(3) }

// ─── Entities ───────────────────────────────────────────────────────────────

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val topic: String,
    val difficulty: Difficulty,
    val status: CourseStatus = CourseStatus.IN_PROGRESS,
    val totalLessons: Int = 0,
    val completedLessons: Int = 0,
    val estimatedMinutes: Int = 0,
    /** Theme accent id for the course card color identity. */
    val accentId: String = "violet",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressPercent: Int
        get() = if (totalLessons == 0) 0 else (completedLessons * 100 / totalLessons)
}

@Entity(
    tableName = "lessons",
    foreignKeys = [ForeignKey(
        entity = CourseEntity::class,
        parentColumns = ["id"],
        childColumns = ["courseId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("courseId"), Index("moduleIndex"), Index("lessonIndex")]
)
data class LessonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val moduleIndex: Int,
    val lessonIndex: Int,
    val title: String,
    val type: NodeType = NodeType.LESSON,
    val state: NodeState = NodeState.LOCKED,
    /** JSON: [{kind:"explanation"|"example"|"question"|"summary", text, options?, answer?}] */
    val contentJson: String = "[]",
    val objective: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "review_items",
    foreignKeys = [ForeignKey(
        entity = CourseEntity::class,
        parentColumns = ["id"],
        childColumns = ["courseId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("courseId"), Index("dueAt")]
)
data class ReviewItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val lessonId: Long = 0,
    val concept: String,
    val question: String,
    val answer: String,
    /** Card type hint: flashcard | multiple_choice | explain | fill_blank | scenario | comparison | practical */
    val cardType: String = "flashcard",
    val confidence: Int = ReviewGrade.GOOD.weight,
    val intervalDays: Int = 1,
    val dueAt: Long = System.currentTimeMillis(),
    val lastReviewedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "notes",
    foreignKeys = [ForeignKey(
        entity = CourseEntity::class,
        parentColumns = ["id"],
        childColumns = ["courseId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("courseId")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Long,
    val lessonId: Long = 0,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user" | "assistant"
    val content: String,
    /** Course context banner (§15): "Asking about: X · Chapter Y" */
    val courseId: Long? = null,
    val lessonId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

// ─── Generated course payload (from LLM) ────────────────────────────────────

@kotlinx.serialization.Serializable
data class GeneratedCourse(
    val title: String,
    val description: String,
    val difficulty: String = "medium",
    val estimatedMinutes: Int = 60,
    val modules: List<GeneratedModule>
)

@kotlinx.serialization.Serializable
data class GeneratedModule(
    val title: String,
    val lessons: List<GeneratedLesson>
)

@kotlinx.serialization.Serializable
data class GeneratedLesson(
    val title: String,
    val type: String = "lesson",
    val objective: String = "",
    val blocks: List<GeneratedBlock> = emptyList()
)

@kotlinx.serialization.Serializable
data class GeneratedBlock(
    val kind: String, // explanation | example | question | summary
    val text: String,
    val options: List<String> = emptyList(),
    val answer: String = "",
    val explanation: String = ""
)
