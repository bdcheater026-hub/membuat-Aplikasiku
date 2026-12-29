package com.example.aplikasiku.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * AppSettingsDataStore.kt
 *
 * File ini pakai Jetpack DataStore Preferences buat nyimpan pengaturan aplikasi yang sifatnya
 * NON-SENSITIF (bukan password atau token), yaitu:
 * - Pilihan tema Light Mode / Dark Mode
 * - Switch aktif/nonaktif notifikasi deadline (master, pengingat 24 jam, 1 jam, dan suara)
 *
 * Kenapa dipisah dari TokenManager?
 * Karena token sensitif masuk ke EncryptedSharedPreferences (AES-256), sedangkan preferensi UI
 * cukup masuk ke DataStore yang ringan, asynchronous, dan reaktif pakai Kotlin Flow.
 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aplikasiku_settings"
)

data class AppSettings(
    val darkMode: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val reminder24hEnabled: Boolean = true,
    val reminder1hEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val notificationPromptShown: Boolean = false
)

class AppSettingsDataStore(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore

    // Aliran Flow yang otomatis memberi kabar ke UI kalau ada pengaturan yang diubah user
    val settingsFlow: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            darkMode = prefs[KEY_DARK_MODE] ?: false,
            notificationsEnabled = prefs[KEY_NOTIF_ENABLED] ?: true,
            reminder24hEnabled = prefs[KEY_REMINDER_24H] ?: true,
            reminder1hEnabled = prefs[KEY_REMINDER_1H] ?: true,
            soundEnabled = prefs[KEY_SOUND_ENABLED] ?: true,
            notificationPromptShown = prefs[KEY_NOTIF_PROMPT_SHOWN] ?: false
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        dataStore.edit { it[KEY_DARK_MODE] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIF_ENABLED] = enabled }
    }

    suspend fun setReminder24hEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_REMINDER_24H] = enabled }
    }

    suspend fun setReminder1hEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_REMINDER_1H] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUND_ENABLED] = enabled }
    }

    suspend fun setNotificationPromptShown(shown: Boolean) {
        dataStore.edit { it[KEY_NOTIF_PROMPT_SHOWN] = shown }
    }

    companion object {
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode")
        private val KEY_NOTIF_ENABLED = booleanPreferencesKey("notifications_enabled")
        private val KEY_REMINDER_24H = booleanPreferencesKey("reminder_24h_enabled")
        private val KEY_REMINDER_1H = booleanPreferencesKey("reminder_1h_enabled")
        private val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        private val KEY_NOTIF_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
    }
}
