package com.scholar.learning.ui.screens.course

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.LessonEntity
import com.scholar.learning.data.model.NodeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CourseDetailUiState(
    val course: CourseEntity? = null,
    val lessons: List<LessonEntity> = emptyList(),
    val loading: Boolean = true
) {
    val progressPercent: Int get() = course?.progressPercent ?: 0
    /** Modules grouped by moduleIndex for the path view (§12). */
    val modules: List<ModuleGroup> = lessons
        .groupBy { it.moduleIndex }
        .toSortedMap()
        .map { (idx, lessons) -> ModuleGroup(idx, lessons) }
}

data class ModuleGroup(val index: Int, val lessons: List<LessonEntity>)

class CourseDetailViewModel(
    private val repository: ScholarRepository,
    courseId: Long
) : ViewModel() {

    val uiState: StateFlow<CourseDetailUiState> = combine(
        repository.observeCourse(courseId),
        repository.observeLessons(courseId)
    ) { course, lessons ->
        CourseDetailUiState(course = course, lessons = lessons, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CourseDetailUiState(loading = true))

    companion object {
        fun factory(repository: ScholarRepository, courseId: Long): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CourseDetailViewModel(repository, courseId) }
            }
    }
}
