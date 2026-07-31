package com.scholar.learning.audit

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.ScholarAppTheme
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.ui.screens.aihelp.AiHelpScreen
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * STREAMING UI — the live draft bubble must render partial tokens on screen
 * while the reply streams in.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditAiHelpStreamingUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var repo: ScholarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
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

    @Test
    fun draftBubbleShowsPartialTokensWhileStreaming() {
        val channel = Channel<String>(Channel.UNLIMITED)
        val vm = AiHelpViewModel(repo, streamer = { channel.receiveAsFlow() })
        compose.setContent {
            ScholarAppTheme(prefsSnapshot = null) { AiHelpScreen(vm) }
        }
        pumpLooper()

        vm.onInputChange("stream on screen")
        vm.send()
        waitFor { runBlocking { repo.observeChat().first() }.size == 1 }

        channel.trySend("Warm")
        pumpLooper()
        waitFor { vm.state.value.assistantDraft == "Warm" }
        // Draft bubble with the blinking caret — exact text is "Warm▌"
        compose.onNodeWithText("Warm▌").assertExists()

        channel.trySend("ing up!")
        pumpLooper()
        waitFor { vm.state.value.assistantDraft == "Warming up!" }
        compose.onNodeWithText("Warming up!▌").assertExists()

        channel.close()
        pumpLooper()
        waitFor { !vm.state.value.sending }
        // Real persisted bubble replaces the draft.
        compose.onNodeWithText("Warming up!").assertExists()
        assertTrue("draft cleared", vm.state.value.assistantDraft.isEmpty())
    }
}
