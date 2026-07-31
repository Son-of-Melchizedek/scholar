package com.scholar.learning.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scholar_prefs")

/**
 * User preferences — theme, mode, provider settings, streak/XP, daily goal.
 * Persisted in DataStore (fresh start per discovery decision 4).
 */
class ScholarPrefs(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme")                 // aurora|ocean|forest|sunset|space|minimal|classic
        val DARK_MODE = stringPreferencesKey("dark_mode")         // system|light|dark
        val PROVIDER = stringPreferencesKey("provider")           // deepseek|xai|ollama|custom
        val BASE_URL = stringPreferencesKey("base_url")
        val API_KEY = stringPreferencesKey("api_key")
        val MODEL = stringPreferencesKey("model")
        val TEMPERATURE = intPreferencesKey("temperature")        // 0-100
        val STREAK = intPreferencesKey("streak")
        val LAST_ACTIVE_DAY = longPreferencesKey("last_active_day") // epoch day
        val XP = longPreferencesKey("xp")
        val DAILY_GOAL = intPreferencesKey("daily_goal_lessons")
        val LESSONS_TODAY = intPreferencesKey("lessons_today")
        val LESSONS_TODAY_DAY = longPreferencesKey("lessons_today_day")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
    }

    data class PrefsSnapshot(
        val theme: String = "aurora",
        val darkMode: String = "system", // system | light | dark
        val provider: String = "deepseek",
        val baseUrl: String = "",
        val apiKey: String = "",
        val model: String = "",
        val temperature: Int = 55,
        val streak: Int = 0,
        val lastActiveDay: Long = 0L,
        val xp: Long = 0L,
        val dailyGoal: Int = 3,
        val lessonsToday: Int = 0,
        val lessonsTodayDay: Long = 0L,
        val onboardingDone: Boolean = false,
        val reducedMotion: Boolean = false,
        val profileName: String = "Scholar"
    )

    val snapshot: Flow<PrefsSnapshot> = context.dataStore.data.map { p ->
        PrefsSnapshot(
            theme = p[Keys.THEME] ?: "aurora",
            darkMode = p[Keys.DARK_MODE] ?: "system",
            provider = p[Keys.PROVIDER] ?: "deepseek",
            baseUrl = p[Keys.BASE_URL] ?: "",
            apiKey = p[Keys.API_KEY] ?: "",
            model = p[Keys.MODEL] ?: "",
            temperature = p[Keys.TEMPERATURE] ?: 55,
            streak = p[Keys.STREAK] ?: 0,
            lastActiveDay = p[Keys.LAST_ACTIVE_DAY] ?: 0L,
            xp = p[Keys.XP] ?: 0L,
            dailyGoal = p[Keys.DAILY_GOAL] ?: 3,
            lessonsToday = p[Keys.LESSONS_TODAY] ?: 0,
            lessonsTodayDay = p[Keys.LESSONS_TODAY_DAY] ?: 0L,
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
            reducedMotion = p[Keys.REDUCED_MOTION] ?: false,
            profileName = p[Keys.PROFILE_NAME] ?: "Scholar"
        )
    }

    suspend fun current(): PrefsSnapshot = snapshot.first()

    suspend fun setTheme(id: String) = context.dataStore.edit { it[Keys.THEME] = id }

    suspend fun setDarkMode(mode: String) = context.dataStore.edit { it[Keys.DARK_MODE] = mode }

    suspend fun setProviderSettings(provider: String, baseUrl: String, apiKey: String, model: String) {
        context.dataStore.edit {
            it[Keys.PROVIDER] = provider
            it[Keys.BASE_URL] = baseUrl
            it[Keys.API_KEY] = apiKey
            it[Keys.MODEL] = model
        }
    }

    suspend fun setTemperature(t: Int) = context.dataStore.edit { it[Keys.TEMPERATURE] = t.coerceIn(0, 100) }

    suspend fun setDailyGoal(n: Int) = context.dataStore.edit { it[Keys.DAILY_GOAL] = n.coerceIn(1, 20) }

    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }

    suspend fun setReducedMotion(v: Boolean) = context.dataStore.edit { it[Keys.REDUCED_MOTION] = v }

    /** Atomic toggle — read+write inside one edit so rapid double-taps toggle twice. */
    suspend fun toggleReducedMotion() = context.dataStore.edit {
        it[Keys.REDUCED_MOTION] = !(it[Keys.REDUCED_MOTION] ?: false)
    }

    /** Atomic delta — read+write inside one edit so rapid taps can't lose increments. */
    suspend fun adjustDailyGoal(delta: Int) = context.dataStore.edit {
        val current = it[Keys.DAILY_GOAL] ?: 3
        it[Keys.DAILY_GOAL] = (current + delta).coerceIn(1, 20)
    }

    suspend fun setProfileName(name: String) = context.dataStore.edit { it[Keys.PROFILE_NAME] = name }

    /** Streak maintenance: call once per app open. Returns updated streak. */
    suspend fun touchStreak(): Int {
        val s = current()
        val today = System.currentTimeMillis() / 86_400_000L
        return if (s.lastActiveDay == today) {
            s.streak
        } else if (s.lastActiveDay == today - 1) {
            val newStreak = s.streak + 1
            context.dataStore.edit {
                it[Keys.STREAK] = newStreak
                it[Keys.LAST_ACTIVE_DAY] = today
            }
            newStreak
        } else {
            context.dataStore.edit {
                it[Keys.STREAK] = 1
                it[Keys.LAST_ACTIVE_DAY] = today
            }
            1
        }
    }

    /** Record one completed lesson toward the daily goal. */
    suspend fun recordLessonComplete() {
        val s = current()
        val today = System.currentTimeMillis() / 86_400_000L
        val count = if (s.lessonsTodayDay == today) s.lessonsToday + 1 else 1
        context.dataStore.edit {
            it[Keys.LESSONS_TODAY] = count
            it[Keys.LESSONS_TODAY_DAY] = today
            it[Keys.XP] = s.xp + 10
        }
    }

    suspend fun addXp(amount: Long) {
        val s = current()
        context.dataStore.edit { it[Keys.XP] = s.xp + amount }
    }
}
