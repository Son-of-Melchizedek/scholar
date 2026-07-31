package com.scholar.learning.audit

import com.scholar.learning.data.llm.ChatMessageDto
import com.scholar.learning.data.llm.LlmClient
import com.scholar.learning.data.llm.ProviderPreset
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * ADVERSARIAL AUDIT — security: API key material must never surface in
 * exception messages (which AiHelpViewModel displays verbatim in its error
 * banner) and arbitrary model strings must be JSON-escaped, not injected.
 * These are verification tests: they assert the CURRENT code is safe.
 */
class AuditLlmErrorLeakTest {

    private lateinit var server: MockWebServer
    private lateinit var client: LlmClient
    private val SECRET = "sk-super-secret-123"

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

    private fun preset() = ProviderPreset(
        id = "audit", label = "Audit", baseUrl = server.url("/").toString(),
        defaultModel = "audit-model", requiresKey = true, note = ""
    )

    private fun captureMessage(block: suspend () -> Unit): String? = try {
        runBlocking { block() }
        null
    } catch (e: Exception) {
        e.message
    }

    /**
     * VERIFICATION: a 401 whose error body echoes the API key (OpenAI/DeepSeek
     * style "Incorrect API key provided: sk-...") must not surface the key in
     * the exception message — AiHelpViewModel shows t.message verbatim in the
     * error banner (AiHelpViewModel.kt:62).
     */
    @Test
    fun streaming401ErrorDoesNotExposeApiKeyInExceptionMessage() {
        server.enqueue(
            MockResponse().setResponseCode(401)
                .setBody("""{"error":{"message":"Incorrect API key provided: $SECRET"}}""")
        )
        val msg = captureMessage {
            client.completeStreamingText(
                preset(), SECRET, "", listOf(ChatMessageDto("user", "hi"))
            )
        }
        assertTrue("expected an exception from the 401, got none", msg != null)
        assertFalse("exception message leaked the API key: $msg", msg!!.contains(SECRET))
    }

    /**
     * VERIFICATION: same check on the non-streaming fallback path
     * (stream returned nothing → complete() → Retrofit HttpException).
     */
    @Test
    fun fallbackNonStreaming401ErrorDoesNotExposeApiKeyInExceptionMessage() {
        server.enqueue(MockResponse().setBody("")) // empty SSE → stream yields nothing
        server.enqueue(
            MockResponse().setResponseCode(401)
                .setBody("""{"error":{"message":"Invalid key $SECRET"}}""")
        )
        val msg = captureMessage {
            client.completeStreamingText(
                preset(), SECRET, "", listOf(ChatMessageDto("user", "hi"))
            )
        }
        assertTrue("expected an exception from the 401, got none", msg != null)
        assertFalse("exception message leaked the API key: $msg", msg!!.contains(SECRET))
    }

    /**
     * VERIFICATION: an arbitrary model string (quotes/braces) must be
     * JSON-escaped into the wire payload, not spliced in as raw JSON.
     */
    @Test
    fun arbitraryModelStringIsJsonEscapedNotInjected() = runBlocking {
        val evil = """gpt-4"},"stream":true,{"x":""""
        server.enqueue(
            MockResponse().setBody(
                """{"choices":[{"message":{"role":"assistant","content":"ok"}}]}"""
            )
        )
        val result = client.complete(
            preset(), "", evil, listOf(ChatMessageDto("user", "hi"))
        )
        assertEquals("ok", result)
        val body = server.takeRequest().body.readUtf8()
        assertTrue("model string was not JSON-escaped: $body", body.contains("gpt-4\\\"}"))
        assertFalse(
            "model string injected extra JSON keys (raw \\\"stream\\\":true present): $body",
            body.contains("\"stream\":true")
        )
    }
}
