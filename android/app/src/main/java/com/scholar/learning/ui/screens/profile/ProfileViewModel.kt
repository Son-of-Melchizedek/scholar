package com.scholar.learning.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.scholar.learning.data.llm.ProviderPreset
import com.scholar.learning.data.llm.ProviderPresets
import com.scholar.learning.data.prefs.ScholarPrefs
import com.scholar.learning.data.prefs.ScholarPrefs.PrefsSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val prefs: PrefsSnapshot = PrefsSnapshot(),
    val loading: Boolean = true,
    // Staged provider selection + fields — committed only by saveProvider().
    // Deliberately NOT overwritten by prefs.snapshot emissions after the first:
    // unrelated pref writes (theme/dark mode) must not destroy typed-but-unsaved
    // values (adversarial audit: stagedProviderFieldsSurviveUnrelatedPrefsWrite).
    val selectedProvider: String = "deepseek",
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val savedFlash: Boolean = false
) {
    val preset: ProviderPreset get() = ProviderPresets.byId(selectedProvider)
}

/**
 * Profile tab — appearance (theme/dark mode), provider settings, learning prefs.
 * All values persist to DataStore via ScholarPrefs.
 */
class ProfileViewModel(
    private val prefs: ScholarPrefs
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state

    init {
        viewModelScope.launch {
            // Seed staging from the persisted snapshot once, BEFORE collecting —
            // a delayed first emission must never clobber fields the user is
            // already editing (adversarial audit: stagedProviderFieldsSurvive*).
            val s = prefs.current()
            _state.update {
                it.copy(
                    prefs = s,
                    loading = false,
                    selectedProvider = s.provider,
                    baseUrl = s.baseUrl,
                    apiKey = s.apiKey,
                    model = s.model
                )
            }
            prefs.snapshot.collect { snapshot ->
                // Only persisted prefs update; staged fields stay staged.
                _state.update { it.copy(prefs = snapshot, loading = false) }
            }
        }
    }

    fun setProfileName(name: String) = viewModelScope.launch { prefs.setProfileName(name) }

    fun setTheme(id: String) = viewModelScope.launch { prefs.setTheme(id) }

    fun setDarkMode(mode: String) = viewModelScope.launch { prefs.setDarkMode(mode) }

    fun setDailyGoal(n: Int) = viewModelScope.launch { prefs.setDailyGoal(n) }

    /** Adjust by a delta — atomic inside DataStore, rapid taps can't lose updates. */
    fun setDailyGoalDelta(delta: Int) = viewModelScope.launch { prefs.adjustDailyGoal(delta) }

    fun setTemperature(t: Int) = viewModelScope.launch { prefs.setTemperature(t) }

    /** Toggle is atomic inside DataStore — rapid double-taps toggle twice. */
    fun toggleReducedMotion() = viewModelScope.launch { prefs.toggleReducedMotion() }

    /** Switch provider: stage the selection + preset base URL. Staged key/model survive. */
    fun selectProvider(id: String) {
        val preset = ProviderPresets.byId(id)
        _state.update {
            it.copy(
                selectedProvider = id,
                baseUrl = preset.baseUrl // CUSTOM.baseUrl is already "" — no special case
            )
        }
    }

    fun onBaseUrlChange(v: String) = _state.update { it.copy(baseUrl = v) }
    fun onApiKeyChange(v: String) = _state.update { it.copy(apiKey = v) }
    fun onModelChange(v: String) = _state.update { it.copy(model = v) }

    fun saveProvider() {
        val s = _state.value
        viewModelScope.launch {
            prefs.setProviderSettings(s.selectedProvider, s.baseUrl.trim(), s.apiKey.trim(), s.model.trim())
            _state.update { it.copy(savedFlash = true) }
            delay(SAVED_FLASH_MS)
            _state.update { it.copy(savedFlash = false) }
        }
    }

    companion object {
        const val SAVED_FLASH_MS = 1200L

        fun factory(prefs: ScholarPrefs): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ProfileViewModel(prefs) }
            }
    }
}
