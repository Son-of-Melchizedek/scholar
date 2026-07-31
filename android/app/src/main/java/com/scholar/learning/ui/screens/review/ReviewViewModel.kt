package com.scholar.learning.ui.screens.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.ReviewItemEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReviewUiState(
    val due: List<ReviewItemEntity> = emptyList(),
    val currentIndex: Int = 0,
    val revealed: Boolean = false,
    val done: Boolean = false,
    val loading: Boolean = true
) {
    val current: ReviewItemEntity? get() = due.getOrNull(currentIndex)
    val total: Int get() = due.size
    val position: Int get() = (currentIndex + 1).coerceAtMost(total)
    val remaining: Int get() = total - currentIndex
}

class ReviewViewModel(
    private val repository: ScholarRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ReviewUiState(loading = true))
    val state: StateFlow<ReviewUiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val due = repository.reviewDueNow()
            _state.value = ReviewUiState(due = due, loading = false)
        }
    }

    fun reveal() {
        if (_state.value.current != null) _state.update { it.copy(revealed = true) }
    }

    /** Grade the card: again=0, hard=1, good=2, easy=3 → SM-2 scheduling. */
    fun grade(quality: Int) {
        val item = _state.value.current ?: return
        viewModelScope.launch {
            repository.gradeReview(item.id, quality)
            _state.update {
                if (it.currentIndex + 1 >= it.due.size) {
                    it.copy(currentIndex = it.currentIndex + 1, revealed = false, done = true)
                } else {
                    it.copy(currentIndex = it.currentIndex + 1, revealed = false)
                }
            }
        }
    }

    fun restart() {
        _state.update { it.copy(currentIndex = 0, revealed = false, done = false) }
        refresh()
    }

    companion object {
        fun factory(repository: ScholarRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ReviewViewModel(repository) }
            }
    }
}
