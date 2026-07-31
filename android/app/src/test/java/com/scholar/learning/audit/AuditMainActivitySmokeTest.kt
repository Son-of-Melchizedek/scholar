package com.scholar.learning.audit

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.scholar.learning.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * REAL-LAUNCH smoke test: starts the actual MainActivity (real onCreate →
 * enableEdgeToEdge → setContent → ScholarApp), not a test-theme wrapper.
 * This is the path device crashes come from — every other app-level test
 * wrapped ScholarApp in a theme that manually provided LocalLifecycleOwner,
 * which masked the activity-compose 1.9.0 LocalLifecycleOwner crash that
 * killed the app on real devices at first frame.
 * Pre-fix (no CompositionLocalProvider, activity-compose 1.9.0), this test
 * throws IllegalStateException: CompositionLocal LocalLifecycleOwner not present.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditMainActivitySmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun realMainActivityLaunchesWithoutCrashing() {
        // The rule has already launched MainActivity and run the real onCreate.
        // If the launch path crashes (LocalLifecycleOwner, theme, DB), this
        // test fails at the rule's setup — the exact device failure mode.
        compose.waitForIdle()
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        // Bottom nav shell rendered (stable node — greeting text depends on
        // DataStore state leaked from other tests in the same JVM).
        compose.onNodeWithContentDescription("Home").assertExists()
    }

    @Test
    fun settingsTabNavigatesToSettingsScreen() {
        compose.waitForIdle()
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        // The Settings tab must exist and navigate to the settings screen
        // (the user-facing complaint: "can't find or access the settings menu").
        compose.onNodeWithContentDescription("Settings").assertExists()
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitForIdle()
        val d2 = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < d2) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        // ProfileScreen's provider section header is rendered.
        compose.onNodeWithText("Model provider").assertExists()
    }
}
