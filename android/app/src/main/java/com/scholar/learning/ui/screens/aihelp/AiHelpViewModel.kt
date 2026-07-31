package com.scholar.learning.ui.screens.aihelp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.model.ChatMessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AiHelpUiState(
    val messages: List<ChatMessageEntity> = emptyList(),
    val input: String = "",
    val sending: Boolean = false,
    val error: String? = null,
    val loading: Boolean = true,
    /** Non-empty while the assistant reply is streaming in. */
    val assistantDraft: String = ""
)

/**
 * AI Help tab — learning-assistant chat.
 * Messages persist in Room (chat_messages) so history survives restarts.
 * The AI call is injectable for tests; production uses repository.askAi.
 * When [streamer] is provided, replies stream token-by-token into
 * [AiHelpUiState.assistantDraft] and persist once complete.
 */
class AiHelpViewModel(
    private val repository: ScholarRepository,
    private val ai: suspend (String) -> String = { q -> repository.askAi(q, GENERAL_CHAT_COURSE) },
    private val streamer: (suspend (String) -> Flow<String>)? = null
) : ViewModel() {

    private val _state = MutableStateFlow(AiHelpUiState())
    val state: StateFlow<AiHelpUiState> = _state

    private var lastQuestion: String = ""

    init {
        viewModelScope.launch {
            repository.observeChat().collect { messages ->
                // DAO returns newest-200 oldest→newest; display as-is.
                _state.update {
                    it.copy(messages = messages, loading = false)
                }
            }
        }
    }

    /** Oversized input is rejected outright (not truncated) so a paste can't slip past the cap. */
    fun onInputChange(text: String) {
        if (text.length > MAX_INPUT_CHARS) return
        _state.update { it.copy(input = text) }
    }

    fun send(text: String = _state.value.input) {
        val question = text.trim()
        if (question.isEmpty() || _state.value.sending) return
        lastQuestion = question
        _state.update { it.copy(input = "", sending = true, error = null, assistantDraft = "") }
        viewModelScope.launch {
            // Whole body inside try: a cancellation mid-persist must still leave
            // the error affordance (process-death audit test).
            try {
                repository.saveChatMessage("user", question)
                if (streamer != null) {
                    // Streamed reply: tokens accumulate in assistantDraft, the
                    // full text persists once the stream completes.
                    val full = StringBuilder()
                    streamer(question).collect { token ->
                        full.append(token)
                        _state.update { it.copy(assistantDraft = full.toString()) }
                    }
                    repository.saveChatMessage("assistant", full.toString())
                    _state.update { it.copy(sending = false, assistantDraft = "") }
                } else {
                    val answer = ai(question)
                    repository.saveChatMessage("assistant", answer)
                    _state.update { it.copy(sending = false) }
                }
            } catch (e: Exception) {
                // The user message is already persisted; retry reuses it rather
                // than duplicating it.
                _state.update {
                    it.copy(
                        sending = false,
                        assistantDraft = "",
                        error = e.message ?: "The assistant is unavailable right now."
                    )
                }
            }
        }
    }

    fun retry() {
        val question = lastQuestion
        if (question.isBlank() || _state.value.sending) return
        _state.update { it.copy(sending = true, error = null, assistantDraft = "") }
        viewModelScope.launch {
            try {
                if (streamer != null) {
                    val full = StringBuilder()
                    streamer(question).collect { token ->
                        full.append(token)
                        _state.update { it.copy(assistantDraft = full.toString()) }
                    }
                    repository.saveChatMessage("assistant", full.toString())
                    _state.update { it.copy(sending = false, assistantDraft = "") }
                } else {
                    val answer = ai(question)
                    repository.saveChatMessage("assistant", answer)
                    _state.update { it.copy(sending = false) }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        sending = false,
                        assistantDraft = "",
                        error = e.message ?: "The assistant is unavailable right now."
                    )
                }
            }
        }
    }

    fun dismissError() = _state.update { it.copy(error = null) }

    companion object {
        const val MAX_INPUT_CHARS = 2000
        const val GENERAL_CHAT_COURSE = "General"

        fun factory(repository: ScholarRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    AiHelpViewModel(
                        repository,
                        streamer = { q -> repository.streamChatAnswer(q, GENERAL_CHAT_COURSE) }
                    )
                }
            }
    }
}
