package com.scholar.learning.ui.screens.profile

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.runBlocking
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
class ProfileScreenTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var prefs: ScholarPrefs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = ScholarPrefs(context)
        // DataStore is a process singleton — reset state-sensitive keys so
        // tests are order-independent (another test may have left them dirty).
        runBlocking {
            prefs.setReducedMotion(false)
            prefs.setDailyGoal(3)
            prefs.setTemperature(55)
            prefs.setDarkMode("system")
            prefs.setProviderSettings("deepseek", "", "", "")
            prefs.addXp(-prefs.current().xp) // zero out XP accumulated by other tests
        }
    }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun launch() {
        val vm = ProfileViewModel(prefs)
        compose.setContent {
            TestTheme { ProfileScreen(vm) }
        }
        pumpLooper()
    }

    @Test
    fun headerShowsNameAndStats() {
        runBlocking {
            prefs.setProfileName("Sharon")
            prefs.addXp(120)
        }
        launch()
        compose.onNodeWithText("Sharon").assertIsDisplayed()
        compose.onNodeWithText("⚡ 120 XP").assertIsDisplayed()
    }

    @Test
    fun editingNamePersists() {
        launch()
        compose.onNodeWithTag("profile-name").performTextReplacement("Timothy")
        pumpLooper()
        runBlocking { assertEquals("Timothy", prefs.current().profileName) }
    }

    @Test
    fun selectingThemePersists() {
        launch()
        compose.onNodeWithTag("theme-ocean").performScrollTo().performClick()
        pumpLooper()
        runBlocking { assertEquals("ocean", prefs.current().theme) }
    }

    @Test
    fun selectingDarkModePersists() {
        launch()
        compose.onNodeWithTag("dark-dark").performScrollTo().performClick()
        pumpLooper()
        runBlocking { assertEquals("dark", prefs.current().darkMode) }
    }

    @Test
    fun switchingProviderAndSavingPersists() {
        launch()
        compose.onNodeWithTag("provider-xai").performScrollTo().performClick()
        pumpLooper()
        // xAI preset staged: base URL visible, requires key.
        compose.onNodeWithTag("provider-api-key").performScrollTo().performTextReplacement("xai-key-1")
        compose.onNodeWithTag("provider-model").performScrollTo().performTextReplacement("grok-mini")
        compose.onNodeWithTag("provider-save").performScrollTo().performClick()
        pumpLooper()
        runBlocking {
            assertEquals("xai", prefs.current().provider)
            assertEquals("xai-key-1", prefs.current().apiKey)
            assertEquals("grok-mini", prefs.current().model)
        }
    }

    @Test
    fun dailyGoalStepperAdjustsAndClamps() {
        launch()
        compose.onNodeWithTag("goal-plus").performScrollTo().performClick()
        pumpLooper()
        runBlocking { assertEquals(4, prefs.current().dailyGoal) }
        // Scroll within the card region; minus button sits next to plus.
        compose.onNodeWithTag("goal-minus").performScrollTo().performClick()
        pumpLooper()
        runBlocking { assertEquals(3, prefs.current().dailyGoal) }
    }

    @Test
    fun reducedMotionTogglePersists() {
        launch()
        compose.onNodeWithTag("reduced-motion").performScrollTo().performClick()
        pumpLooper()
        runBlocking { assertEquals(true, prefs.current().reducedMotion) }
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
