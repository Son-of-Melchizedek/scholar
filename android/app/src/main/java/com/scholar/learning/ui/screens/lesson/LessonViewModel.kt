package com.scholar.learning.ui.screens.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.GeneratedBlock
import com.scholar.learning.data.model.LessonEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Verdict scoring for interactive questions (Google AI Quests pattern). */
enum class Verdict { OPTIMAL, ADEQUATE, POOR }

data class QuestionState(
    val blockIndex: Int,
    val selected: Int? = null,
    val verdict: Verdict? = null
)

data class LessonUiState(
    val lesson: LessonEntity? = null,
    val blocks: List<GeneratedBlock> = emptyList(),
    val courseTitle: String = "",
    val loading: Boolean = true,
    val completed: Boolean = false,
    val aiAnswer: String? = null,
    val aiThinking: Boolean = false,
    val questionStates: Map<Int, QuestionState> = emptyMap()
)

class LessonViewModel(
    private val repository: ScholarRepository,
    private val courseId: Long,
    private val lessonId: Long
) : ViewModel() {

    private val _state = MutableStateFlow(LessonUiState(loading = true))
    val state: StateFlow<LessonUiState> = _state

    private val json = Json { ignoreUnknownKeys = true }

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val lesson = repository.getLesson(lessonId)
            val courseEntity = repository.getCourse(courseId)
            if (lesson == null) {
                _state.update { it.copy(loading = false) }
                return@launch
            }
            val blocks = runCatching {
                json.decodeFromString<List<GeneratedBlock>>(lesson.contentJson)
            }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    lesson = lesson,
                    blocks = blocks,
                    courseTitle = courseEntity?.title ?: "",
                    loading = false,
                    completed = lesson.state == com.scholar.learning.data.model.NodeState.COMPLETED
                )
            }
        }
    }

    fun selectAnswer(blockIndex: Int, optionIndex: Int) {
        val current = _state.value.questionStates[blockIndex]
        if (current?.verdict != null) return // already answered
        val block = _state.value.blocks.getOrNull(blockIndex) ?: return
        val verdict = when {
            block.answer.isBlank() -> null
            block.options.getOrNull(optionIndex) == block.answer -> Verdict.OPTIMAL
            block.explanation.isNotBlank() && optionIndex >= 0 -> Verdict.ADEQUATE
            else -> Verdict.POOR
        }
        _state.update {
            it.copy(
                questionStates = it.questionStates + (
                    blockIndex to QuestionState(blockIndex, optionIndex, verdict)
                )
            )
        }
    }

    fun finishLesson(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.completeLesson(courseId, lessonId)
            _state.update { it.copy(completed = true) }
            onDone()
        }
    }

    fun askAi(prompt: String) {
        if (_state.value.aiThinking) return
        viewModelScope.launch {
            _state.update { it.copy(aiThinking = true, aiAnswer = null) }
            try {
                val answer = repository.askAi(
                    question = prompt,
                    courseTitle = _state.value.courseTitle,
                    lessonTitle = _state.value.lesson?.title
                )
                _state.update { it.copy(aiAnswer = answer, aiThinking = false) }
            } catch (e: Exception) {
                _state.update {
                    it.copy(aiThinking = false, aiAnswer = "⚠️ ${e.message ?: "AI unavailable"}")
                }
            }
        }
    }

    companion object {
        fun factory(repository: ScholarRepository, courseId: Long, lessonId: Long): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { LessonViewModel(repository, courseId, lessonId) }
            }
    }
}
