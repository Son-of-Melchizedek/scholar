package com.scholar.learning.audit

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ChatDao
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.model.ChatMessageEntity
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import java.io.IOException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ADVERSARIAL AUDIT — AiHelp chat.
 * Every failing test in this file is a regression test for a confirmed bug.
 * Sanity tests (expected to PASS) are marked as such.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditAiHelpViewModelTest {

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

    // ── (e) persistence: unbounded growth + LIMIT-200 visibility ──────────────

    @Test
    fun chatHistoryIsPrunedBeyond200Rows() = runBlocking {
        repeat(250) { i ->
            // Write through the app's real path so prune() in saveChatMessage runs.
            repo.saveChatMessage("user", "msg-$i")
        }
        val count = db.query("SELECT COUNT(*) FROM chat_messages", null)
            .use { c -> c.moveToFirst(); c.getLong(0) }
        assertTrue(
            "chat_messages grew to $count rows — saveChatMessage must prune beyond the newest 200",
            count <= 200
        )
    }

    @Test
    fun newestMessagesRemainVisibleAfter200Messages() = runBlocking {
        repeat(205) { i ->
            db.chatDao().insert(
                ChatMessageEntity(role = "user", content = "msg-$i", createdAt = 1_000_000L + i)
            )
        }
        val visible = db.chatDao().observeRecent().first()
        val newest = visible.lastOrNull()
        assertNotNull("chat list is empty", newest)
        assertEquals(
            "observeRecent is ORDER BY createdAt ASC LIMIT 200 — it returns the OLDEST 200 rows, " +
                "so once history exceeds 200 messages the newest messages are permanently invisible in the UI",
            "msg-204", newest!!.content
        )
    }

    // ── (e) persistence: process death mid-send ───────────────────────────────

    @Test
    fun processDeathMidSendLeavesRetryableErrorNotSilentOrphan() {
        // AI call that hangs forever (like a provider that never responds).
        val vm = AiHelpViewModel(repo, ai = { suspendCancellableCoroutine { } })
        pumpLooper()
        vm.onInputChange("question that dies mid-flight")
        vm.send()
        // Wait until the user message has been persisted; the AI call is now in flight.
        waitFor { vm.state.value.messages.size == 1 }
        // Simulate process death: ViewModel scope is torn down mid-request.
        vm.viewModelScope.cancel()
        pumpLooper()
        // The user's question is persisted with no answer…
        assertEquals(1, vm.state.value.messages.size)
        // …and the error affordance is set so a retry is possible.
        assertNotNull(
            "cancelled in-flight send leaves a persisted orphan user message with error == null — " +
                "no retry affordance after process death mid-send",
            vm.state.value.error
        )
    }

    /**
     * DISCRIMINATING regression for the persist-failure path: if persisting the
     * user message fails (disk error / DB failure), the send must still leave the
     * error affordance. Pre-fix this path was OUTSIDE the try — a persist failure
     * killed the coroutine with no error state. This test FAILS on pre-fix code.
     * (Note: db.close() can't be used here — Robolectric's in-memory Room
     * silently accepts inserts after close; a broken DAO is deterministic.)
     */
    @Test
    fun persistFailureStillLeavesErrorAffordance() {
        val real = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        val failingChatDao = object : ChatDao {
            override fun observeRecent(): Flow<List<ChatMessageEntity>> = real.chatDao().observeRecent()
            override suspend fun insert(message: ChatMessageEntity): Long = throw IOException("disk full (test double)")
            override suspend fun prune() = real.chatDao().prune()
            override suspend fun clear() = real.chatDao().clear()
        }
        val brokenRepo = ScholarRepository(context, real, chatDao = failingChatDao)
        val vm = AiHelpViewModel(brokenRepo, ai = { "should not be called" })
        pumpLooper()
        vm.onInputChange("persist will fail")
        vm.send()
        pumpLooper()
        assertNotNull(
            "persist failure must leave the error affordance (error == null)",
            vm.state.value.error
        )
        assertEquals(false, vm.state.value.sending)
    }

    // ── (a) input abuse: oversized messages ───────────────────────────────────

    @Test
    fun oversizedMessageIsRejected() {
        val vm = AiHelpViewModel(repo, ai = { "ok" })
        pumpLooper()
        vm.onInputChange("A".repeat(10_000))
        vm.send()
        pumpLooper()
        assertTrue(
            "10k-char message accepted and persisted + sent to the provider — there is no input " +
                "length cap anywhere (UI field, ViewModel, DAO)",
            vm.state.value.messages.isEmpty()
        )
    }

    // ── Sanity: guarded paths that must keep working ──────────────────────────

    @Test
    fun doubleSendIsIgnoredWhileSending() {
        var aiCalls = 0
        val vm = AiHelpViewModel(repo, ai = { q -> aiCalls++; "answer" })
        pumpLooper()
        vm.onInputChange("first")
        vm.send()
        vm.send("second") // same-frame double tap — guard must be synchronous
        pumpLooper()
        assertEquals("second send slipped through the sending guard", 1, aiCalls)
        assertEquals(2, vm.state.value.messages.size)
        assertEquals("first", vm.state.value.messages[0].content)
    }

    @Test
    fun unicodeEmojiAndNewlinesRoundTripUncorrupted() {
        val weird = "Привет 世界 🎉\nline2\n\nline4"
        val vm = AiHelpViewModel(repo, ai = { "👍 reply" })
        pumpLooper()
        vm.send(weird)
        pumpLooper()
        assertEquals(weird, vm.state.value.messages[0].content)
        assertEquals("👍 reply", vm.state.value.messages[1].content)
    }
}
