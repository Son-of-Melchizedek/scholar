package com.scholar.learning.data.llm

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LlmClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: LlmClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = LlmClient(
            okHttp = LlmClient.defaultClient(),
            json = Json { ignoreUnknownKeys = true }
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun preset(baseUrl: String) = ProviderPreset(
        id = "test", label = "Test", baseUrl = baseUrl,
        defaultModel = "test-model", requiresKey = true, note = ""
    )

    @Test
    fun `nonStreaming completion parses message content`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"id":"x","choices":[{"index":0,"message":{"role":"assistant","content":"Hello Scholar!"},"finish_reason":"stop"}]}"""
            )
        )

        val result = client.complete(
            preset = preset(server.url("/").toString()),
            apiKey = "sk-test",
            configuredModel = "",
            messages = listOf(ChatMessageDto("user", "hi"))
        )

        assertEquals("Hello Scholar!", result)
        val recorded = server.takeRequest()
        assertTrue("Authorization header missing", recorded.getHeader("Authorization") == "Bearer sk-test")
        assertTrue("Model not sent", recorded.body.readUtf8().contains("\"model\":\"test-model\""))
    }

    @Test
    fun `nonStreaming empty choices throws`() {
        server.enqueue(MockResponse().setBody("""{"id":"x","choices":[]}"""))
        var threw = false
        try {
            runBlocking {
                client.complete(
                    preset = preset(server.url("/").toString()),
                    apiKey = "sk-test",
                    configuredModel = "",
                    messages = listOf(ChatMessageDto("user", "hi"))
                )
            }
        } catch (e: Exception) {
            threw = true
        }
        assertTrue("Expected exception for empty choices", threw)
    }

    @Test
    fun `streaming collects SSE deltas until DONE`() = runBlocking {
        val sse = """
            data: {"choices":[{"delta":{"content":"Hel"}}]}

            data: {"choices":[{"delta":{"content":"lo"}}]}

            data: {"choices":[{"delta":{"content":"!"}}]}

            data: [DONE]

        """.trimIndent()
        server.enqueue(MockResponse().setBody(sse))

        val deltas = client.stream(
            preset = preset(server.url("/").toString()),
            apiKey = "sk-test",
            configuredModel = "m",
            messages = listOf(ChatMessageDto("user", "hi"))
        ).toList()

        assertEquals(listOf("Hel", "lo", "!"), deltas)
        val recorded = server.takeRequest()
        assertTrue(recorded.body.readUtf8().contains("\"stream\":true"))
    }

    @Test
    fun `streaming falls back when server returns plain JSON`() = runBlocking {
        // Some endpoints ignore stream:true and return a normal response.
        server.enqueue(
            MockResponse().setBody(
                """{"choices":[{"message":{"role":"assistant","content":"Plain fallback"},"finish_reason":"stop"}]}"""
            )
        )

        val text = client.completeStreamingText(
            preset = preset(server.url("/").toString()),
            apiKey = "",
            configuredModel = "m",
            messages = listOf(ChatMessageDto("user", "hi"))
        )

        assertEquals("Plain fallback", text)
    }

    @Test
    fun `blank baseUrl fails fast with clear error`() {
        var message = ""
        try {
            runBlocking {
                client.complete(
                    preset = preset(""),
                    apiKey = "",
                    configuredModel = "",
                    messages = listOf(ChatMessageDto("user", "hi"))
                )
            }
        } catch (e: Exception) {
            message = e.message ?: ""
        }
        assertTrue("Expected config error, got: $message", message.contains("not configured"))
    }
}
