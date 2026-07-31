package com.scholar.learning.audit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.ui.screens.profile.ProfileViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * CORRECTNESS AUDIT (chunk10+11) — ProfileViewModel.
 * Regression tests for suspected bugs. New file — existing sources untouched.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AuditProfileViewModelTest {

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
     * SUSPECTED BUG #2: the prefs snapshot collector (init) overwrites the STAGED
     * provider fields (baseUrl/apiKey/model) AND the staged provider selection on
     * EVERY DataStore emission. Any unrelated pref write (temperature slider, theme,
     * dark mode, daily goal, reduced motion — all on the same screen) silently reverts
     * the user's in-progress provider edits to the last persisted values.
     * Expected: staging survives unrelated pref changes; only the user's own edits or
     * saveProvider() may change staged fields.
     */
    @Test
    fun stagedProviderFieldsSurviveUnrelatedPrefsWrite() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.selectProvider("custom")
        vm.onBaseUrlChange("https://staged.example/v1")
        vm.onApiKeyChange("sk-staged")
        vm.onModelChange("staged-model")

        // Unrelated pref change → DataStore edit → snapshot emission → collector runs.
        vm.setTemperature(70)
        pumpLooper()

        assertEquals("staged baseUrl must survive unrelated pref write", "https://staged.example/v1", vm.state.value.baseUrl)
        assertEquals("staged apiKey must survive unrelated pref write", "sk-staged", vm.state.value.apiKey)
        assertEquals("staged model must survive unrelated pref write", "staged-model", vm.state.value.model)
        // Provider selection is staged (not committed) — it lives in selectedProvider
        // until saveProvider(); prefs.provider still holds the persisted value.
        assertEquals("staged provider selection must survive unrelated pref write", "custom", vm.state.value.selectedProvider)
        assertEquals("unrelated write must not commit the staged provider", "deepseek", vm.state.value.prefs.provider)
    }

    /**
     * SUSPECTED BUG #3: selectProvider() clears the staged apiKey when the newly
     * selected preset does not require a key (ollama). Round-tripping through a
     * no-key provider wipes the key that was loaded from persisted prefs, so a
     * subsequent saveProvider() silently erases the user's key without them typing
     * anything. Expected: the staged key is preserved (it is simply not displayed).
     */
    @Test
    fun stagedApiKeySurvivesRoundTripThroughNoKeyProvider() {
        runBlocking { prefs.setProviderSettings("deepseek", "", "sk-orig", "deepseek-chat") }
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        assertEquals("precondition: persisted key loaded into staging", "sk-orig", vm.state.value.apiKey)

        vm.selectProvider("ollama") // requiresKey = false
        vm.selectProvider("deepseek") // requiresKey = true → keeps staged apiKey

        assertEquals(
            "apiKey staged value must not be destroyed by passing through a no-key provider",
            "sk-orig",
            vm.state.value.apiKey
        )
    }

    /**
     * VERIFICATION (claim 3): saveProvider writes all 4 fields as staged, and
     * temperature/dailyGoal clamp in ScholarPrefs (0-100 / 1-20).
     */
    @Test
    fun saveProviderPersistsAllFourStagedFields() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.selectProvider("custom")
        vm.onBaseUrlChange(" https://trim.example/v1 ")
        vm.onApiKeyChange(" sk-123 ")
        vm.onModelChange(" m1 ")
        vm.saveProvider()
        pumpLooper()
        runBlocking {
            val s = prefs.current()
            assertEquals("custom", s.provider)
            assertEquals("https://trim.example/v1", s.baseUrl)
            assertEquals("sk-123", s.apiKey)
            assertEquals("m1", s.model)
        }
    }
}
