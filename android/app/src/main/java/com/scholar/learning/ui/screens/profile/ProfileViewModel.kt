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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val prefs: PrefsSnapshot = PrefsSnapshot(),
    val loading: Boolean = true,
    // Editable provider fields (staged until Save)
    val baseUrl: String = "",
    val apiKey: String = "",
    val model: String = "",
    val savedFlash: Boolean = false
) {
    val preset: ProviderPreset get() = ProviderPresets.byId(prefs.provider)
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
            prefs.snapshot.collect { snapshot ->
                _state.update {
                    it.copy(
                        prefs = snapshot,
                        loading = false,
                        baseUrl = snapshot.baseUrl,
                        apiKey = snapshot.apiKey,
                        model = snapshot.model
                    )
                }
            }
        }
    }

    fun setProfileName(name: String) = launch { prefs.setProfileName(name) }

    fun setTheme(id: String) = launch { prefs.setTheme(id) }

    fun setDarkMode(mode: String) = launch { prefs.setDarkMode(mode) }

    fun setDailyGoal(n: Int) = launch { prefs.setDailyGoal(n) }

    fun setTemperature(t: Int) = launch { prefs.setTemperature(t) }

    fun toggleReducedMotion() = launch {
        prefs.setReducedMotion(!_state.value.prefs.reducedMotion)
    }

    /** Switch provider — resets the staged fields to the preset's defaults. */
    fun selectProvider(id: String) {
        val preset = ProviderPresets.byId(id)
        _state.update {
            it.copy(
                prefs = it.prefs.copy(provider = id),
                baseUrl = if (id == "custom") "" else preset.baseUrl,
                apiKey = if (preset.requiresKey) it.apiKey else "",
                model = ""
            )
        }
    }

    fun onBaseUrlChange(v: String) = _state.update { it.copy(baseUrl = v) }
    fun onApiKeyChange(v: String) = _state.update { it.copy(apiKey = v) }
    fun onModelChange(v: String) = _state.update { it.copy(model = v) }

    fun saveProvider() {
        val s = _state.value
        launch {
            prefs.setProviderSettings(s.prefs.provider, s.baseUrl.trim(), s.apiKey.trim(), s.model.trim())
            _state.update { it.copy(savedFlash = true) }
            kotlinx.coroutines.delay(1200)
            _state.update { it.copy(savedFlash = false) }
        }
    }

    private fun launch(block: suspend () -> Unit) = viewModelScope.launch { block() }

    companion object {
        fun factory(prefs: ScholarPrefs): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { ProfileViewModel(prefs) }
            }
    }
}
