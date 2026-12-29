package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.omniDataStore: DataStore<Preferences> by preferencesDataStore(name = "omniai_prefs")

data class ModelGroupMember(
    val providerId: String,
    val modelId: String
)

data class ModelGroup(
    val id: String,
    val name: String,
    val members: List<ModelGroupMember>,
    val synthesizerIndex: Int = 0
) {
    val leadMember: ModelGroupMember?
        get() = members.getOrNull(synthesizerIndex) ?: members.firstOrNull()

    companion object {
        const val GROUP_PROVIDER_ID = "__group__"

        fun encodeList(groups: List<ModelGroup>): String {
            val arr = JSONArray()
            groups.forEach { g ->
                val membersArr = JSONArray()
                g.members.forEach { m ->
                    membersArr.put(
                        JSONObject()
                            .put("providerId", m.providerId)
                            .put("modelId", m.modelId)
                    )
                }
                arr.put(
                    JSONObject()
                        .put("id", g.id)
                        .put("name", g.name)
                        .put("synthesizerIndex", g.synthesizerIndex)
                        .put("members", membersArr)
                )
            }
            return arr.toString()
        }

        fun decodeList(json: String): List<ModelGroup> {
            if (json.isBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id").trim()
                    val name = o.optString("name").trim()
                    val mArr = o.optJSONArray("members") ?: JSONArray()
                    val members = (0 until mArr.length()).mapNotNull { j ->
                        val mo = mArr.optJSONObject(j) ?: return@mapNotNull null
                        val pId = mo.optString("providerId").trim()
                        val mId = mo.optString("modelId").trim()
                        if (pId.isEmpty() || mId.isEmpty()) null else ModelGroupMember(pId, mId)
                    }
                    if (id.isEmpty() || name.isEmpty() || members.isEmpty()) null
                    else ModelGroup(
                        id = id,
                        name = name,
                        members = members,
                        synthesizerIndex = o.optInt("synthesizerIndex", 0).coerceIn(0, (members.size - 1).coerceAtLeast(0))
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class OmniPrefs(
    val language: AppLanguage = AppLanguage.TH,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val selectedProviderId: String = "openai",
    val selectedModelId: String = "gpt-4o-mini",
    val linuxMode: String = "local", // "local" or "remote"
    val remoteLinuxUrl: String = "",
    val lastSyncAt: Long = 0L,
    val desktopInstalled: Boolean = false,
    val desktopBridgeUrl: String = "",
    val chatMode: String = "cloud", // "cloud", "local", "pc"
    val authorizedFolderUri: String = "",
    val authorizedFolderName: String = "",
    val modelGroups: List<ModelGroup> = emptyList(),
    val permissionOnboardingDone: Boolean = false,
    val updateRepoUrl: String = "",
    val lastUpdateCheckAt: Long = 0L,
    val latestKnownVersion: String = "",
    val lastNotifiedVersion: String = ""
)

class AppPreferences(private val context: Context) {
    private val dataStore = context.applicationContext.omniDataStore

    val prefsFlow: Flow<OmniPrefs> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p ->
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
            desktopInstalled = p[KEY_DESKTOP_INSTALLED] ?: false,
            desktopBridgeUrl = p[KEY_DESKTOP_BRIDGE_URL] ?: "",
            chatMode = p[KEY_CHAT_MODE] ?: "cloud",
            authorizedFolderUri = p[KEY_AUTH_FOLDER_URI] ?: "",
            authorizedFolderName = p[KEY_AUTH_FOLDER_NAME] ?: "",
            modelGroups = ModelGroup.decodeList(p[KEY_MODEL_GROUPS].orEmpty()),
            permissionOnboardingDone = p[KEY_PERM_ONBOARDING_DONE] ?: false,
            updateRepoUrl = p[KEY_UPDATE_REPO_URL] ?: "",
            lastUpdateCheckAt = p[KEY_LAST_UPDATE_CHECK_AT] ?: 0L,
            latestKnownVersion = p[KEY_LATEST_KNOWN_VERSION] ?: "",
            lastNotifiedVersion = p[KEY_LAST_NOTIFIED_VERSION] ?: ""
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

    suspend fun setDesktopBridgeUrl(url: String) {
        dataStore.edit { it[KEY_DESKTOP_BRIDGE_URL] = url.trim() }
    }

    suspend fun setChatMode(mode: String) {
        val clean = when (mode.lowercase()) {
            "pc", "local", "cloud" -> mode.lowercase()
            else -> "cloud"
        }
        dataStore.edit { it[KEY_CHAT_MODE] = clean }
    }

    suspend fun setAuthorizedFolder(uriString: String, displayName: String) {
        dataStore.edit {
            it[KEY_AUTH_FOLDER_URI] = uriString
            it[KEY_AUTH_FOLDER_NAME] = displayName
        }
    }

    suspend fun setModelGroups(groups: List<ModelGroup>) {
        dataStore.edit {
            it[KEY_MODEL_GROUPS] = ModelGroup.encodeList(groups)
        }
    }

    suspend fun setPermissionOnboardingDone(done: Boolean) {
        dataStore.edit {
            it[KEY_PERM_ONBOARDING_DONE] = done
        }
    }

    suspend fun setUpdateRepoUrl(repo: String) {
        dataStore.edit {
            it[KEY_UPDATE_REPO_URL] = repo.trim()
        }
    }

    suspend fun setUpdateCheckMetadata(
        checkedAt: Long,
        latestVersion: String? = null,
        notifiedVersion: String? = null
    ) {
        dataStore.edit { p ->
            p[KEY_LAST_UPDATE_CHECK_AT] = checkedAt
            if (latestVersion != null) p[KEY_LATEST_KNOWN_VERSION] = latestVersion
            if (notifiedVersion != null) p[KEY_LAST_NOTIFIED_VERSION] = notifiedVersion
        }
    }

    suspend fun applySyncedSettings(
        languageCode: String,
        themeModeName: String,
        selectedProviderId: String,
        selectedModelId: String,
        linuxMode: String,
        remoteLinuxUrl: String,
        modelGroupsJson: String,
        desktopInstalled: Boolean
    ) {
        dataStore.edit { p ->
            p[KEY_LANGUAGE] = if (languageCode == AppLanguage.EN.code) AppLanguage.EN.code else AppLanguage.TH.code
            p[KEY_THEME] = ThemeMode.entries.firstOrNull { it.name == themeModeName }?.name ?: ThemeMode.DARK.name
            if (selectedProviderId.isNotBlank()) p[KEY_PROVIDER] = selectedProviderId
            if (selectedModelId.isNotBlank()) p[KEY_MODEL] = selectedModelId
            p[KEY_LINUX_MODE] = if (linuxMode == "remote") "remote" else "local"
            p[KEY_REMOTE_LINUX_URL] = remoteLinuxUrl
            if (modelGroupsJson.isNotBlank()) p[KEY_MODEL_GROUPS] = modelGroupsJson
            p[KEY_DESKTOP_INSTALLED] = desktopInstalled
        }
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
        private val KEY_DESKTOP_BRIDGE_URL = stringPreferencesKey("desktop_bridge_url")
        private val KEY_CHAT_MODE = stringPreferencesKey("chat_mode")
        private val KEY_AUTH_FOLDER_URI = stringPreferencesKey("authorized_folder_uri")
        private val KEY_AUTH_FOLDER_NAME = stringPreferencesKey("authorized_folder_name")
        private val KEY_MODEL_GROUPS = stringPreferencesKey("model_groups_json")
        private val KEY_PERM_ONBOARDING_DONE = booleanPreferencesKey("permission_onboarding_done")
        private val KEY_UPDATE_REPO_URL = stringPreferencesKey("update_repo_url")
        private val KEY_LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        private val KEY_LATEST_KNOWN_VERSION = stringPreferencesKey("latest_known_version")
        private val KEY_LAST_NOTIFIED_VERSION = stringPreferencesKey("last_notified_version")
    }
}
