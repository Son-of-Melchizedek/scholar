package com.scholar.learning.data.llm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * OpenAI-compatible /chat/completions contract.
 * One client serves all providers: DeepSeek, xAI, Ollama, and custom endpoints.
 */

@Serializable
data class ChatMessageDto(
    val role: String = "", // system | user | assistant (default for SSE deltas)
    val content: String
)

@Serializable
data class ChatRequestDto(
    val model: String,
    val messages: List<ChatMessageDto>,
    val temperature: Double = 0.7,
    val stream: Boolean = false,
    val max_tokens: Int? = null
)

@Serializable
data class ChatChoiceDto(
    val index: Int = 0,
    val message: ChatMessageDto? = null,
    val delta: ChatMessageDto? = null,
    val finish_reason: String? = null
)

@Serializable
data class ChatResponseDto(
    val id: String? = null,
    val choices: List<ChatChoiceDto> = emptyList(),
    val error: JsonElement? = null
)

/** Presets for the hybrid provider model (discovery decision 3). */
data class ProviderPreset(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val requiresKey: Boolean,
    val note: String
)

object ProviderPresets {
    val DEEPSEEK = ProviderPreset(
        id = "deepseek",
        label = "DeepSeek",
        baseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        requiresKey = true,
        note = "Strong reasoning, low cost"
    )
    val XAI = ProviderPreset(
        id = "xai",
        label = "xAI Grok",
        baseUrl = "https://api.x.ai/v1",
        defaultModel = "grok-4.3",
        requiresKey = true,
        note = "Fast, conversational"
    )
    val OLLAMA = ProviderPreset(
        id = "ollama",
        label = "Ollama (local)",
        baseUrl = "http://10.0.2.2:11434/v1",
        defaultModel = "llama3.2",
        requiresKey = false,
        note = "Runs on this device/network — free, private"
    )
    val CUSTOM = ProviderPreset(
        id = "custom",
        label = "Custom (OpenAI-compatible)",
        baseUrl = "",
        defaultModel = "",
        requiresKey = true,
        note = "Any endpoint implementing /chat/completions"
    )

    val all = listOf(DEEPSEEK, XAI, OLLAMA, CUSTOM)
    fun byId(id: String): ProviderPreset = all.firstOrNull { it.id == id } ?: DEEPSEEK
}
