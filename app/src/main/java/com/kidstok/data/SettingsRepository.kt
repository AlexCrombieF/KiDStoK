package com.kidstok.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kidstok.core.model.FailurePolicy
import com.kidstok.core.model.ParentSettings
import com.kidstok.core.model.Subject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "kidstok_settings")

/**
 * Persists ParentSettings (brief §4 SettingsRepository) and the PIN.
 *
 * The PIN gates the settings UI (brief §7). NOTE: storing a PIN in DataStore is
 * tamper-resistant against a child, not against a rooted device — that's an
 * acceptable threat model for the MVP and is flagged in the README.
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val SWIPES = intPreferencesKey("swipes_per_task")
        val ATTEMPTS = intPreferencesKey("attempts_per_task")
        val SUBJECTS = stringSetPreferencesKey("active_subjects")
        val AGE_MIN = intPreferencesKey("age_band_min")
        val AGE_MAX = intPreferencesKey("age_band_max")
        val ON_FAILURE = stringPreferencesKey("on_failure")
        val COOLDOWN = intPreferencesKey("cooldown_seconds")
        val ADAPTIVE = booleanPreferencesKey("adaptive_difficulty")
        val SUPPORTED_APPS = stringSetPreferencesKey("supported_apps")
        val PIN = stringPreferencesKey("parent_pin")
    }

    val settings: Flow<ParentSettings> = context.dataStore.data.map { p ->
        val defaults = ParentSettings()
        ParentSettings(
            swipesPerTask = p[Keys.SWIPES] ?: defaults.swipesPerTask,
            attemptsPerTask = p[Keys.ATTEMPTS] ?: defaults.attemptsPerTask,
            activeSubjects = p[Keys.SUBJECTS]?.mapNotNull { runCatching { Subject.valueOf(it) }.getOrNull() }?.toSet()
                ?: defaults.activeSubjects,
            ageBandMin = p[Keys.AGE_MIN] ?: defaults.ageBandMin,
            ageBandMax = p[Keys.AGE_MAX] ?: defaults.ageBandMax,
            onFailure = p[Keys.ON_FAILURE]?.let { runCatching { FailurePolicy.valueOf(it) }.getOrNull() }
                ?: defaults.onFailure,
            cooldownSeconds = p[Keys.COOLDOWN] ?: defaults.cooldownSeconds,
            adaptiveDifficulty = p[Keys.ADAPTIVE] ?: defaults.adaptiveDifficulty,
            supportedApps = p[Keys.SUPPORTED_APPS] ?: defaults.supportedApps
        )
    }

    /** Snapshot for non-Compose callers (the AccessibilityService). */
    suspend fun current(): ParentSettings = settings.first()

    suspend fun update(s: ParentSettings) {
        context.dataStore.edit { p ->
            p[Keys.SWIPES] = s.swipesPerTask
            p[Keys.ATTEMPTS] = s.attemptsPerTask
            p[Keys.SUBJECTS] = s.activeSubjects.map { it.name }.toSet()
            p[Keys.AGE_MIN] = s.ageBandMin
            p[Keys.AGE_MAX] = s.ageBandMax
            p[Keys.ON_FAILURE] = s.onFailure.name
            p[Keys.COOLDOWN] = s.cooldownSeconds
            p[Keys.ADAPTIVE] = s.adaptiveDifficulty
            p[Keys.SUPPORTED_APPS] = s.supportedApps
        }
    }

    // --- PIN (brief §7) ---

    val pinFlow: Flow<String?> = context.dataStore.data.map { it[Keys.PIN] }

    suspend fun isPinSet(): Boolean = pinFlow.first() != null

    suspend fun setPin(pin: String) {
        context.dataStore.edit { it[Keys.PIN] = pin }
    }

    suspend fun checkPin(pin: String): Boolean = pinFlow.first() == pin
}
