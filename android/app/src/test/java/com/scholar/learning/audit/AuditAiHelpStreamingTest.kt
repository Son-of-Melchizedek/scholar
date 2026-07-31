package com.scholar.learning.audit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * STREAMING REGRESSION SUITE — AI Help chat token streaming.
 * Channel-driven fake streamer: deterministic token emission (send when ready,
 * pump, assert) — no timing races.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditAiHelpStreamingTest {

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
    }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun waitFor(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && !cond()) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    /** Channel-backed fake stream: the test controls exactly when tokens arrive. */
    private fun channelStreamer(channel: Channel<String>): (suspend (String) -> Flow<String>) =
        { channel.receiveAsFlow() }

    @Test
    fun tokensAppearIncrementallyInAssistantDraft() {
        val channel = Channel<String>(Channel.UNLIMITED)
        val vm = AiHelpViewModel(repo, streamer = channelStreamer(channel))
        pumpLooper()

        vm.onInputChange("stream test")
        vm.send()
        waitFor { runBlocking { repo.observeChat().first() }.size == 1 } // user msg persisted
        assertTrue(vm.state.value.sending)

        channel.trySend("Hel")
        pumpLooper()
        assertEquals("first token must appear in the draft", "Hel", vm.state.value.assistantDraft)

        channel.trySend("lo, ")
        channel.trySend("world!")
        pumpLooper()
        assertEquals("tokens accumulate in order", "Hello, world!", vm.state.value.assistantDraft)

        channel.close()
        pumpLooper()
        waitFor { !vm.state.value.sending }
        assertEquals("draft clears after completion", "", vm.state.value.assistantDraft)
        val messages = runBlocking { repo.observeChat().first() }
        assertEquals(2, messages.size)
        assertEquals("assistant", messages.last().role)
        assertEquals("Hello, world!", messages.last().content)
    }

    @Test
    fun streamFailureLeavesErrorStateAndClearsDraft() {
        val channel = Channel<String>(Channel.UNLIMITED)
        val vm = AiHelpViewModel(repo, streamer = channelStreamer(channel))
        pumpLooper()

        vm.onInputChange("will fail mid-stream")
        vm.send()
        waitFor { runBlocking { repo.observeChat().first() }.size == 1 }

        channel.trySend("partial answer ")
        pumpLooper()
        assertEquals("partial answer ", vm.state.value.assistantDraft)

        channel.close(IOException("connection reset"))
        pumpLooper()
        waitFor { !vm.state.value.sending }
        assertNotNull("mid-stream failure must surface an error", vm.state.value.error)
        assertEquals("draft cleared on failure", "", vm.state.value.assistantDraft)
        val messages = runBlocking { repo.observeChat().first() }
        assertEquals("no partial assistant message persisted", 1, messages.size)
    }

    @Test
    fun emptyStreamStillPersistsEmptyReplyWithoutDraft() {
        val channel = Channel<String>(Channel.UNLIMITED)
        val vm = AiHelpViewModel(repo, streamer = channelStreamer(channel))
        pumpLooper()

        vm.onInputChange("empty reply")
        vm.send()
        waitFor { runBlocking { repo.observeChat().first() }.size == 1 }
        channel.close() // stream completes with zero tokens
        pumpLooper()
        waitFor { !vm.state.value.sending }
        assertNull("no error for a clean empty stream", vm.state.value.error)
        assertEquals("", vm.state.value.assistantDraft)
        val messages = runBlocking { repo.observeChat().first() }
        assertEquals(2, messages.size)
        assertEquals("assistant", messages.last().role)
        assertEquals("", messages.last().content)
    }

    @Test
    fun retryStreamsAgainWithoutDuplicatingUserMessage() {
        // Deterministic channel SEQUENCE: first attempt dies, retry succeeds.
        val firstAttempt = Channel<String>(Channel.UNLIMITED)
        val secondAttempt = Channel<String>(Channel.UNLIMITED)
        val attempts = ArrayDeque(listOf(firstAttempt, secondAttempt))
        val vm = AiHelpViewModel(repo, streamer = { attempts.removeFirst().receiveAsFlow() })
        pumpLooper()

        vm.onInputChange("retry me")
        vm.send()
        waitFor { runBlocking { repo.observeChat().first() }.size == 1 }

        firstAttempt.close(IOException("first attempt dies"))
        pumpLooper()
        waitFor { !vm.state.value.sending }
        assertNotNull("first attempt must surface an error", vm.state.value.error)

        vm.dismissError()
        vm.retry()
        secondAttempt.trySend("second try works")
        pumpLooper()
        secondAttempt.close()
        pumpLooper()
        waitFor { !vm.state.value.sending }

        val messages = runBlocking { repo.observeChat().first() }
        assertEquals("user message must not be duplicated by retry", 2, messages.size)
        assertEquals("assistant", messages.last().role)
        assertEquals("second try works", messages.last().content)
        assertEquals("draft cleared after retry", "", vm.state.value.assistantDraft)
    }
}
