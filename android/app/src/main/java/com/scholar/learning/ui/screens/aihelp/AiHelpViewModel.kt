package com.scholar.learning.ui.screens.aihelp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.ChatMessageEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiHelpUiState(
    val messages: List<ChatMessageEntity> = emptyList(),
    val input: String = "",
    val sending: Boolean = false,
    val error: String? = null
)

/**
 * AI Help tab — learning-assistant chat.
 * Messages persist in Room (chat_messages) so history survives restarts.
 * The AI call is injectable for tests; production uses repository.askAi.
 */
class AiHelpViewModel(
    private val repository: ScholarRepository,
    private val ai: suspend (String) -> String = { q -> repository.askAi(q, "General") }
) : ViewModel() {

    private val _state = MutableStateFlow(AiHelpUiState())
    val state: StateFlow<AiHelpUiState> = _state

    private var lastQuestion: String = ""

    init {
        viewModelScope.launch {
            repository.observeChat().collect { messages ->
                _state.update { it.copy(messages = messages) }
            }
        }
    }

    fun onInputChange(text: String) = _state.update { it.copy(input = text) }

    fun send(text: String = _state.value.input) {
        val question = text.trim()
        if (question.isEmpty() || _state.value.sending) return
        lastQuestion = question
        _state.update { it.copy(input = "", sending = true, error = null) }
        viewModelScope.launch {
            repository.saveChatMessage("user", question)
            try {
                val answer = ai(question)
                repository.saveChatMessage("assistant", answer)
                _state.update { it.copy(sending = false) }
            } catch (t: Throwable) {
                _state.update {
                    it.copy(
                        sending = false,
                        error = t.message ?: "The assistant is unavailable right now."
                    )
                }
            }
        }
    }

    fun retry() {
        val question = lastQuestion
        if (question.isNotBlank() && !_state.value.sending) send(question)
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    companion object {
        fun factory(repository: ScholarRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AiHelpViewModel(repository) }
            }
    }
}
