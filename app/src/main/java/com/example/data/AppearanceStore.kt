package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ultronDataStore by preferencesDataStore(name = "ultron_prefs")

data class CachedAppearance(
    val themeMode: String = "DARK",
    val accentPreset: String = "sky_emerald",
    val customAccentHex: String = "#38BDF8",
    val wallpaperId: String = "none",
    val customBgUri: String = "",
    val bgBlur: Float = 0f,
    val bgDim: Float = 0.35f,
    val fontScale: String = "DEFAULT",
    val cardDensity: String = "COMFORTABLE",
    val showTasksWidget: Boolean = true,
    val showStreakWidget: Boolean = true,
    val showClassesWidget: Boolean = true,
    val selectedAiProvider: String = "gemini",
    val selectedPersona: String = "friendly_explainer",
    val webSearchEnabled: Boolean = false
)

data class LocalSecurityState(
    val hasPassword: Boolean = false,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L
)

data class CachedFocusTimer(
    val sessionId: String = "",
    val startEpochMs: Long = 0L,
    val durationMinutes: Int = 25,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val accumulatedPauseMs: Long = 0L,
    val pauseStartedMs: Long = 0L,
    val localDateKey: String = ""
)

class AppearanceStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val CUSTOM_ACCENT_HEX = stringPreferencesKey("custom_accent_hex")
        val WALLPAPER_ID = stringPreferencesKey("wallpaper_id")
        val CUSTOM_BG_URI = stringPreferencesKey("custom_bg_uri")
        val BG_BLUR = floatPreferencesKey("bg_blur")
        val BG_DIM = floatPreferencesKey("bg_dim")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val CARD_DENSITY = stringPreferencesKey("card_density")
        val SHOW_TASKS_WIDGET = booleanPreferencesKey("show_tasks_widget")
        val SHOW_STREAK_WIDGET = booleanPreferencesKey("show_streak_widget")
        val SHOW_CLASSES_WIDGET = booleanPreferencesKey("show_classes_widget")
        val SELECTED_AI_PROVIDER = stringPreferencesKey("selected_ai_provider")
        val SELECTED_PERSONA = stringPreferencesKey("selected_persona")
        val WEB_SEARCH_ENABLED = booleanPreferencesKey("web_search_enabled")

        val SEC_PASSWORD_HASH = stringPreferencesKey("sec_password_hash")
        val SEC_PASSWORD_SALT = stringPreferencesKey("sec_password_salt")
        val SEC_FAILED_ATTEMPTS = longPreferencesKey("sec_failed_attempts")
        val SEC_LOCKOUT_UNTIL_MS = longPreferencesKey("sec_lockout_until_ms")

        val FOCUS_SESSION_ID = stringPreferencesKey("focus_session_id")
        val FOCUS_START_MS = longPreferencesKey("focus_start_ms")
        val FOCUS_DURATION_MIN = longPreferencesKey("focus_duration_min")
        val FOCUS_RUNNING = booleanPreferencesKey("focus_running")
        val FOCUS_PAUSED = booleanPreferencesKey("focus_paused")
        val FOCUS_PAUSE_ACC_MS = longPreferencesKey("focus_pause_acc_ms")
        val FOCUS_PAUSE_START_MS = longPreferencesKey("focus_pause_start_ms")
        val FOCUS_DATE_KEY = stringPreferencesKey("focus_date_key")
    }

    val appearanceFlow: Flow<CachedAppearance> = context.ultronDataStore.data.map { p ->
        CachedAppearance(
            themeMode = p[Keys.THEME_MODE] ?: "DARK",
            accentPreset = p[Keys.ACCENT_PRESET] ?: "sky_emerald",
            customAccentHex = p[Keys.CUSTOM_ACCENT_HEX] ?: "#38BDF8",
            wallpaperId = p[Keys.WALLPAPER_ID] ?: "none",
            customBgUri = p[Keys.CUSTOM_BG_URI] ?: "",
            bgBlur = p[Keys.BG_BLUR] ?: 0f,
            bgDim = p[Keys.BG_DIM] ?: 0.35f,
            fontScale = p[Keys.FONT_SCALE] ?: "DEFAULT",
            cardDensity = p[Keys.CARD_DENSITY] ?: "COMFORTABLE",
            showTasksWidget = p[Keys.SHOW_TASKS_WIDGET] ?: true,
            showStreakWidget = p[Keys.SHOW_STREAK_WIDGET] ?: true,
            showClassesWidget = p[Keys.SHOW_CLASSES_WIDGET] ?: true,
            selectedAiProvider = p[Keys.SELECTED_AI_PROVIDER] ?: "gemini",
            selectedPersona = p[Keys.SELECTED_PERSONA] ?: "friendly_explainer",
            webSearchEnabled = p[Keys.WEB_SEARCH_ENABLED] ?: false
        )
    }

    val securityStateFlow: Flow<LocalSecurityState> = context.ultronDataStore.data.map { p ->
        val hash = p[Keys.SEC_PASSWORD_HASH] ?: ""
        val salt = p[Keys.SEC_PASSWORD_SALT] ?: ""
        LocalSecurityState(
            hasPassword = hash.isNotBlank() && salt.isNotBlank(),
            passwordHash = hash,
            passwordSalt = salt,
            failedAttempts = (p[Keys.SEC_FAILED_ATTEMPTS] ?: 0L).toInt(),
            lockoutUntilMs = p[Keys.SEC_LOCKOUT_UNTIL_MS] ?: 0L
        )
    }

    val focusTimerFlow: Flow<CachedFocusTimer> = context.ultronDataStore.data.map { p ->
        CachedFocusTimer(
            sessionId = p[Keys.FOCUS_SESSION_ID] ?: "",
            startEpochMs = p[Keys.FOCUS_START_MS] ?: 0L,
            durationMinutes = (p[Keys.FOCUS_DURATION_MIN] ?: 25L).toInt(),
            isRunning = p[Keys.FOCUS_RUNNING] ?: false,
            isPaused = p[Keys.FOCUS_PAUSED] ?: false,
            accumulatedPauseMs = p[Keys.FOCUS_PAUSE_ACC_MS] ?: 0L,
            pauseStartedMs = p[Keys.FOCUS_PAUSE_START_MS] ?: 0L,
            localDateKey = p[Keys.FOCUS_DATE_KEY] ?: ""
        )
    }

    suspend fun saveAppearance(appearance: CachedAppearance) {
        context.ultronDataStore.edit { p ->
            p[Keys.THEME_MODE] = appearance.themeMode
            p[Keys.ACCENT_PRESET] = appearance.accentPreset
            p[Keys.CUSTOM_ACCENT_HEX] = appearance.customAccentHex
            p[Keys.WALLPAPER_ID] = appearance.wallpaperId
            p[Keys.CUSTOM_BG_URI] = appearance.customBgUri
            p[Keys.BG_BLUR] = appearance.bgBlur
            p[Keys.BG_DIM] = appearance.bgDim
            p[Keys.FONT_SCALE] = appearance.fontScale
            p[Keys.CARD_DENSITY] = appearance.cardDensity
            p[Keys.SHOW_TASKS_WIDGET] = appearance.showTasksWidget
            p[Keys.SHOW_STREAK_WIDGET] = appearance.showStreakWidget
            p[Keys.SHOW_CLASSES_WIDGET] = appearance.showClassesWidget
            p[Keys.SELECTED_AI_PROVIDER] = appearance.selectedAiProvider
            p[Keys.SELECTED_PERSONA] = appearance.selectedPersona
            p[Keys.WEB_SEARCH_ENABLED] = appearance.webSearchEnabled
        }
    }

    suspend fun saveLocalPasswordCredentials(hash: String, salt: String) {
        context.ultronDataStore.edit { p ->
            p[Keys.SEC_PASSWORD_HASH] = hash
            p[Keys.SEC_PASSWORD_SALT] = salt
            p[Keys.SEC_FAILED_ATTEMPTS] = 0L
            p[Keys.SEC_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun saveLockoutState(failedAttempts: Int, lockoutUntilMs: Long) {
        context.ultronDataStore.edit { p ->
            p[Keys.SEC_FAILED_ATTEMPTS] = failedAttempts.toLong()
            p[Keys.SEC_LOCKOUT_UNTIL_MS] = lockoutUntilMs
        }
    }

    suspend fun clearAllLocalData() {
        context.ultronDataStore.edit { it.clear() }
    }

    suspend fun saveFocusTimer(timer: CachedFocusTimer) {
        context.ultronDataStore.edit { p ->
            p[Keys.FOCUS_SESSION_ID] = timer.sessionId
            p[Keys.FOCUS_START_MS] = timer.startEpochMs
            p[Keys.FOCUS_DURATION_MIN] = timer.durationMinutes.toLong()
            p[Keys.FOCUS_RUNNING] = timer.isRunning
            p[Keys.FOCUS_PAUSED] = timer.isPaused
            p[Keys.FOCUS_PAUSE_ACC_MS] = timer.accumulatedPauseMs
            p[Keys.FOCUS_PAUSE_START_MS] = timer.pauseStartedMs
            p[Keys.FOCUS_DATE_KEY] = timer.localDateKey
        }
    }

    suspend fun clearFocusTimer() {
        saveFocusTimer(CachedFocusTimer())
    }
}
