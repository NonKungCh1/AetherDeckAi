package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.omniDataStore: DataStore<Preferences> by preferencesDataStore(name = "omniai_prefs")

data class OmniPrefs(
    val language: AppLanguage = AppLanguage.TH,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val selectedProviderId: String = "openai",
    val selectedModelId: String = "gpt-4o-mini",
    val linuxMode: String = "local", // "local" or "remote"
    val remoteLinuxUrl: String = "",
    val lastSyncAt: Long = 0L,
    val desktopInstalled: Boolean = false
)

class AppPreferences(private val context: Context) {
    private val dataStore = context.applicationContext.omniDataStore

    val prefsFlow: Flow<OmniPrefs> = dataStore.data.map { p ->
        val langCode = p[KEY_LANGUAGE] ?: AppLanguage.TH.code
        val themeStr = p[KEY_THEME] ?: ThemeMode.DARK.name
        OmniPrefs(
            language = if (langCode == AppLanguage.EN.code) AppLanguage.EN else AppLanguage.TH,
            themeMode = ThemeMode.entries.firstOrNull { it.name == themeStr } ?: ThemeMode.DARK,
            selectedProviderId = p[KEY_PROVIDER] ?: "openai",
            selectedModelId = p[KEY_MODEL] ?: "gpt-4o-mini",
            linuxMode = p[KEY_LINUX_MODE] ?: "local",
            remoteLinuxUrl = p[KEY_REMOTE_LINUX_URL] ?: "",
            lastSyncAt = p[KEY_LAST_SYNC] ?: 0L,
            desktopInstalled = p[KEY_DESKTOP_INSTALLED] ?: false
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun setSelectedModel(providerId: String, modelId: String) {
        dataStore.edit {
            it[KEY_PROVIDER] = providerId
            it[KEY_MODEL] = modelId
        }
    }

    suspend fun setLinuxMode(mode: String) {
        dataStore.edit { it[KEY_LINUX_MODE] = mode }
    }

    suspend fun setRemoteLinuxUrl(url: String) {
        dataStore.edit { it[KEY_REMOTE_LINUX_URL] = url.trim() }
    }

    suspend fun setLastSyncAt(timestamp: Long) {
        dataStore.edit { it[KEY_LAST_SYNC] = timestamp }
    }

    suspend fun setDesktopInstalled(installed: Boolean) {
        dataStore.edit { it[KEY_DESKTOP_INSTALLED] = installed }
    }

    companion object {
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_THEME = stringPreferencesKey("theme_mode")
        private val KEY_PROVIDER = stringPreferencesKey("selected_provider_id")
        private val KEY_MODEL = stringPreferencesKey("selected_model_id")
        private val KEY_LINUX_MODE = stringPreferencesKey("linux_mode")
        private val KEY_REMOTE_LINUX_URL = stringPreferencesKey("remote_linux_url")
        private val KEY_LAST_SYNC = longPreferencesKey("last_sync_at")
        private val KEY_DESKTOP_INSTALLED = booleanPreferencesKey("desktop_installed")
    }
}
