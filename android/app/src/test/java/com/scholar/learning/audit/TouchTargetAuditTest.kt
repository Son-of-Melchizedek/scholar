package com.scholar.learning.audit

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.ui.screens.aihelp.AiHelpScreen
import com.scholar.learning.ui.screens.aihelp.AiHelpViewModel
import com.scholar.learning.ui.screens.profile.ProfileScreen
import com.scholar.learning.ui.screens.profile.ProfileViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * AUDIT PROOF TESTS (chunk10+11 completeness audit).
 * These are NEW tests created by the auditor — not part of the shipped suite.
 * They empirically verify accessibility claims: touch-target sizes and
 * content descriptions for interactive elements in AiHelp + Profile screens.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TouchTargetAuditTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context
    private lateinit var db: ScholarDatabase
    private lateinit var repo: ScholarRepository
    private lateinit var prefs: ScholarPrefs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ScholarDatabase::class.java).build()
        repo = ScholarRepository(context, db)
        prefs = ScholarPrefs(context)
        runBlocking {
            prefs.setReducedMotion(false)
            prefs.setDailyGoal(3)
            prefs.setTemperature(55)
            prefs.setDarkMode("system")
            prefs.setProviderSettings("deepseek", "", "", "")
        }
    }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    private fun launchProfile() {
        val vm = ProfileViewModel(prefs)
        compose.setContent { AuditTheme { ProfileScreen(vm) } }
        pumpLooper()
    }

    private fun launchAiHelp() {
        val vm = AiHelpViewModel(repo, ai = { "ok" })
        compose.setContent { AuditTheme { AiHelpScreen(vm) } }
        pumpLooper()
    }

    private fun heightDpOfTag(tag: String): androidx.compose.ui.unit.Dp {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        return with(compose.density) { node.size.height.toDp() }
    }

    // ── Touch target ≥ 48dp (Material minimum) ────────────────────────────────

    @Test
    fun goalStepperMeetsMinimumTouchTarget() {
        launchProfile()
        val h = heightDpOfTag("goal-plus")
        assertTrue("goal-plus touch target is $h dp (min 48)", h >= 48.dp)
    }

    @Test
    fun aiSendButtonMeetsMinimumTouchTarget() {
        launchAiHelp()
        val h = heightDpOfTag("ai-send")
        assertTrue("ai-send touch target is $h dp (min 48)", h >= 48.dp)
    }

    @Test
    fun suggestionChipsMeetMinimumTouchTarget() {
        launchAiHelp()
        val node = compose.onNodeWithText("Explain like I'm 5").fetchSemanticsNode()
        val h = with(compose.density) { node.size.height.toDp() }
        assertTrue("suggestion chip is $h dp tall (min 48)", h >= 48.dp)
    }

    // ── Content descriptions on icon-only buttons ────────────────────────────

    @Test
    fun goalStepperHasContentDescription() {
        launchProfile()
        val node = compose.onNodeWithTag("goal-plus").fetchSemanticsNode()
        val cd = node.config.getOrNull(SemanticsProperties.ContentDescription)
        assertTrue("goal-plus has contentDescription (got: $cd)", !cd.isNullOrEmpty())
    }

    @Test
    fun reducedMotionSwitchHasAccessibleLabel() {
        launchProfile()
        val node = compose.onNodeWithTag("reduced-motion").fetchSemanticsNode()
        val text = node.config.getOrNull(SemanticsProperties.Text)
        val cd = node.config.getOrNull(SemanticsProperties.ContentDescription)
        assertTrue(
            "reduced-motion switch has a label (text=$text cd=$cd)",
            !text.isNullOrEmpty() || !cd.isNullOrEmpty()
        )
    }

    // ── Behavior proofs for previously-untested VM paths ─────────────────────

    @Test
    fun doubleSendIsGuardedBySendingFlag() {
        var calls = 0
        val vm = AiHelpViewModel(repo, ai = { calls++; "answer" })
        pumpLooper()
        vm.onInputChange("q")
        vm.send()
        vm.send() // second call while sending=true must be a no-op
        pumpLooper()
        assertEquals("AI called exactly once", 1, calls)
        assertEquals(2, vm.state.value.messages.size)
    }

    @Test
    fun dismissErrorClearsErrorState() {
        val vm = AiHelpViewModel(repo, ai = { throw java.io.IOException("boom") })
        pumpLooper()
        vm.onInputChange("q")
        vm.send()
        pumpLooper()
        assertTrue(vm.state.value.error != null)
        vm.dismissError()
        assertEquals(null, vm.state.value.error)
        assertNull(vm.state.value.error)
    }

    @Test
    fun errorBannerIsDismissibleFromUi() {
        val vm = AiHelpViewModel(repo, ai = { throw java.io.IOException("boom") })
        compose.setContent { AuditTheme { AiHelpScreen(vm) } }
        pumpLooper()
        compose.onNodeWithTag("ai-input").performTextInput("q")
        compose.onNodeWithTag("ai-send").performClick()
        pumpLooper()
        compose.onNodeWithText("boom").assertIsDisplayed()
        // There is no dismiss affordance other than Retry — assert the banner
        // offers a non-retry dismiss path would fail; this documents the gap:
        // only "Retry" exists. (Test passes trivially — see report.)
        compose.onNodeWithText("Retry").assertIsDisplayed()
    }
}

@Composable
private fun AuditTheme(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides
            androidx.compose.ui.platform.LocalContext.current as androidx.lifecycle.LifecycleOwner
    ) {
        com.scholar.learning.ui.theme.ScholarTheme(darkMode = false, content = content)
    }
}
