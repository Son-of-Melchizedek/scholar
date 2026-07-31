package com.scholar.learning.audit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.ui.screens.profile.ProfileViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * ADVERSARIAL AUDIT — Profile rapid-fire + state corruption (chunk10/11).
 * Complements AuditProfileViewModelTest (staged-field clobber, key round-trip)
 * with the rapid-fire / stale-read / save-outcome attacks.
 * Every failing test = confirmed bug regression test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditProfileRapidFireTest {

    private lateinit var context: Context
    private lateinit var prefs: ScholarPrefs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = ScholarPrefs(context)
        // DataStore is a process-wide singleton — reset state-sensitive keys so
        // tests are order-independent across the whole test JVM.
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

    /**
     * BUG: the snapshot collector (ProfileViewModel.init) overwrites staged
     * apiKey/baseUrl/model on EVERY DataStore emission. Slider spam while the
     * user is typing their key clobbers the typed key BEFORE saveProvider()
     * reads it — so the user taps Save and an EMPTY api key is persisted.
     * saveProvider() must persist what the user actually staged.
     */
    @Test
    fun saveAfterSliderSpamPersistsTheTypedApiKey() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.onApiKeyChange("sk-abc123")
        vm.setTemperature(60)
        vm.setTemperature(61)
        vm.setTemperature(62) // slider spam while the key is staged
        vm.saveProvider()
        pumpLooper()
        runBlocking {
            assertEquals(
                "saved an EMPTY api key — the typed key was clobbered by slider-driven " +
                    "snapshot emissions before saveProvider() captured it",
                "sk-abc123", prefs.current().apiKey
            )
        }
    }

    /**
     * BUG: same collector clobber, triggered by a dark-mode toggle (attack
     * surface: toggling dark mode + theme + provider simultaneously). The
     * staged provider fields must survive an appearance change.
     */
    @Test
    fun stagedProviderFieldsSurviveDarkModeAndThemeToggle() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.onBaseUrlChange("https://staged.example/v1")
        vm.onApiKeyChange("sk-abc123")
        vm.onModelChange("staged-model")
        vm.setDarkMode("dark")
        vm.setTheme("ocean")
        pumpLooper()
        assertEquals("staged apiKey must survive dark mode + theme toggles", "sk-abc123", vm.state.value.apiKey)
        assertEquals("staged baseUrl must survive dark mode + theme toggles", "https://staged.example/v1", vm.state.value.baseUrl)
        assertEquals("staged model must survive dark mode + theme toggles", "staged-model", vm.state.value.model)
    }

    /**
     * BUG: toggleReducedMotion() reads _state.value.prefs.reducedMotion inside
     * the launched coroutine. Two rapid taps both read the stale pre-toggle
     * value (false) and both write true — the second tap's intent is lost and
     * the toggle does not toggle.
     */
    @Test
    fun rapidReducedMotionDoubleTapStillToggles() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.toggleReducedMotion()
        vm.toggleReducedMotion() // second tap must flip it back to false
        pumpLooper()
        runBlocking {
            assertFalse(
                "rapid double-tap left reducedMotion=true — second write re-read the stale " +
                    "snapshot (false) and wrote true again; toggle intent lost",
                prefs.current().reducedMotion
            )
        }
    }

    /**
     * BUG: the UI decrements with setDailyGoal(state.prefs.dailyGoal - 1), but
     * state.prefs.dailyGoal only refreshes after each DataStore write round-trips
     * through the collector. Two rapid taps both read the same stale value and
     * both write the same result — one decrement is silently lost.
     */
    @Test
    fun rapidDailyGoalDecrementsAreNotLost() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.setDailyGoal(5)
        pumpLooper()
        // ProfileScreen's stepper now uses delta-based atomic updates — two rapid
        // taps must both land (5 -> 4 -> 3).
        vm.setDailyGoalDelta(-1)
        vm.setDailyGoalDelta(-1)
        pumpLooper()
        runBlocking {
            assertEquals(
                "rapid double-decrement must apply both taps (5 -> 3)",
                3, prefs.current().dailyGoal
            )
        }
    }
}
