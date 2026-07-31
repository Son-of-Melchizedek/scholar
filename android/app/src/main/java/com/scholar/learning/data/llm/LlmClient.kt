package com.scholar.learning.data.llm

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * OpenAI-compatible LLM client. Supports streaming (SSE) and non-streaming calls.
 * Resolves provider presets + custom endpoints into one base URL / key / model.
 */
class LlmClient(
    private val okHttp: OkHttpClient = defaultClient(),
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    private interface ChatApi {
        @POST("/chat/completions")
        suspend fun complete(
            @Header("Authorization") auth: String,
            @Body body: ChatRequestDto
        ): ChatResponseDto
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private fun apiFor(baseUrl: String): ChatApi = Retrofit.Builder()
        .baseUrl(baseUrl.trimEnd('/') + "/")
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ChatApi::class.java)

    private fun authHeader(apiKey: String): String =
        if (apiKey.isBlank()) "" else "Bearer $apiKey"

    private fun resolveModel(preset: ProviderPreset, configuredModel: String): String {
        val model = configuredModel.ifBlank { preset.defaultModel }
        if (model.isBlank()) throw IOException("Model is not configured — set one in Settings")
        return model
    }

    /** Non-streaming completion. */
    suspend fun complete(
        preset: ProviderPreset,
        apiKey: String,
        configuredModel: String,
        messages: List<ChatMessageDto>,
        temperature: Double = 0.7,
        maxTokens: Int? = null
    ): String {
        if (preset.baseUrl.isBlank()) throw IOException("Provider base URL is not configured")
        val api = apiFor(preset.baseUrl)
        val resp = api.complete(
            auth = authHeader(apiKey),
            body = ChatRequestDto(
                model = resolveModel(preset, configuredModel),
                messages = messages,
                temperature = temperature,
                stream = false,
                max_tokens = maxTokens
            )
        )
        return resp.choices.firstOrNull()?.message?.content
            ?: throw IOException("Empty response from ${preset.label}")
    }

    /**
     * Streaming completion with a hand-rolled SSE parser (content-type agnostic).
     * - If the endpoint emits `data:` lines → parsed as SSE deltas.
     * - If it returns a plain JSON body (endpoint ignored stream:true) → the
     *   full content is emitted as a single delta (automatic fallback).
     */
    fun stream(
        preset: ProviderPreset,
        apiKey: String,
        configuredModel: String,
        messages: List<ChatMessageDto>,
        temperature: Double = 0.7
    ): Flow<String> = callbackFlow {
        if (preset.baseUrl.isBlank()) {
            close(IOException("Provider base URL is not configured"))
            return@callbackFlow
        }
        val request = Request.Builder()
            .url(preset.baseUrl.trimEnd('/') + "/chat/completions")
            .header("Authorization", authHeader(apiKey))
            .header("Accept", "text/event-stream")
            .post(
                json.encodeToString(
                    ChatRequestDto.serializer(),
                    ChatRequestDto(
                        model = resolveModel(preset, configuredModel),
                        messages = messages,
                        temperature = temperature,
                        stream = true
                    )
                ).toRequestBody("application/json".toMediaType())
            )
            .build()

        val call = okHttp.newCall(request)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    close(IOException("HTTP ${response.code} from ${preset.label}"))
                    return@callbackFlow
                }
                val body = response.body ?: run {
                    close(IOException("Empty body from ${preset.label}"))
                    return@callbackFlow
                }
                val source = body.source()
                var sawSse = false
                val pending = StringBuilder()
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (line.startsWith("data:")) {
                        sawSse = true
                        val payload = line.removePrefix("data:").trim()
                        if (payload == "[DONE]") break
                        try {
                            val chunk = json.decodeFromString(ChatResponseDto.serializer(), payload)
                            val delta = chunk.choices.firstOrNull()?.delta?.content
                            if (!delta.isNullOrEmpty()) trySend(delta)
                        } catch (_: Exception) {
                            // Non-JSON keepalive lines are skipped.
                        }
                    } else if (line.isBlank() && pending.isNotEmpty()) {
                        pending.clear()
                    } else if (!sawSse && line.isNotBlank()) {
                        // Accumulate non-SSE lines in case this is a plain JSON body.
                        if (pending.isNotEmpty()) pending.append('\n')
                        pending.append(line)
                    }
                }
                if (!sawSse && pending.isNotEmpty()) {
                    // Plain JSON response (endpoint ignored stream:true).
                    try {
                        val resp = json.decodeFromString(ChatResponseDto.serializer(), pending.toString())
                        val content = resp.choices.firstOrNull()?.message?.content
                        if (!content.isNullOrEmpty()) trySend(content)
                    } catch (_: Exception) {
                        // Not JSON either — surface nothing; caller falls back to complete().
                    }
                }
            }
            close()
        } catch (t: Throwable) {
            close(t)
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Convenience: full streaming text as a single string.
     */
    suspend fun completeStreamingText(
        preset: ProviderPreset,
        apiKey: String,
        configuredModel: String,
        messages: List<ChatMessageDto>,
        temperature: Double = 0.7
    ): String {
        val sb = StringBuilder()
        stream(preset, apiKey, configuredModel, messages, temperature).collect { sb.append(it) }
        if (sb.isEmpty()) {
            // SSE refused — fall back to non-streaming.
            return complete(preset, apiKey, configuredModel, messages, temperature)
        }
        return sb.toString()
    }

    /** Low-level suspend call for coroutine-friendly SSE collection (used by ViewModels). */
    suspend fun collectStream(
        preset: ProviderPreset,
        apiKey: String,
        configuredModel: String,
        messages: List<ChatMessageDto>,
        temperature: Double = 0.7,
        onDelta: suspend (String) -> Unit
    ) {
        stream(preset, apiKey, configuredModel, messages, temperature).collect { onDelta(it) }
    }
}
