package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "universal_tv_prefs")

data class UserSettings(
    val parentalEnabled: Boolean = false,
    val hasParentalPin: Boolean = false,
    val parentalPinHash: String = "",
    val lockedCategoryKeys: Set<String> = emptySet(),
    val hideLockedCategories: Boolean = false,
    val autoLockAdultCategories: Boolean = true,
    val preferredLiveFormat: String = "m3u8", // "m3u8" or "ts"
    val epgTimeShiftHours: Int = 0,
    val playerAspectMode: Int = 0, // 0=Fit, 1=Fill, 2=Zoom
    val appTheme: String = "spacial", // "algerie", "goldy", "spacial"
    val decoderPreference: String = "hw_first", // "hw_only", "hw_first", or "ffmpeg_prefer"
    val playerEngineMode: String = "auto" // "auto", "exo_hw", "exo_ffmpeg", "ijk"
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val PARENTAL_PIN_HASH = stringPreferencesKey("parental_pin_hash")
        val LOCKED_CATEGORIES = stringSetPreferencesKey("locked_categories")
        val HIDE_LOCKED = booleanPreferencesKey("hide_locked_categories")
        val AUTO_LOCK_ADULT = booleanPreferencesKey("auto_lock_adult")
        val LIVE_FORMAT = stringPreferencesKey("preferred_live_format")
        val EPG_OFFSET_HOURS = intPreferencesKey("epg_offset_hours")
        val PLAYER_ASPECT_MODE = intPreferencesKey("player_aspect_mode")
        val APP_THEME = stringPreferencesKey("app_theme")
        val DECODER_PREFERENCE = stringPreferencesKey("decoder_preference")
        val PLAYER_ENGINE_MODE = stringPreferencesKey("player_engine_mode")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val pinHash = prefs[Keys.PARENTAL_PIN_HASH] ?: ""
        UserSettings(
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            hasParentalPin = pinHash.isNotEmpty(),
            parentalPinHash = pinHash,
            lockedCategoryKeys = prefs[Keys.LOCKED_CATEGORIES] ?: emptySet(),
            hideLockedCategories = prefs[Keys.HIDE_LOCKED] ?: false,
            autoLockAdultCategories = prefs[Keys.AUTO_LOCK_ADULT] ?: true,
            preferredLiveFormat = prefs[Keys.LIVE_FORMAT] ?: "m3u8",
            epgTimeShiftHours = prefs[Keys.EPG_OFFSET_HOURS] ?: 0,
            playerAspectMode = prefs[Keys.PLAYER_ASPECT_MODE] ?: 0,
            appTheme = prefs[Keys.APP_THEME] ?: "spacial",
            decoderPreference = prefs[Keys.DECODER_PREFERENCE] ?: "hw_first",
            playerEngineMode = prefs[Keys.PLAYER_ENGINE_MODE] ?: "auto"
        )
    }

    suspend fun setParentalPin(pin: String) {
        val hash = sha256(pin)
        context.dataStore.edit { prefs ->
            prefs[Keys.PARENTAL_PIN_HASH] = hash
            prefs[Keys.PARENTAL_ENABLED] = true
        }
    }

    suspend fun setParentalEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PARENTAL_ENABLED] = enabled
        }
    }

    suspend fun clearParentalPin() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PARENTAL_PIN_HASH] = ""
            prefs[Keys.PARENTAL_ENABLED] = false
        }
    }

    fun verifyPin(enteredPin: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) return true
        return sha256(enteredPin) == storedHash
    }

    suspend fun toggleCategoryLock(categoryCompositeKey: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_CATEGORIES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(categoryCompositeKey)) {
                current.remove(categoryCompositeKey)
            } else {
                current.add(categoryCompositeKey)
            }
            prefs[Keys.LOCKED_CATEGORIES] = current
        }
    }

    suspend fun setHideLockedCategories(hide: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDE_LOCKED] = hide
        }
    }

    suspend fun setAutoLockAdultCategories(autoLock: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_LOCK_ADULT] = autoLock
        }
    }

    suspend fun setPreferredLiveFormat(format: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LIVE_FORMAT] = format
        }
    }

    suspend fun setEpgTimeShiftHours(hours: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EPG_OFFSET_HOURS] = hours.coerceIn(-12, 12)
        }
    }

    suspend fun setPlayerAspectMode(mode: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAYER_ASPECT_MODE] = mode
        }
    }

    suspend fun setAppTheme(themeId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_THEME] = themeId
        }
    }

    suspend fun setDecoderPreference(preferenceId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DECODER_PREFERENCE] = preferenceId
        }
    }

    suspend fun setPlayerEngineMode(modeId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAYER_ENGINE_MODE] = modeId
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
