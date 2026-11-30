package com.droiddesk.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "droiddesk")

class SettingsRepository(context: Context) {

    private val dataStore = context.settingsDataStore

    val autoStartOnConnect: Flow<Boolean> = dataStore.data.map { it[AUTO_START] ?: true }
    val startOnBoot: Flow<Boolean> = dataStore.data.map { it[START_ON_BOOT] ?: false }
    val showClock: Flow<Boolean> = dataStore.data.map { it[SHOW_CLOCK] ?: true }
    val wallpaperColor: Flow<String> = dataStore.data.map { it[WALLPAPER_COLOR] ?: DEFAULT_WALLPAPER }
    val restoreSession: Flow<Boolean> = dataStore.data.map { it[RESTORE_SESSION] ?: true }
    val webAccess: Flow<Boolean> = dataStore.data.map { it[WEB_ACCESS] ?: false }
    val webToken: Flow<String> = dataStore.data.map { it[WEB_TOKEN] ?: "" }

    suspend fun setAutoStartOnConnect(value: Boolean) {
        dataStore.edit { it[AUTO_START] = value }
    }

    suspend fun setStartOnBoot(value: Boolean) {
        dataStore.edit { it[START_ON_BOOT] = value }
    }

    suspend fun setShowClock(value: Boolean) {
        dataStore.edit { it[SHOW_CLOCK] = value }
    }

    suspend fun setWallpaperColor(value: String) {
        dataStore.edit { it[WALLPAPER_COLOR] = value }
    }

    suspend fun setRestoreSession(value: Boolean) {
        dataStore.edit { it[RESTORE_SESSION] = value }
    }

    suspend fun setWebAccess(value: Boolean) {
        dataStore.edit { it[WEB_ACCESS] = value }
    }

    suspend fun ensureWebToken(): String {
        val current = webToken.first()
        if (current.isNotEmpty()) return current
        val token = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16)
        dataStore.edit { it[WEB_TOKEN] = token }
        return token
    }

    suspend fun autoStartEnabled(): Boolean = autoStartOnConnect.first()
    suspend fun startOnBootEnabled(): Boolean = startOnBoot.first()
    suspend fun restoreSessionEnabled(): Boolean = restoreSession.first()

    companion object {
        const val DEFAULT_WALLPAPER = "#1A237E"
        private val AUTO_START = booleanPreferencesKey("auto_start_on_connect")
        private val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
        private val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        private val WALLPAPER_COLOR = stringPreferencesKey("wallpaper_color")
        private val RESTORE_SESSION = booleanPreferencesKey("restore_session")
        private val WEB_ACCESS = booleanPreferencesKey("web_access")
        private val WEB_TOKEN = stringPreferencesKey("web_token")
    }
}
