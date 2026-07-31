package com.scholar.learning.ui.screens.courses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.model.CourseStatus
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class CourseFilter(val label: String) {
    ALL("All Courses"), IN_PROGRESS("In Progress"), COMPLETED("Completed")
}

data class CoursesUiState(
    val filter: CourseFilter = CourseFilter.ALL,
    val courses: List<CourseEntity> = emptyList(),
    val streak: Int = 0,
    val loading: Boolean = true
) {
    val filtered: List<CourseEntity> = when (filter) {
        CourseFilter.ALL -> courses
        CourseFilter.IN_PROGRESS -> courses.filter { it.status == CourseStatus.IN_PROGRESS }
        CourseFilter.COMPLETED -> courses.filter { it.status == CourseStatus.COMPLETED }
    }
    val totalCount: Int get() = courses.size
    val inProgressCount: Int get() = courses.count { it.status == CourseStatus.IN_PROGRESS }
    val completedCount: Int get() = courses.count { it.status == CourseStatus.COMPLETED }
}

class CoursesViewModel(
    private val repository: ScholarRepository,
    private val prefs: ScholarPrefs
) : ViewModel() {

    private val filter = MutableStateFlow(CourseFilter.ALL)

    val uiState: StateFlow<CoursesUiState> = combine(
        prefs.snapshot,
        repository.observeCourses(),
        filter
    ) { prefs, courses, f ->
        CoursesUiState(
            filter = f,
            courses = courses,
            streak = prefs.streak,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CoursesUiState(loading = true))

    fun setFilter(f: CourseFilter) {
        filter.value = f
    }

    companion object {
        fun factory(repository: ScholarRepository, prefs: ScholarPrefs): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { CoursesViewModel(repository, prefs) }
            }
    }
}
