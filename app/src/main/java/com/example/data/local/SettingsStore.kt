package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.baytiDataStore: DataStore<Preferences> by preferencesDataStore(name = "bayti_stock_prefs")

data class UserPrefs(
    val language: String = "ar", // Arabic is default per product identity
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val currency: String = "SAR",
    val defaultSafetyDays: Int = 5,
    val expiryRemindersEnabled: Boolean = true,
    val activeHouseholdId: String? = null,
    val seenFirstMinuteBanner: Boolean = false,
    val offlineModeStarted: Boolean = false,
) {
    val isArabic: Boolean get() = language != "en"
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY = stringPreferencesKey("currency")
        val SAFETY_DAYS = intPreferencesKey("default_safety_days")
        val REMINDERS = booleanPreferencesKey("expiry_reminders")
        val ACTIVE_HOUSEHOLD = stringPreferencesKey("active_household_id")
        val SEEN_BANNER = booleanPreferencesKey("seen_first_minute_banner")
        val OFFLINE_MODE_STARTED = booleanPreferencesKey("offline_mode_started")
    }

    val prefsFlow: Flow<UserPrefs> = context.baytiDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { p ->
        UserPrefs(
            language = p[Keys.LANGUAGE] ?: "ar",
            themeMode = AppThemeMode.entries.firstOrNull { it.name == p[Keys.THEME_MODE] } ?: AppThemeMode.LIGHT,
            currency = p[Keys.CURRENCY] ?: "SAR",
            defaultSafetyDays = (p[Keys.SAFETY_DAYS] ?: 5).coerceIn(0, 365),
            expiryRemindersEnabled = p[Keys.REMINDERS] ?: true,
            activeHouseholdId = p[Keys.ACTIVE_HOUSEHOLD],
            seenFirstMinuteBanner = p[Keys.SEEN_BANNER] ?: false,
            offlineModeStarted = p[Keys.OFFLINE_MODE_STARTED] ?: false,
        )
    }

    suspend fun setLanguage(lang: String) {
        val normalized = if (lang == "en") "en" else "ar"
        context.baytiDataStore.edit { it[Keys.LANGUAGE] = normalized }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.baytiDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setCurrency(code: String) {
        context.baytiDataStore.edit { it[Keys.CURRENCY] = code.uppercase().take(8) }
    }

    suspend fun setDefaultSafetyDays(days: Int) {
        context.baytiDataStore.edit { it[Keys.SAFETY_DAYS] = days.coerceIn(0, 365) }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.baytiDataStore.edit { it[Keys.REMINDERS] = enabled }
    }

    suspend fun setActiveHouseholdId(householdId: String?) {
        context.baytiDataStore.edit { prefs ->
            if (householdId.isNullOrBlank()) prefs.remove(Keys.ACTIVE_HOUSEHOLD)
            else prefs[Keys.ACTIVE_HOUSEHOLD] = householdId
        }
    }

    suspend fun setSeenFirstMinuteBanner(seen: Boolean) {
        context.baytiDataStore.edit { it[Keys.SEEN_BANNER] = seen }
    }

    suspend fun setOfflineModeStarted(started: Boolean) {
        context.baytiDataStore.edit { it[Keys.OFFLINE_MODE_STARTED] = started }
    }
}
