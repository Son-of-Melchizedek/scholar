package com.scholar.learning.audit

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.ui.screens.aihelp.AiHelpScreen
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * CORRECTNESS AUDIT (chunk10+11) — AiHelpScreen UX behavior.
 * Regression tests for suspected bugs. New file — existing sources untouched.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditAiHelpScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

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
     * SUSPECTED BUG #5 (UX, claim 2): the conversation LazyColumn has no
     * auto-scroll-to-bottom. With history longer than the viewport, a newly
     * received reply is appended below the fold and is invisible until the user
     * manually scrolls — for a chat screen, the newest message must be visible
     * after send (or at least the list must follow it).
     */
    @Test
    fun newestMessageIsVisibleAfterSendWithoutManualScroll() {
        runBlocking {
            repeat(12) { i ->
                repo.saveChatMessage(if (i % 2 == 0) "user" else "assistant", "Seed message $i")
            }
        }
        val vm = AiHelpViewModel(repo, ai = { "Fresh reply" })
        compose.setContent {
            AuditTheme { AiHelpScreen(vm) }
        }
        pumpLooper()
        vm.onInputChange("Fresh question")
        vm.send()
        pumpLooper()

        compose.onNodeWithText("Fresh reply").assertIsDisplayed()
    }
}

@androidx.compose.runtime.Composable
private fun AuditTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides
            androidx.compose.ui.platform.LocalContext.current as androidx.lifecycle.LifecycleOwner
    ) {
        com.scholar.learning.ui.theme.ScholarTheme(darkMode = false, content = content)
    }
}
