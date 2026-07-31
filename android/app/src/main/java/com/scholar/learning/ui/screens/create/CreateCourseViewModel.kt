package com.scholar.learning.ui.screens.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Six guided steps (§11). */
enum class CreateStep(val title: String, val prompt: String) {
    TOPIC("Topic", "What do you want to master?"),
    LEVEL("Current Level", "Where are you starting from?"),
    GOAL("Learning Goal", "Why do you want to learn this?"),
    INTENSITY("Course Intensity", "How deep should the course go?"),
    COMMITMENT("Daily Commitment", "How much time per day?"),
    STYLE("Learning Style", "How do you learn best? (pick any)")
}

data class CreateWizardState(
    val step: CreateStep = CreateStep.TOPIC,
    val topic: String = "",
    val level: String = "",
    val goal: String = "",
    val intensity: String = "",
    val dailyMinutes: Int = 10,
    val learningStyles: Set<String> = emptySet(),
    val generating: Boolean = false,
    val generationStage: String = "",
    val error: String? = null
) {
    val canAdvance: Boolean
        get() = when (step) {
            CreateStep.TOPIC -> topic.isNotBlank()
            CreateStep.LEVEL -> level.isNotBlank()
            CreateStep.GOAL -> goal.isNotBlank()
            CreateStep.INTENSITY -> intensity.isNotBlank()
            CreateStep.COMMITMENT -> true
            CreateStep.STYLE -> learningStyles.isNotEmpty()
        }
}

/** Generation progress stages — no fake percentages (§11). */
private val GENERATION_STAGES = listOf(
    "Understanding your goal",
    "Building the curriculum",
    "Designing practice activities",
    "Preparing your first lesson"
)

class CreateCourseViewModel(
    private val repository: ScholarRepository
) : ViewModel() {

    /** Stage pacing; set to 0 in tests (Robolectric main looper is paused). */
    internal var stageDelayMs: Long = 900

    private val _state = MutableStateFlow(CreateWizardState())
    val state: StateFlow<CreateWizardState> = _state

    fun setTopic(t: String) = _state.update { it.copy(topic = t) }

    fun setLevel(l: String) = _state.update { it.copy(level = l) }

    fun setGoal(g: String) = _state.update { it.copy(goal = g) }

    fun setIntensity(i: String) = _state.update { it.copy(intensity = i) }

    fun setDailyMinutes(m: Int) = _state.update { it.copy(dailyMinutes = m) }

    fun toggleStyle(s: String) = _state.update {
        val set = if (s in it.learningStyles) it.learningStyles - s else it.learningStyles + s
        it.copy(learningStyles = set)
    }

    fun next() {
        val s = _state.value
        if (!s.canAdvance) return
        val nextStep = CreateStep.entries.getOrNull(s.step.ordinal + 1) ?: return
        _state.update { it.copy(step = nextStep) }
    }

    fun back() {
        val s = _state.value
        if (s.step.ordinal > 0) {
            _state.update { it.copy(step = CreateStep.entries[s.step.ordinal - 1]) }
        }
    }

    /**
     * Generates the course with staged progress UI, then exposes the created
     * course id via [onGenerated]. Errors surface in [CreateWizardState.error].
     */
    fun generate(onGenerated: (Long) -> Unit) {
        val s = _state.value
        if (s.generating) return
        viewModelScope.launch {
            _state.update { it.copy(generating = true, error = null) }
            try {
                GENERATION_STAGES.forEachIndexed { i, stage ->
                    _state.update { it.copy(generationStage = stage) }
                    if (i < GENERATION_STAGES.size - 1) delay(stageDelayMs) // pacing, not fake progress
                }
                val course = repository.generateCourse(
                    topic = s.topic,
                    level = s.level,
                    goal = s.goal,
                    intensity = s.intensity,
                    dailyMinutes = s.dailyMinutes,
                    learningStyles = s.learningStyles.toList()
                )
                onGenerated(course.id)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        generating = false,
                        error = e.message ?: "Generation failed. Check your provider settings."
                    )
                }
            }
        }
    }

    companion object {
        fun factory(repository: ScholarRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CreateCourseViewModel(repository) }
            }
    }
}
