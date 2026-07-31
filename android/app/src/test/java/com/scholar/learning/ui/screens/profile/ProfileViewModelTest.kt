package com.scholar.learning.ui.screens.profile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.scholar.learning.data.prefs.ScholarPrefs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ProfileViewModelTest {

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
        }
    }

    private fun pumpLooper() {
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun setThemePersists() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.setTheme("ocean")
        pumpLooper()
        runBlocking { assertEquals("ocean", prefs.current().theme) }
    }

    @Test
    fun setDarkModePersists() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.setDarkMode("dark")
        pumpLooper()
        runBlocking { assertEquals("dark", prefs.current().darkMode) }
    }

    @Test
    fun saveProviderPersistsAllFields() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.selectProvider("custom")
        vm.onBaseUrlChange("https://my-endpoint.example/v1")
        vm.onApiKeyChange("sk-test-123")
        vm.onModelChange("my-model")
        vm.saveProvider()
        pumpLooper()

        runBlocking {
            val s = prefs.current()
            assertEquals("custom", s.provider)
            assertEquals("https://my-endpoint.example/v1", s.baseUrl)
            assertEquals("sk-test-123", s.apiKey)
            assertEquals("my-model", s.model)
        }
    }

    @Test
    fun selectProviderStagesPresetDefaults() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.selectProvider("deepseek")
        assertEquals("https://api.deepseek.com/v1", vm.state.value.baseUrl)
        assertEquals("deepseek", vm.state.value.selectedProvider)
        // Staged API key survives switching through a no-key provider.
        vm.onApiKeyChange("sk-typed")
        vm.selectProvider("ollama")
        assertEquals("sk-typed", vm.state.value.apiKey)
        assertEquals("http://10.0.2.2:11434/v1", vm.state.value.baseUrl)
        assertEquals("ollama", vm.state.value.selectedProvider)
    }

    @Test
    fun dailyGoalAndTemperatureClamp() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.setDailyGoal(99)
        vm.setTemperature(250)
        pumpLooper()
        runBlocking {
            assertEquals(20, prefs.current().dailyGoal)   // coerced to max
            assertEquals(100, prefs.current().temperature) // coerced to max
        }
        vm.setDailyGoal(0)
        pumpLooper()
        runBlocking { assertEquals(1, prefs.current().dailyGoal) } // coerced to min
    }

    @Test
    fun reducedMotionToggles() {
        val vm = ProfileViewModel(prefs)
        pumpLooper()
        vm.toggleReducedMotion()
        pumpLooper()
        runBlocking { assertEquals(true, prefs.current().reducedMotion) }
        vm.toggleReducedMotion()
        pumpLooper()
        runBlocking { assertEquals(false, prefs.current().reducedMotion) }
    }
}
