package com.scholar.learning.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.CourseEntity
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val greeting: String = "Hello, Scholar",
    val streak: Int = 0,
    val xp: Long = 0L,
    val dailyGoal: Int = 3,
    val lessonsToday: Int = 0,
    val courses: List<CourseEntity> = emptyList(),
    val loading: Boolean = true
) {
    val continueCourse: CourseEntity? = courses.firstOrNull { it.status == com.scholar.learning.data.model.CourseStatus.IN_PROGRESS }
    val questProgress: Int get() = lessonsToday.coerceAtMost(dailyGoal)
    val questDone: Boolean get() = lessonsToday >= dailyGoal
}

class HomeViewModel(
    private val repository: ScholarRepository,
    private val prefs: ScholarPrefs
) : ViewModel() {

    private val refreshTick = MutableStateFlow(0)

    val uiState: StateFlow<HomeUiState> = combine(
        prefs.snapshot,
        repository.observeCourses(),
        refreshTick
    ) { prefs, courses, _ ->
        HomeUiState(
            greeting = "Hello, ${prefs.profileName}",
            streak = prefs.streak,
            xp = prefs.xp,
            dailyGoal = prefs.dailyGoal,
            lessonsToday = prefs.lessonsToday,
            courses = courses,
            loading = false
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState(loading = true))

    init {
        viewModelScope.launch {
            // Streak maintenance on app open (day-based, no-op if already touched today).
            prefs.touchStreak()
            refreshTick.value++
        }
    }

    companion object {
        fun factory(repository: ScholarRepository, prefs: ScholarPrefs): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { HomeViewModel(repository, prefs) }
            }
    }
}
