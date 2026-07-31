package com.scholar.learning.ui.screens.aihelp

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AiHelpViewModelTest {

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
    }

    private fun fakeAi(answer: String): suspend (String) -> String = { answer }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun sendAppendsUserAndAssistantMessagesAndClearsInput() {
        val vm = AiHelpViewModel(repo, ai = fakeAi("Entropy is disorder."))
        pumpLooper()
        vm.onInputChange("What is entropy?")
        vm.send()
        pumpLooper()

        val msgs = vm.state.value.messages
        assertEquals(2, msgs.size)
        assertEquals("user", msgs[0].role)
        assertEquals("What is entropy?", msgs[0].content)
        assertEquals("assistant", msgs[1].role)
        assertEquals("Entropy is disorder.", msgs[1].content)
        assertEquals("", vm.state.value.input)
        assertNull(vm.state.value.error)
        assertEquals(false, vm.state.value.sending)
    }

    @Test
    fun blankInputDoesNothing() {
        val vm = AiHelpViewModel(repo, ai = fakeAi("x"))
        pumpLooper()
        vm.send("   ")
        pumpLooper()
        assertTrue(vm.state.value.messages.isEmpty())
        assertEquals(false, vm.state.value.sending)
    }

    @Test
    fun errorSetsErrorStateAndRetryResends() {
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
        // User message persisted; no assistant bubble yet.
        assertEquals(1, vm.state.value.messages.size)
        assertEquals("user", vm.state.value.messages[0].role)

        vm.retry()
        pumpLooper()

        assertEquals(2, calls)
        assertNull(vm.state.value.error)
        // Retry reuses the persisted user message — no duplicate.
        val msgs = vm.state.value.messages
        assertEquals(2, msgs.size)
        assertEquals("user", msgs[0].role)
        assertEquals("assistant", msgs[1].role)
        assertEquals("Recovered answer", msgs[1].content)
    }

    @Test
    fun historyPersistsAcrossViewModelInstances() {
        val first = AiHelpViewModel(repo, ai = fakeAi("Persisted reply"))
        pumpLooper()
        first.onInputChange("Hello")
        first.send()
        pumpLooper()

        val second = AiHelpViewModel(repo, ai = fakeAi("unused"))
        pumpLooper()
        val msgs = second.state.value.messages
        assertEquals(2, msgs.size)
        assertEquals("Hello", msgs[0].content)
        assertEquals("Persisted reply", msgs[1].content)
    }
}
