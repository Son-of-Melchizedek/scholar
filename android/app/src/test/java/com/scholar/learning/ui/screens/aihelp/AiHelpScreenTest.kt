package com.scholar.learning.ui.screens.aihelp

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AiHelpScreenTest {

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

    @Test
    fun emptyStateShowsPigeonAndSuggestions() {
        val vm = AiHelpViewModel(repo, ai = { "x" })
        compose.setContent {
            TestTheme { AiHelpScreen(vm) }
        }
        pumpLooper()
        compose.onNodeWithText("Ask me anything about what you're learning").assertIsDisplayed()
        // Chips sit below the 470dp Robolectric viewport fold — scroll first.
        compose.onNodeWithText("Explain like I'm 5").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Quiz me on what I just learned").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun typingAndSendingShowsAssistantReply() {
        val vm = AiHelpViewModel(repo, ai = { "Entropy measures disorder." })
        compose.setContent {
            TestTheme { AiHelpScreen(vm) }
        }
        pumpLooper()
        compose.onNodeWithTag("ai-input").performTextInput("What is entropy?")
        compose.onNodeWithTag("ai-send").performClick()
        pumpLooper()
        compose.onNodeWithText("What is entropy?").assertIsDisplayed()
        compose.onNodeWithText("Entropy measures disorder.").assertIsDisplayed()
        assertEquals("", vm.state.value.input)
    }

    @Test
    fun suggestionChipSendsMessage() {
        val vm = AiHelpViewModel(repo, ai = { "Sure — here's a mnemonic." })
        compose.setContent {
            TestTheme { AiHelpScreen(vm) }
        }
        pumpLooper()
        // Chip is below the 470dp viewport fold — scroll before clicking.
        compose.onNodeWithText("Give me a memory trick").performScrollTo().performClick()
        pumpLooper()
        compose.onNodeWithText("Sure — here's a mnemonic.").assertIsDisplayed()
    }

    @Test
    fun errorShowsBannerAndRetryRecovers() {
        var calls = 0
        val vm = AiHelpViewModel(repo, ai = {
            calls++
            if (calls == 1) throw java.io.IOException("network down") else "Back online!"
        })
        compose.setContent {
            TestTheme { AiHelpScreen(vm) }
        }
        pumpLooper()
        compose.onNodeWithTag("ai-input").performTextInput("Test question")
        compose.onNodeWithTag("ai-send").performClick()
        pumpLooper()
        compose.onNodeWithText("network down").assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        pumpLooper()
        compose.onNodeWithText("Back online!").assertIsDisplayed()
    }
}

@androidx.compose.runtime.Composable
private fun TestTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides androidx.compose.ui.platform.LocalContext.current as androidx.lifecycle.LifecycleOwner
    ) {
        com.scholar.learning.ui.theme.ScholarTheme(darkMode = false, content = content)
    }
}
