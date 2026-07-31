package com.scholar.learning.audit

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.model.ChatMessageEntity
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

/**
 * CORRECTNESS AUDIT (chunk10+11) — AiHelp retry semantics.
 * Regression tests for suspected bugs. New file — existing sources untouched.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditAiHelpRetryTest {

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

    /**
     * SUSPECTED BUG #1: retry() re-appends a SECOND user message for the same question.
     * Expected chat semantics: a failed send persists ONE user message; retry re-asks
     * the same question and appends ONLY the assistant reply (2 messages total).
     * Current code: retry() calls send(question), which inserts the user message
     * AGAIN — the persisted history permanently shows the question twice
     * (user, user, assistant).
     */
    @Test
    fun retryDoesNotDuplicateUserMessage() {
        var calls = 0
        val vm = AiHelpViewModel(repo, ai = { q ->
            calls++
            if (calls == 1) throw IOException("boom") else "Recovered answer"
        })
        pumpLooper()
        vm.onInputChange("Why is the sky blue?")
        vm.send()
        pumpLooper()
        assertTrue(vm.state.value.error != null)

        vm.retry()
        pumpLooper()

        val msgs = vm.state.value.messages
        assertEquals(
            "retry() must not append a duplicate user message — history should be [user, assistant]",
            listOf("user", "assistant"),
            msgs.map { it.role }
        )
    }

    /**
     * RISK (claim 2): ChatDao orders by createdAt ASC with NO tiebreaker.
     * Two messages persisted in the same millisecond (instant fake AI / fast provider)
     * have identical createdAt; SQLite tie order is unspecified. Documents current
     * behavior — if this ever flips, the UI renders the answer before the question.
     */
    @Test
    fun chatOrderIsStableWhenTimestampsTie() {
        runBlocking {
            val t = System.currentTimeMillis()
            db.chatDao().insert(ChatMessageEntity(role = "user", content = "Q", createdAt = t))
            db.chatDao().insert(ChatMessageEntity(role = "assistant", content = "A", createdAt = t))
        }
        val vm = AiHelpViewModel(repo, ai = { "x" })
        pumpLooper()
        val msgs = vm.state.value.messages
        assertEquals(listOf("user", "assistant"), msgs.map { it.role })
    }
}
