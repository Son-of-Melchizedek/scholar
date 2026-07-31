package com.scholar.learning.audit

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.ScholarApp
import com.scholar.learning.ScholarAppTheme
import com.scholar.learning.data.ScholarRepository
import com.scholar.learning.data.db.ScholarDatabase
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.resolveDarkMode
import com.scholar.learning.ui.theme.DarkScholarPalette
import com.scholar.learning.ui.theme.LightScholarPalette
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * CORRECTNESS AUDIT (chunk10+11) — MainActivity / ScholarApp integration.
 * Regression tests for suspected bugs. New file — existing sources untouched.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditAppLevelTest {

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
        // DataStore is a process-wide singleton — reset state-sensitive keys.
        runBlocking {
            prefs.setDarkMode("system")
            prefs.setProviderSettings("deepseek", "", "", "")
            // PigeonMascot runs an infinite breathe/blink transition unless reduced
            // motion is on — that would keep the compose clock busy forever and hang
            // captureToImage()'s idle wait. Reduced motion makes mascots static.
            prefs.setReducedMotion(true)
        }
    }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    /**
     * VERIFICATION (claim 4): darkMode follows the prefs snapshot (system/light/dark).
     * NOTE: originally a pixel-capture test (captureToImage + luminance), but Robolectric's
     * WindowCapture forceRedraw waitUntil times out regardless of animation state — an
     * environment limitation, not app behavior (verified: fails even with all mascots static).
     * Replaced with a deterministic check of the derivation function + a recomposition smoke.
     */
    @Test
    fun darkModeFollowsPrefsSnapshotAndRecomposes() {
        assertEquals(false, resolveDarkMode("light", systemDefault = true))
        assertEquals(true, resolveDarkMode("dark", systemDefault = false))
        assertEquals(true, resolveDarkMode("system", systemDefault = true))
        assertEquals(false, resolveDarkMode(null, systemDefault = false))

        compose.setContent {
            AuditTheme { ScholarApp(repository = repo, prefs = prefs) }
        }
        pumpLooper()
        compose.onNodeWithText("Home").assertExists()
        // Recomposition smoke: flipping the persisted pref must not crash the app
        // and the nav shell must still render.
        runBlocking { prefs.setDarkMode("dark") }
        pumpLooper()
        compose.onNodeWithText("Home").assertExists()
    }

    /**
     * VERIFICATION (claim 4, palette level): the derived dark mode must actually
     * apply the dark palette — not just the boolean derivation. Composes
     * ScholarAppTheme (the exact wrapper ScholarApp uses) and reads the resolved
     * MaterialTheme background from inside its content.
     */
    @Test
    fun darkPaletteActuallyAppliesWhenPrefsDark() {
        val darkSnap = runBlocking { prefs.setDarkMode("dark"); prefs.current() }
        val lightSnap = runBlocking { prefs.setDarkMode("light"); prefs.current() }
        var snap by androidx.compose.runtime.mutableStateOf(darkSnap)
        var capturedDark: androidx.compose.ui.graphics.Color? = null
        var capturedLight: androidx.compose.ui.graphics.Color? = null

        compose.setContent {
            AuditTheme {
                ScholarAppTheme(prefsSnapshot = snap) {
                    if (snap.darkMode == "dark") {
                        capturedDark = androidx.compose.material3.MaterialTheme.colorScheme.background
                    } else {
                        capturedLight = androidx.compose.material3.MaterialTheme.colorScheme.background
                    }
                }
            }
        }
        pumpLooper()
        assertEquals(
            "dark prefs must apply DarkScholarPalette.background",
            DarkScholarPalette.background, capturedDark
        )

        snap = lightSnap // recompose with light prefs
        compose.waitForIdle()
        assertEquals(
            "light prefs must apply LightScholarPalette.background",
            LightScholarPalette.background, capturedLight
        )
        org.junit.Assert.assertNotEquals(
            "dark and light must produce different backgrounds",
            capturedDark, capturedLight
        )
    }

    /**
     * SUSPECTED BUG #4: the floating GlassBottomNav (72dp, bottom-anchored, drawn on
     * top of NavHost content) overlaps the AI Help input row. HomeScreen reserves
     * 120dp bottom clearance for the nav; AiHelpScreen reserves nothing — its
     * input field + send button sit at the very bottom of the screen, underneath
     * the nav. Expected: no intersection between input row bounds and nav bounds.
     */
    @Test
    fun aiHelpInputRowIsNotCoveredByFloatingNav() {
        compose.setContent {
            AuditTheme { ScholarApp(repository = repo, prefs = prefs) }
        }
        pumpLooper()
        compose.onNodeWithContentDescription("AI Help").performClick()
        pumpLooper()

        val inputBounds = compose.onNodeWithTag("ai-input").fetchSemanticsNode().boundsInRoot
        val navItemBounds = compose.onNodeWithContentDescription("AI Help").fetchSemanticsNode().boundsInRoot

        assertFalse(
            "AI Help input row $inputBounds is covered by floating bottom nav $navItemBounds — " +
                "AiHelpScreen has no bottom clearance (HomeScreen reserves 120dp)",
            inputBounds.overlaps(navItemBounds)
        )
    }
}

@androidx.compose.runtime.Composable
private fun AuditTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.lifecycle.compose.LocalLifecycleOwner provides
            androidx.compose.ui.platform.LocalContext.current as androidx.lifecycle.LifecycleOwner
    ) {
        content()
    }
}
