package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AttachmentManager
import com.example.data.local.ChatAttachment
import com.example.data.local.ConversationEntity
import com.example.data.local.FolderFileEntry
import com.example.data.local.LinuxLogEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MessageEntity
import com.example.data.local.ModelGroup
import com.example.data.local.ModelGroupMember
import com.example.data.local.OmniPrefs
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.SecureKeyVault
import com.example.data.local.SkillEntity
import com.example.BuildConfig
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.AppUpdateManager
import com.example.data.remote.DesktopBridgeClient
import com.example.data.remote.DesktopHealthStatus
import com.example.data.remote.ImportedSkillDraft
import com.example.data.remote.McpClient
import com.example.data.remote.McpDiscoverResult
import com.example.data.remote.ProviderQuotaState
import com.example.data.remote.ProviderQuotaTracker
import com.example.data.remote.UpdateCheckResult
import com.example.data.remote.VirtualFile
import com.example.di.AppContainer
import java.io.File
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

sealed interface TestStatus {
    data object Idle : TestStatus
    data object Testing : TestStatus
    data class Success(val message: String) : TestStatus
    data class AuthRequired(val authUrl: String, val message: String) : TestStatus
    data class Error(val message: String) : TestStatus
}

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: AppReleaseInfo) : UpdateUiState
    data class Downloading(val release: AppReleaseInfo, val progress: Float) : UpdateUiState
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class OmniViewModel(private val container: AppContainer) : ViewModel() {

    val prefs: StateFlow<OmniPrefs> = container.preferences.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OmniPrefs())

    val isOnline: StateFlow<Boolean> = container.networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), container.networkMonitor.isCurrentlyOnline())

    val configuredKeys: StateFlow<Set<String>> = container.keyVault.configuredKeys

    val conversations: StateFlow<List<ConversationEntity>> = container.database.conversationDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val providers: StateFlow<List<ProviderConfigEntity>> = container.database.providerDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mcpServers: StateFlow<List<McpServerEntity>> = container.database.mcpDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val skills: StateFlow<List<SkillEntity>> = container.database.skillDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val linuxLogs: StateFlow<List<LinuxLogEntity>> = container.database.linuxLogDao().observeLogs("default")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val linuxFiles: StateFlow<List<VirtualFile>> = container.linuxEngine.files
    val previewHtml: StateFlow<String?> = container.linuxEngine.previewHtml
    val requestedBrowserUrl: StateFlow<String?> = container.linuxEngine.requestedBrowserUrl

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<MessageEntity>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList())
            else container.database.messageDao().observeForConversation(convId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    var currentDraft: String = ""

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isRunningLinux = MutableStateFlow(false)
    val isRunningLinux: StateFlow<Boolean> = _isRunningLinux.asStateFlow()

    private val _providerTestStatus = MutableStateFlow<Map<String, TestStatus>>(emptyMap())
    val providerTestStatus: StateFlow<Map<String, TestStatus>> = _providerTestStatus.asStateFlow()

    private val _mcpTestStatus = MutableStateFlow<Map<String, TestStatus>>(emptyMap())
    val mcpTestStatus: StateFlow<Map<String, TestStatus>> = _mcpTestStatus.asStateFlow()

    val providerQuotas: StateFlow<Map<String, ProviderQuotaState>> = ProviderQuotaTracker.states

    private val _desktopBridgeStatus = MutableStateFlow<DesktopHealthStatus?>(null)
    val desktopBridgeStatus: StateFlow<DesktopHealthStatus?> = _desktopBridgeStatus.asStateFlow()

    private val _linkedDesktops = MutableStateFlow<List<com.example.data.sync.SyncedDevice>>(emptyList())
    val linkedDesktops: StateFlow<List<com.example.data.sync.SyncedDevice>> = _linkedDesktops.asStateFlow()

    private val _isDiscoveringDesktops = MutableStateFlow(false)
    val isDiscoveringDesktops: StateFlow<Boolean> = _isDiscoveringDesktops.asStateFlow()

    private val _activeWorkStatus = MutableStateFlow("")
    val activeWorkStatus: StateFlow<String> = _activeWorkStatus.asStateFlow()

    private val _activeWorkStartedAtMs = MutableStateFlow(0L)
    val activeWorkStartedAtMs: StateFlow<Long> = _activeWorkStartedAtMs.asStateFlow()

    fun getDesktopBridgeToken(): String =
        container.keyVault.getSecret(SecureKeyVault.DESKTOP_BRIDGE_TOKEN).orEmpty()

    fun refreshLinkedDesktops(silent: Boolean = false) {
        viewModelScope.launch {
            if (_currentUser.value == null) {
                _linkedDesktops.value = emptyList()
                if (!silent) _events.tryEmit("กรุณาเข้าสู่ระบบบัญชี Google เดียวกับคอมก่อน")
                return@launch
            }
            _isDiscoveringDesktops.value = true
            try {
                val res = container.cloudSync.fetchLinkedDesktops()
                res.fold(
                    onSuccess = { devices ->
                        _linkedDesktops.value = devices
                        if (!silent) {
                            _events.tryEmit(
                                if (devices.isEmpty()) "ยังไม่พบคอมที่ล็อกอินบัญชีเดียวกัน (เปิด AetherDeckAi บนคอมแล้วล็อกอิน Google)"
                                else "พบคอม ${devices.size} เครื่องในบัญชีเดียวกัน"
                            )
                        }
                    },
                    onFailure = { e ->
                        if (!silent) _events.tryEmit("ค้นหาคอมไม่สำเร็จ: ${e.localizedMessage ?: "error"}")
                    }
                )
            } finally {
                _isDiscoveringDesktops.value = false
            }
        }
    }

    fun connectToLinkedDesktop(device: com.example.data.sync.SyncedDevice) {
        viewModelScope.launch {
            val signedInUser = _currentUser.value
            if (signedInUser == null) {
                _events.tryEmit("กรุณาเข้าสู่ระบบบัญชี Google ก่อนเชื่อมต่อคอม")
                return@launch
            }
            val mobileEmail = signedInUser.email.orEmpty().trim().lowercase()
            val pcEmail = device.accountEmail.trim().lowercase()
            if (mobileEmail.isNotBlank() && pcEmail.isNotBlank() && mobileEmail != pcEmail) {
                _events.tryEmit("บัญชีไม่ตรงกัน: ต้องใช้บัญชี Google เดียวกันทั้งมือถือและคอม")
                return@launch
            }
            if (device.pairingToken.isBlank()) {
                _events.tryEmit("เครื่อง ${device.deviceName} ยังไม่มี Pairing Token — เปิดแอปบนคอมแล้วลองใหม่")
                return@launch
            }
            val candidates = buildList {
                device.lanUrls.forEach { u ->
                    val norm = DesktopBridgeClient.normalizeUrl(u)
                    if (norm.isNotBlank()) add(norm)
                }
                val tunnel = DesktopBridgeClient.normalizeUrl(device.tunnelUrl)
                if (tunnel.isNotBlank()) add(tunnel)
            }.distinct()

            if (candidates.isEmpty()) {
                _events.tryEmit("ไม่พบที่อยู่เชื่อมต่อของเครื่อง ${device.deviceName}")
                return@launch
            }

            _events.tryEmit("กำลังเชื่อม ${device.deviceName}...")
            var lastErr = ""
            for (url in candidates) {
                val status = DesktopBridgeClient.checkStatus(url, device.pairingToken, signedInUser.email.orEmpty())
                if (status.ok) {
                    container.preferences.setDesktopBridgeUrl(url)
                    container.keyVault.setSecret(SecureKeyVault.DESKTOP_BRIDGE_TOKEN, device.pairingToken.trim())
                    _desktopBridgeStatus.value = status
                    syncAiModelsToDesktop(includeApiKey = false, urlOverride = url, tokenOverride = device.pairingToken, silent = true)
                    val extText = if (status.extensionConnected) "Extension พร้อม" else "ยังไม่เชื่อม Extension"
                    _events.tryEmit("เชื่อม ${device.deviceName} (v${status.version}) สำเร็จ • $extText")
                    return@launch
                }
                lastErr = status.error.orEmpty()
            }
            _desktopBridgeStatus.value = DesktopHealthStatus(false, device.version, device.accountEmail, false, device.platform, lastErr.ifBlank { "ต่อไม่ถึงเครื่องคอม" })
            _events.tryEmit("เชื่อม ${device.deviceName} ไม่สำเร็จ: ${lastErr.ifBlank { "ตรวจว่าเปิดคอมและอยู่ Wi-Fi เดียวกันหรือเปิด Remote Tunnel" }}")
        }
    }

    fun saveDesktopBridgeConfig(url: String, token: String) {
        viewModelScope.launch {
            val cleanUrl = DesktopBridgeClient.normalizeUrl(url)
            container.preferences.setDesktopBridgeUrl(cleanUrl)
            if (token.isNotBlank()) {
                container.keyVault.setSecret(SecureKeyVault.DESKTOP_BRIDGE_TOKEN, token.trim())
            }
            if (cleanUrl.isNotBlank()) {
                testDesktopBridge(cleanUrl, token.ifBlank { getDesktopBridgeToken() })
            } else {
                _desktopBridgeStatus.value = null
                if (prefs.value.chatMode == "pc") {
                    container.preferences.setChatMode("cloud")
                }
            }
        }
    }

    fun setChatMode(mode: String) {
        viewModelScope.launch {
            container.preferences.setChatMode(mode)
        }
    }

    fun testDesktopBridge(urlOverride: String? = null, tokenOverride: String? = null) {
        viewModelScope.launch {
            val url = DesktopBridgeClient.normalizeUrl(urlOverride ?: prefs.value.desktopBridgeUrl)
            val tok = (tokenOverride ?: getDesktopBridgeToken()).trim()
            val email = _currentUser.value?.email.orEmpty()
            val status = DesktopBridgeClient.checkStatus(url, tok, email)
            _desktopBridgeStatus.value = status
            if (status.ok) {
                syncAiModelsToDesktop(includeApiKey = false, urlOverride = url, tokenOverride = tok, silent = true)
            }
            _events.tryEmit(
                if (status.ok) {
                    val extText = if (status.extensionConnected) "Extension เชื่อมต่อแล้ว" else "ยังไม่ได้เชื่อม Extension"
                    "PC Companion v${status.version} พร้อมใช้งาน • $extText (ซิงก์โมเดล AI แล้ว)"
                } else {
                    "เชื่อมต่อ PC Companion ไม่ได้: ${status.error}"
                }
            )
        }
    }

    fun syncAiModelsToDesktop(
        includeApiKey: Boolean = false,
        urlOverride: String? = null,
        tokenOverride: String? = null,
        silent: Boolean = false
    ) {
        viewModelScope.launch {
            val url = DesktopBridgeClient.normalizeUrl(urlOverride ?: prefs.value.desktopBridgeUrl)
            val tok = (tokenOverride ?: getDesktopBridgeToken()).trim()
            if (url.isBlank() || tok.isBlank()) {
                if (!silent) _events.tryEmit("กรุณาเชื่อม PC Companion ก่อนซิงก์โมเดล")
                return@launch
            }
            val p = prefs.value
            val allProviders = container.database.providerDao().getAllOnce()
            val payloads = allProviders.map { cfg ->
                val key = if (includeApiKey && cfg.requiresApiKey) {
                    container.keyVault.getSecret(SecureKeyVault.providerSlot(cfg.id))
                } else null
                com.example.data.remote.SyncedProviderPayload(
                    id = cfg.id,
                    name = cfg.name,
                    providerType = cfg.providerType,
                    baseUrl = cfg.baseUrl,
                    defaultModel = cfg.defaultModel,
                    models = cfg.models,
                    apiKey = key
                )
            }
            val res = DesktopBridgeClient.pushAiSync(
                baseUrl = url,
                token = tok,
                accountEmail = _currentUser.value?.email.orEmpty(),
                activeProviderId = p.selectedProviderId,
                activeModelId = p.selectedModelId,
                providers = payloads
            )
            if (!silent) {
                res.fold(
                    onSuccess = { count -> _events.tryEmit("ซิงก์โมเดล AI ไปคอมแล้ว ($count โมเดล)") },
                    onFailure = { e -> _events.tryEmit("ซิงก์โมเดลไม่สำเร็จ: ${e.localizedMessage}") }
                )
            }
        }
    }

    fun refreshProviderBalance(provider: ProviderConfigEntity) {
        viewModelScope.launch {
            val key = container.keyVault.getSecret(SecureKeyVault.providerSlot(provider.id))
            ProviderQuotaTracker.refreshLiveBalance(provider, key)
        }
    }

    fun refreshAllProviderBalances() {
        viewModelScope.launch {
            providers.value
                .filter { it.providerType != "ollama" && ProviderQuotaTracker.supportsLiveBalance(it) && hasKeyForProvider(it) }
                .forEach { p ->
                    launch {
                        val key = container.keyVault.getSecret(SecureKeyVault.providerSlot(p.id))
                        ProviderQuotaTracker.refreshLiveBalance(p, key)
                    }
                }
        }
    }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(
        runCatching { Firebase.auth.currentUser }.getOrNull()
    )
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _prefsLoaded = MutableStateFlow(false)
    val prefsLoaded: StateFlow<Boolean> = _prefsLoaded.asStateFlow()

    @Volatile
    private var isAppInForeground: Boolean = true

    fun setAppInForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
    }

    fun completePermissionOnboarding() {
        viewModelScope.launch {
            runCatching { container.preferences.setPermissionOnboardingDone(true) }
        }
    }

    private val _pendingAttachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val pendingAttachments: StateFlow<List<ChatAttachment>> = _pendingAttachments.asStateFlow()

    private val _authorizedFolderFiles = MutableStateFlow<List<FolderFileEntry>>(emptyList())
    val authorizedFolderFiles: StateFlow<List<FolderFileEntry>> = _authorizedFolderFiles.asStateFlow()

    private val _isImportingSkill = MutableStateFlow(false)
    val isImportingSkill: StateFlow<Boolean> = _isImportingSkill.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _openUrlEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val openUrlEvents: SharedFlow<String> = _openUrlEvents.asSharedFlow()

    fun openExternalUrl(url: String) {
        val clean = url.trim()
        if (McpClient.isSafeWebUrl(clean)) {
            _openUrlEvents.tryEmit(clean)
        }
    }

    private var streamJob: Job? = null
    private var autoSyncJob: Job? = null

    private fun scheduleAutoSync() {
        if (_currentUser.value == null || !isOnline.value) return
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2_500L)
            if (_currentUser.value != null && isOnline.value && !_isSyncing.value) {
                runCatching {
                    val res = container.cloudSync.syncAll()
                    if (res.isSuccess) {
                        container.preferences.setLastSyncAt(System.currentTimeMillis())
                    }
                }
            }
        }
    }

    init {
        viewModelScope.launch {
            runCatching {
                container.database.ensureSeeded()
                val p = container.preferences.prefsFlow.first()
                _prefsLoaded.value = true
                val deprecatedGemini = setOf("gemini-2.0-flash", "gemini-1.5-pro", "gemini-1.5-flash")
                if (p.selectedProviderId == "gemini" && p.selectedModelId in deprecatedGemini) {
                    container.preferences.setSelectedModel("gemini", "gemini-flash-latest")
                }
                val allProviders = container.database.providerDao().getAllOnce()
                val current = allProviders.firstOrNull { it.id == p.selectedProviderId }
                if (current != null && !hasKeyForProvider(current)) {
                    val configured = allProviders.firstOrNull { it.requiresApiKey && hasKeyForProvider(it) }
                    if (configured != null) {
                        container.preferences.setSelectedModel(configured.id, configured.defaultModel)
                    }
                }
                if (p.authorizedFolderUri.isNotBlank()) {
                    _authorizedFolderFiles.value = container.attachmentManager
                        .listAuthorizedFolderFiles(p.authorizedFolderUri)
                }
                if (container.networkMonitor.isCurrentlyOnline()) {
                    checkForAppUpdates(manual = false)
                    if (_currentUser.value != null) {
                        refreshLinkedDesktops(silent = true)
                    }
                }
            }.onFailure {
                _prefsLoaded.value = true
            }
        }
    }

    fun refreshAuthUser() {
        val prevUid = _currentUser.value?.uid
        val nextUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        _currentUser.value = nextUser
        if (nextUser != null && nextUser.uid != prevUid) {
            scheduleAutoSync()
            refreshLinkedDesktops(silent = true)
        } else if (nextUser == null) {
            _linkedDesktops.value = emptyList()
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    // --- Conversations & Chat ---
    fun startNewChat() {
        streamJob?.cancel()
        _isStreaming.value = false
        _activeConversationId.value = null
    }

    fun selectConversation(id: String) {
        streamJob?.cancel()
        _isStreaming.value = false
        _activeConversationId.value = id
    }

    fun togglePinConversation(conv: ConversationEntity) {
        viewModelScope.launch {
            container.database.conversationDao().setPinned(conv.id, !conv.isPinned, System.currentTimeMillis())
        }
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == id) _activeConversationId.value = null
            container.database.conversationDao().deleteById(id)
            if (_currentUser.value != null && isOnline.value) {
                container.cloudSync.deleteConversationRemote(id)
            }
        }
    }

    fun stopStreaming() {
        streamJob?.cancel()
        _isStreaming.value = false
    }

    fun hasKeyForProvider(provider: ProviderConfigEntity?): Boolean {
        if (provider == null) return false
        if (!provider.requiresApiKey) return true
        return container.keyVault.hasSecret(SecureKeyVault.providerSlot(provider.id))
    }

    fun addAttachmentUri(
        uri: Uri,
        fromAuthorizedFolder: Boolean = false,
        addedPrefix: String = "Attached",
        failedPrefix: String = "Failed"
    ) {
        viewModelScope.launch {
            val res = container.attachmentManager.loadAttachment(uri, fromAuthorizedFolder)
            res.fold(
                onSuccess = { att ->
                    _pendingAttachments.value = (_pendingAttachments.value + att).takeLast(6)
                    _events.tryEmit("$addedPrefix: ${att.displayName}")
                },
                onFailure = { e ->
                    _events.tryEmit("$failedPrefix: ${e.localizedMessage ?: "error"}")
                }
            )
        }
    }

    fun removePendingAttachment(id: String) {
        _pendingAttachments.value = _pendingAttachments.value.filterNot { it.id == id }
    }

    fun clearPendingAttachments() {
        _pendingAttachments.value = emptyList()
    }

    fun setAuthorizedFolder(treeUri: Uri, grantedMsg: String) {
        viewModelScope.launch {
            container.attachmentManager.takePersistableTreePermission(treeUri)
            val uriStr = treeUri.toString()
            val name = container.attachmentManager.getFolderDisplayName(uriStr)
            container.preferences.setAuthorizedFolder(uriStr, name)
            _authorizedFolderFiles.value = container.attachmentManager.listAuthorizedFolderFiles(uriStr)
            _events.tryEmit("$grantedMsg: $name")
        }
    }

    fun revokeAuthorizedFolder(revokedMsg: String) {
        viewModelScope.launch {
            val currentUri = prefs.value.authorizedFolderUri
            container.attachmentManager.releaseTreePermission(currentUri)
            container.preferences.setAuthorizedFolder("", "")
            _authorizedFolderFiles.value = emptyList()
            _events.tryEmit(revokedMsg)
        }
    }

    // --- Multi-Model AI Groups ---
    fun saveModelGroup(
        id: String?,
        name: String,
        members: List<ModelGroupMember>,
        synthesizerIndex: Int
    ) {
        val cleanName = name.trim().ifBlank { "AI Group" }.take(60)
        if (members.isEmpty()) return
        val safeSynthIdx = synthesizerIndex.coerceIn(0, members.lastIndex)
        val groupId = id ?: "grp_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val updatedGroup = ModelGroup(
            id = groupId,
            name = cleanName,
            members = members.distinct(),
            synthesizerIndex = safeSynthIdx
        )
        viewModelScope.launch {
            val current = prefs.value.modelGroups
            val next = if (current.any { it.id == groupId }) {
                current.map { if (it.id == groupId) updatedGroup else it }
            } else {
                current + updatedGroup
            }
            container.preferences.setModelGroups(next)
            container.preferences.setSelectedModel(ModelGroup.GROUP_PROVIDER_ID, groupId)
            scheduleAutoSync()
        }
    }

    fun deleteModelGroup(groupId: String) {
        viewModelScope.launch {
            val next = prefs.value.modelGroups.filterNot { it.id == groupId }
            container.preferences.setModelGroups(next)
            if (prefs.value.selectedProviderId == ModelGroup.GROUP_PROVIDER_ID && prefs.value.selectedModelId == groupId) {
                val fallback = providers.value.firstOrNull { hasKeyForProvider(it) } ?: providers.value.firstOrNull()
                if (fallback != null) {
                    container.preferences.setSelectedModel(fallback.id, fallback.defaultModel)
                }
            }
            scheduleAutoSync()
        }
    }

    fun sendMessage(rawPrompt: String, missingKeyMsg: String): Boolean {
        val attachmentsSnapshot = _pendingAttachments.value
        val prompt = rawPrompt.trim().ifBlank {
            if (attachmentsSnapshot.isNotEmpty()) {
                attachmentsSnapshot.joinToString(", ") { it.displayName }.let { "Analyze: $it" }
            } else ""
        }
        if (prompt.isEmpty() || _isStreaming.value) return false

        val currentPrefs = prefs.value
        if (currentPrefs.selectedProviderId == ModelGroup.GROUP_PROVIDER_ID) {
            val group = currentPrefs.modelGroups.firstOrNull { it.id == currentPrefs.selectedModelId }
            if (group != null) {
                return sendGroupMessage(group, prompt, attachmentsSnapshot, missingKeyMsg)
            }
        }

        val provider = providers.value.firstOrNull { it.id == currentPrefs.selectedProviderId }
            ?: providers.value.firstOrNull()
        if (provider == null) return false

        val apiKey = container.keyVault.getSecret(SecureKeyVault.providerSlot(provider.id))
        if (provider.requiresApiKey && apiKey.isNullOrBlank()) {
            _events.tryEmit(missingKeyMsg)
            return false
        }

        // Clear draft & pending attachments only after validation passes and sending is committed
        currentDraft = ""
        _pendingAttachments.value = emptyList()

        val displayPrompt = if (attachmentsSnapshot.isEmpty()) {
            prompt
        } else {
            val summary = attachmentsSnapshot.joinToString("\n") { att ->
                val sz = AttachmentManager.formatSize(att.sizeBytes)
                val szPart = if (sz.isNotEmpty()) ", $sz" else ""
                "📎 ${att.displayName} (${att.mimeType}$szPart)"
            }
            "$prompt\n\n$summary"
        }

        val modelId = currentPrefs.selectedModelId.ifBlank { provider.defaultModel }
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val convId = _activeConversationId.value ?: "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val existingConv = container.database.conversationDao().getById(convId)
            val title = existingConv?.title ?: prompt.take(42).replace("\n", " ")

            val userMsg = MessageEntity(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                conversationId = convId,
                role = "user",
                content = displayPrompt,
                createdAt = now
            )

            val assistantMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val assistantMsg = MessageEntity(
                id = assistantMsgId,
                conversationId = convId,
                role = "assistant",
                content = "",
                createdAt = now + 1
            )

            container.database.conversationDao().upsert(
                ConversationEntity(
                    id = convId,
                    title = title,
                    providerId = provider.id,
                    modelId = modelId,
                    isPinned = existingConv?.isPinned ?: false,
                    lastPreview = prompt.take(120),
                    messageCount = (existingConv?.messageCount ?: 0) + 2,
                    syncPending = true,
                    createdAt = existingConv?.createdAt ?: now,
                    updatedAt = now
                )
            )
            container.database.messageDao().upsert(userMsg)
            container.database.messageDao().upsert(assistantMsg)
            val startedAtMs = System.currentTimeMillis()
            _activeWorkStartedAtMs.value = startedAtMs
            _activeWorkStatus.value = "กำลังคิด..."
            _activeConversationId.value = convId
            _isStreaming.value = true

            val writeMutex = Mutex()
            var lastWrittenLength = 0
            val toolSteps = mutableListOf<String>()

            try {
                val history = container.database.messageDao().getForConversationOnce(convId)
                    .filter { it.id != assistantMsgId }
                if (currentPrefs.authorizedFolderUri.isNotBlank()) {
                    _activeWorkStatus.value = "กำลังค้นหาไฟล์..."
                }
                val (folderEntries, matchedFolderAttachments) = if (currentPrefs.authorizedFolderUri.isNotBlank()) {
                    container.attachmentManager.findMatchingFolderContext(currentPrefs.authorizedFolderUri, prompt)
                } else {
                    emptyList<FolderFileEntry>() to emptyList()
                }
                if (folderEntries.isNotEmpty() || currentPrefs.authorizedFolderUri.isNotBlank()) {
                    _authorizedFolderFiles.value = folderEntries
                }
                val combinedAttachments = attachmentsSnapshot + matchedFolderAttachments
                val systemPrompt = buildSystemPrompt(
                    folderEntries = folderEntries,
                    folderName = currentPrefs.authorizedFolderName,
                    userPrompt = prompt
                )

                val latestPartialRef = java.util.concurrent.atomic.AtomicReference<String?>(null)
                val flusherJob = viewModelScope.launch {
                    var flushedLen = 0
                    while (true) {
                        kotlinx.coroutines.delay(90L)
                        val pending = latestPartialRef.getAndSet(null)
                        if (pending != null && pending.length > flushedLen) {
                            writeMutex.withLock {
                                if (pending.length >= lastWrittenLength) {
                                    lastWrittenLength = pending.length
                                    flushedLen = pending.length
                                    container.database.messageDao().updateContent(assistantMsgId, pending)
                                }
                            }
                        }
                    }
                }

                _activeWorkStatus.value = if (currentPrefs.chatMode == "pc") "กำลังส่งคำสั่งไปคอม..." else "กำลังคิด..."
                val result = try {
                    container.aiClient.streamChat(
                        provider = provider,
                        modelId = modelId,
                        apiKey = apiKey,
                        history = history,
                        systemPrompt = systemPrompt,
                        attachments = combinedAttachments,
                        onDelta = { partial ->
                            if (partial.isNotEmpty() && _activeWorkStatus.value != "กำลังเขียนคำตอบ...") {
                                _activeWorkStatus.value = "กำลังเขียนคำตอบ..."
                            }
                            latestPartialRef.set(partial)
                        }
                    )
                } finally {
                    flusherJob.cancel()
                }

                val effectiveModel = result.resolvedModelId ?: modelId
                if (result.resolvedModelId != null) {
                    container.preferences.setSelectedModel(provider.id, result.resolvedModelId)
                    _events.tryEmit("${provider.name}: ${result.resolvedModelId}")
                }
                val finalContent = when {
                    result.errorMessage != null && result.fullText.isBlank() -> {
                        val hint = if (result.errorMessage.contains("HTTP 402")) {
                            "\n\n(API Key ของผู้ให้บริการนี้เครดิต/โควต้าไม่พอ หรือต้องเปิด Billing — ลองเปลี่ยนไปใช้โมเดลฟรีหรือเติมเครดิตในเว็บผู้ให้บริการ)"
                        } else ""
                        "⚠️ ${result.errorMessage}$hint"
                    }
                    result.fullText.isBlank() ->
                        "⚠️ Empty response from ${provider.name}."
                    else -> result.fullText
                }

                // Execute real MCP / Desktop / ZIP tool calls if emitted (max 2 sequential calls)
                val contentAfterMcp = runMcpToolLoopIfRequested(
                    provider = provider,
                    modelId = effectiveModel,
                    apiKey = apiKey,
                    baseHistory = history,
                    systemPrompt = systemPrompt,
                    initialReply = finalContent,
                    toolStepsOut = toolSteps,
                    onProgress = { partial ->
                        viewModelScope.launch {
                            writeMutex.withLock {
                                lastWrittenLength = Int.MAX_VALUE
                                container.database.messageDao().updateContent(assistantMsgId, partial)
                            }
                        }
                    }
                )

                val workedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
                val statusSummary = toolSteps.takeIf { it.isNotEmpty() }?.joinToString(" • ")?.take(280)

                val savedWebFiles = maybeSaveGeneratedWebFiles(contentAfterMcp)
                val finalWithNote = if (savedWebFiles.isNotEmpty()) {
                    "$contentAfterMcp\n\n---\n💾 บันทึกไฟล์ลง Workspace อัตโนมัติแล้ว: ${savedWebFiles.joinToString(", ") { "`$it`" }}"
                } else {
                    contentAfterMcp
                }
                writeMutex.withLock {
                    lastWrittenLength = Int.MAX_VALUE
                    container.database.messageDao().updateContent(assistantMsgId, finalWithNote)
                    container.database.messageDao().updateWorkedMeta(assistantMsgId, workedSec, statusSummary)
                }
                container.database.conversationDao().upsert(
                    ConversationEntity(
                        id = convId,
                        title = title,
                        providerId = provider.id,
                        modelId = effectiveModel,
                        isPinned = existingConv?.isPinned ?: false,
                        lastPreview = contentAfterMcp.take(140).replace("\n", " "),
                        messageCount = history.size + 1,
                        syncPending = true,
                        createdAt = existingConv?.createdAt ?: now,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                if (!isAppInForeground) {
                    container.notificationHelper.notifyAiReplyFinished(
                        title = "${provider.name} • $effectiveModel",
                        preview = finalWithNote
                    )
                }
                scheduleAutoSync()
            } catch (e: CancellationException) {
                val workedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
                runCatching {
                    container.database.messageDao().updateWorkedMeta(assistantMsgId, workedSec, "หยุดโดยผู้ใช้")
                }
                throw e
            } catch (e: Exception) {
                val workedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt().coerceAtLeast(1)
                writeMutex.withLock {
                    lastWrittenLength = Int.MAX_VALUE
                    container.database.messageDao().updateContent(
                        assistantMsgId,
                        "⚠️ ${e.localizedMessage ?: "Request failed"}"
                    )
                    container.database.messageDao().updateWorkedMeta(assistantMsgId, workedSec, "เกิดข้อผิดพลาด")
                }
            } finally {
                _activeWorkStatus.value = ""
                _activeWorkStartedAtMs.value = 0L
                _isStreaming.value = false
            }
        }
        return true
    }

    private fun sendGroupMessage(
        group: ModelGroup,
        prompt: String,
        attachmentsSnapshot: List<ChatAttachment>,
        missingKeyMsg: String
    ): Boolean {
        val allProviders = providers.value
        val runnableMembers = group.members.mapNotNull { member ->
            val p = allProviders.firstOrNull { it.id == member.providerId } ?: return@mapNotNull null
            val key = container.keyVault.getSecret(SecureKeyVault.providerSlot(p.id))
            if (p.requiresApiKey && key.isNullOrBlank()) null
            else Triple(p, member.modelId, key)
        }
        if (runnableMembers.isEmpty()) {
            _events.tryEmit(missingKeyMsg)
            return false
        }

        currentDraft = ""
        _pendingAttachments.value = emptyList()

        val displayPrompt = if (attachmentsSnapshot.isEmpty()) {
            prompt
        } else {
            val summary = attachmentsSnapshot.joinToString("\n") { att ->
                val sz = AttachmentManager.formatSize(att.sizeBytes)
                val szPart = if (sz.isNotEmpty()) ", $sz" else ""
                "📎 ${att.displayName} (${att.mimeType}$szPart)"
            }
            "$prompt\n\n$summary"
        }

        val currentPrefs = prefs.value
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val convId = _activeConversationId.value ?: "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val existingConv = container.database.conversationDao().getById(convId)
            val title = existingConv?.title ?: "[${group.name}] ${prompt.take(32).replace("\n", " ")}"

            val userMsg = MessageEntity(
                id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                conversationId = convId,
                role = "user",
                content = displayPrompt,
                createdAt = now
            )
            val assistantMsgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val initialPlaceholder = "👥 **${group.name}** (${runnableMembers.size} models)\n\n" +
                runnableMembers.joinToString("\n") { (_, mId, _) -> "- ⏳ `${mId.substringAfterLast('/')}`..." }

            container.database.conversationDao().upsert(
                ConversationEntity(
                    id = convId,
                    title = title,
                    providerId = ModelGroup.GROUP_PROVIDER_ID,
                    modelId = group.id,
                    isPinned = existingConv?.isPinned ?: false,
                    lastPreview = prompt.take(120),
                    messageCount = (existingConv?.messageCount ?: 0) + 2,
                    syncPending = true,
                    createdAt = existingConv?.createdAt ?: now,
                    updatedAt = now
                )
            )
            container.database.messageDao().upsert(userMsg)
            container.database.messageDao().upsert(
                MessageEntity(
                    id = assistantMsgId,
                    conversationId = convId,
                    role = "assistant",
                    content = initialPlaceholder,
                    createdAt = now + 1
                )
            )
            val groupStartedAtMs = System.currentTimeMillis()
            _activeWorkStartedAtMs.value = groupStartedAtMs
            _activeWorkStatus.value = "กำลังปรึกษาทีม AI..."
            _activeConversationId.value = convId
            _isStreaming.value = true

            try {
                val history = container.database.messageDao().getForConversationOnce(convId)
                    .filter { it.id != assistantMsgId }
                val (folderEntries, matchedFolderAttachments) = if (currentPrefs.authorizedFolderUri.isNotBlank()) {
                    container.attachmentManager.findMatchingFolderContext(currentPrefs.authorizedFolderUri, prompt)
                } else {
                    emptyList<FolderFileEntry>() to emptyList()
                }
                if (folderEntries.isNotEmpty() || currentPrefs.authorizedFolderUri.isNotBlank()) {
                    _authorizedFolderFiles.value = folderEntries
                }
                val combinedAttachments = attachmentsSnapshot + matchedFolderAttachments
                val baseSystemPrompt = buildSystemPrompt(
                    folderEntries = folderEntries,
                    folderName = currentPrefs.authorizedFolderName,
                    userPrompt = prompt
                )

                val builder = StringBuilder()
                builder.appendLine("👥 **${group.name}** (${runnableMembers.size} models • โหมดปรึกษากันทีละรอบ)")

                data class GroupTurn(
                    val provider: ProviderConfigEntity,
                    val modelId: String,
                    val apiKey: String?,
                    val label: String,
                    val round1Text: String
                )

                val round1Turns = mutableListOf<GroupTurn>()
                val transcript = StringBuilder()

                // Round 1: Sequential discussion — every model reads previous models' opinions before answering
                builder.appendLine("\n## รอบที่ 1: เสนอความเห็นและต่อยอดกัน")
                for ((idx, triple) in runnableMembers.withIndex()) {
                    val (p, mId, key) = triple
                    val shortModel = mId.substringAfterLast('/')
                    val statusHint = builder.toString() +
                        "\n### ${idx + 1}. ${p.name} • $shortModel\n⏳ กำลังอ่านความเห็นก่อนหน้าและคิดคำตอบ..."
                    container.database.messageDao().updateContent(assistantMsgId, statusHint)

                    val round1System = buildString {
                        appendLine(baseSystemPrompt)
                        appendLine()
                        appendLine("You are participant #${idx + 1} of ${runnableMembers.size} (${p.name} / $mId) in a collaborative AI team discussion inside AetherDeckAi.")
                        if (idx == 0) {
                            appendLine("Provide a clear initial analysis and proposal in the user's language. Be concise and leave room for teammates to critique and refine.")
                        } else {
                            appendLine("Read your teammates' previous responses carefully. Explicitly reference points you agree with, point out any errors/risks/missing details, and build a stronger answer in the user's language.")
                        }
                    }.trim()

                    val turnMessages = if (round1Turns.isEmpty()) {
                        history
                    } else {
                        history + MessageEntity(
                            id = "grp_r1_$idx",
                            conversationId = convId,
                            role = "user",
                            content = buildString {
                                appendLine("Original user request: $prompt")
                                appendLine("\nWhat your teammates have said so far:")
                                append(transcript)
                                appendLine("\nNow respond as ${p.name} • $shortModel by reviewing, correcting, or building upon what they wrote.")
                            }
                        )
                    }

                    val res = container.aiClient.streamChat(
                        provider = p,
                        modelId = mId,
                        apiKey = key,
                        history = turnMessages,
                        systemPrompt = round1System,
                        attachments = combinedAttachments,
                        onDelta = {}
                    )
                    val resolved = res.resolvedModelId ?: mId
                    val label = "${p.name} • $resolved"
                    builder.appendLine("\n### ${idx + 1}. $label")
                    if (res.errorMessage != null && res.fullText.isBlank()) {
                        builder.appendLine("⚠️ ${res.errorMessage}")
                    } else {
                        val txt = res.fullText.ifBlank { "(empty)" }
                        builder.appendLine(txt)
                        if (res.fullText.isNotBlank()) {
                            round1Turns.add(GroupTurn(p, resolved, key, label, res.fullText))
                            transcript.appendLine("\n[$label - รอบที่ 1]:\n${res.fullText}")
                        }
                    }
                    container.database.messageDao().updateContent(assistantMsgId, builder.toString())
                }

                // Round 2: Peer review round when 2+ models participated
                val round2Transcript = StringBuilder()
                if (round1Turns.size >= 2) {
                    builder.appendLine("\n---\n## รอบที่ 2: ตรวจทานและถกเถียงเพื่อหาข้อสรุป")
                    for ((idx, turn) in round1Turns.withIndex()) {
                        val statusHint = builder.toString() +
                            "\n### ${turn.label} (รีวิว)\n⏳ กำลังตรวจความเห็นของเพื่อนในทีม..."
                        container.database.messageDao().updateContent(assistantMsgId, statusHint)

                        val reviewPrompt = buildString {
                            appendLine("User request: $prompt")
                            appendLine("\nFull Round 1 discussion among all team members:")
                            append(transcript)
                            if (round2Transcript.isNotEmpty()) {
                                appendLine("\nRound 2 peer reviews so far:")
                                append(round2Transcript)
                            }
                            appendLine("\nIn under 180 words (in the user's language), briefly review the other models' points, flag any remaining flaw or gap, and state which approach you recommend for the final conclusion.")
                        }
                        val reviewRes = container.aiClient.streamChat(
                            provider = turn.provider,
                            modelId = turn.modelId,
                            apiKey = turn.apiKey,
                            history = listOf(
                                MessageEntity(
                                    id = "grp_r2_$idx",
                                    conversationId = convId,
                                    role = "user",
                                    content = reviewPrompt
                                )
                            ),
                            systemPrompt = "$baseSystemPrompt\nYou are ${turn.label} doing a focused peer review after Round 1.",
                            onDelta = {}
                        )
                        if (reviewRes.fullText.isNotBlank()) {
                            builder.appendLine("\n### ${turn.label} (รีวิว)")
                            builder.appendLine(reviewRes.fullText)
                            round2Transcript.appendLine("\n[${turn.label} - รอบที่ 2]:\n${reviewRes.fullText}")
                            container.database.messageDao().updateContent(assistantMsgId, builder.toString())
                        }
                    }

                    // Final Round: Lead synthesizer reads full Round 1 + Round 2 transcript
                    val leadSpec = group.leadMember
                    val synthTurn = round1Turns.firstOrNull { t ->
                        t.provider.id == leadSpec?.providerId && t.modelId == leadSpec.modelId
                    } ?: round1Turns.first()

                    val synthStatus = builder.toString() +
                        "\n---\n### ✨ ข้อสรุปรวมของกลุ่ม (${synthTurn.label})\n⏳ กำลังสรุปคำตอบสุดท้าย..."
                    container.database.messageDao().updateContent(assistantMsgId, synthStatus)

                    val synthPrompt = buildString {
                        appendLine("The user asked: $prompt")
                        appendLine("\n### Round 1 Proposals")
                        append(transcript)
                        if (round2Transcript.isNotEmpty()) {
                            appendLine("\n### Round 2 Peer Reviews")
                            append(round2Transcript)
                        }
                        appendLine("\nAs the team lead, write the single best, accurate, actionable final answer in the user's language, synthesizing the team's consensus and resolving disagreements clearly.")
                    }
                    val synthRes = container.aiClient.streamChat(
                        provider = synthTurn.provider,
                        modelId = synthTurn.modelId,
                        apiKey = synthTurn.apiKey,
                        history = listOf(
                            MessageEntity(
                                id = "synth_req",
                                conversationId = convId,
                                role = "user",
                                content = synthPrompt
                            )
                        ),
                        systemPrompt = "$baseSystemPrompt\nYou are the lead synthesizer presenting the final agreed result of the AI group.",
                        onDelta = {}
                    )
                    if (synthRes.fullText.isNotBlank()) {
                        builder.appendLine("\n---\n### ✨ ข้อสรุปรวมของกลุ่ม (${synthRes.resolvedModelId ?: synthTurn.modelId})")
                        builder.appendLine(synthRes.fullText)
                    }
                }

                val savedWebFiles = maybeSaveGeneratedWebFiles(builder.toString())
                if (savedWebFiles.isNotEmpty()) {
                    builder.appendLine("\n---\n💾 บันทึกไฟล์ลง Workspace อัตโนมัติแล้ว: ${savedWebFiles.joinToString(", ") { "`$it`" }}")
                }

                val finalContent = builder.toString()
                val workedSec = ((System.currentTimeMillis() - groupStartedAtMs) / 1000L).toInt().coerceAtLeast(1)
                container.database.messageDao().updateContent(assistantMsgId, finalContent)
                container.database.messageDao().updateWorkedMeta(
                    assistantMsgId,
                    workedSec,
                    "Group: ${runnableMembers.size} models"
                )
                container.database.conversationDao().upsert(
                    ConversationEntity(
                        id = convId,
                        title = title,
                        providerId = ModelGroup.GROUP_PROVIDER_ID,
                        modelId = group.id,
                        isPinned = existingConv?.isPinned ?: false,
                        lastPreview = finalContent.take(140).replace("\n", " "),
                        messageCount = history.size + 1,
                        syncPending = true,
                        createdAt = existingConv?.createdAt ?: now,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                if (!isAppInForeground) {
                    container.notificationHelper.notifyAiReplyFinished(
                        title = group.name,
                        preview = finalContent
                    )
                }
                scheduleAutoSync()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val workedSec = ((System.currentTimeMillis() - groupStartedAtMs) / 1000L).toInt().coerceAtLeast(1)
                container.database.messageDao().updateContent(
                    assistantMsgId,
                    "⚠️ ${e.localizedMessage ?: "Group request failed"}"
                )
                container.database.messageDao().updateWorkedMeta(assistantMsgId, workedSec, "เกิดข้อผิดพลาด")
            } finally {
                _activeWorkStatus.value = ""
                _activeWorkStartedAtMs.value = 0L
                _isStreaming.value = false
            }
        }
        return true
    }

    private fun maybeSaveGeneratedWebFiles(reply: String): List<String> {
        val codeBlockRegex = Regex("```(html|htm|css|js|javascript|svg)\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val matches = codeBlockRegex.findAll(reply).toList()
        if (matches.isEmpty()) return emptyList()
        val saved = mutableListOf<String>()
        matches.forEachIndexed { idx, match ->
            val lang = match.groupValues[1].lowercase()
            val body = match.groupValues[2].trim()
            if (body.length < 25) return@forEachIndexed
            val firstLine = body.lines().firstOrNull().orEmpty()
            val hintMatch = Regex("(?:<!--|//|/\\*)\\s*([a-zA-Z0-9._-]+\\.(?:html|htm|css|js|svg))\\s*(?:-->|\\*/)?", RegexOption.IGNORE_CASE)
                .find(firstLine)
            val fallbackName = when {
                lang in setOf("html", "htm") && (body.contains("<!DOCTYPE", ignoreCase = true) || body.contains("<html", ignoreCase = true)) ->
                    if (idx == 0) "ai_preview.html" else "page_${idx + 1}.html"
                lang == "css" -> "style.css"
                lang in setOf("js", "javascript") -> "script.js"
                lang == "svg" -> "graphic_${idx + 1}.svg"
                else -> null
            }
            val filename = hintMatch?.groupValues?.get(1) ?: fallbackName ?: return@forEachIndexed
            val workspacePath = "/workspace/$filename"
            if (lang in setOf("html", "htm", "svg") && filename.endsWith(".html", ignoreCase = true)) {
                container.linuxEngine.setPreviewHtml(body, workspacePath)
            } else {
                container.linuxEngine.upsertFile(workspacePath, body)
            }
            if (workspacePath !in saved) saved.add(workspacePath)
        }
        return saved
    }

    private suspend fun runMcpToolLoopIfRequested(
        provider: ProviderConfigEntity,
        modelId: String,
        apiKey: String?,
        baseHistory: List<MessageEntity>,
        systemPrompt: String,
        initialReply: String,
        toolStepsOut: MutableList<String>,
        onProgress: (String) -> Unit
    ): String {
        val callBlockRegex = Regex("```(?:(mcp_call|desktop_call|zip_call)\\s*\\n?([\\s\\S]*?)```)", RegexOption.IGNORE_CASE)
        var currentReply = initialReply
        val logBuilder = StringBuilder()
        var workingHistory = baseHistory

        repeat(2) { step ->
            val match = callBlockRegex.find(currentReply) ?: return@runMcpToolLoopIfRequested if (logBuilder.isEmpty()) currentReply else "$logBuilder\n\n$currentReply"
            val blockType = match.groupValues[1].lowercase()
            val jsonRaw = match.groupValues[2].trim()
            val parsed = runCatching { org.json.JSONObject(jsonRaw) }.getOrNull()
                ?: return@runMcpToolLoopIfRequested if (logBuilder.isEmpty()) currentReply else "$logBuilder\n\n$currentReply"

            if (blockType == "zip_call") {
                val action = parsed.optString("action").trim().lowercase()
                val statusText = when (action) {
                    "unzip", "extract" -> "กำลังแตกไฟล์ ZIP..."
                    "zip", "compress" -> "กำลังบีบอัดไฟล์..."
                    else -> "กำลังตรวจสอบไฟล์ใน Workspace..."
                }
                _activeWorkStatus.value = statusText
                onProgress("$logBuilder\n> 📦 $statusText")
                val zipRes = runCatching {
                    when (action) {
                        "zip", "compress" -> {
                            val arr = parsed.optJSONArray("sources")
                            val sources = buildList {
                                if (arr != null) {
                                    for (i in 0 until arr.length()) {
                                        arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                                    }
                                }
                                val single = parsed.optString("source").ifBlank { parsed.optString("path") }
                                if (isEmpty() && single.isNotBlank()) add(single)
                            }
                            val output = parsed.optString("output").ifBlank { parsed.optString("zipPath") }
                                .ifBlank { "archive_${System.currentTimeMillis()}.zip" }
                            val res = container.zipFileTool.compress(sources, output)
                            "Compressed ${res.entryCount} files (${res.totalBytes} bytes) -> ${res.archivePath}\nEntries: ${res.entries.take(20).joinToString(", ")}"
                        }
                        "unzip", "extract" -> {
                            val zipPath = parsed.optString("zipPath").ifBlank { parsed.optString("path") }
                            val destDir = parsed.optString("destDir").ifBlank { parsed.optString("output") }
                                .ifBlank { "extracted_${System.currentTimeMillis()}" }
                            val res = container.zipFileTool.extract(zipPath, destDir)
                            "Extracted ${res.entryCount} files (${res.totalBytes} bytes) -> $destDir\nFiles: ${res.entries.take(20).joinToString(", ")}"
                        }
                        else -> {
                            val sub = parsed.optString("path")
                            val list = container.zipFileTool.listWorkspaceFiles(sub)
                            if (list.isEmpty()) "(workspace empty)" else list.joinToString("\n")
                        }
                    }
                }
                val outText = zipRes.fold(onSuccess = { it.take(6000) }, onFailure = { "Error: ${it.localizedMessage}" })
                val icon = if (zipRes.isSuccess) "✅" else "⚠️"
                logBuilder.appendLine("> $icon **ZIP `$action`** executed")
                toolStepsOut.add("ZIP: $action")
                _activeWorkStatus.value = "กำลังเขียนคำตอบ..."
                onProgress("$logBuilder\n\n⏳ กำลังสรุปผลลัพธ์...")
                workingHistory = workingHistory + listOf(
                    MessageEntity(id = "zip_ai_$step", conversationId = baseHistory.firstOrNull()?.conversationId.orEmpty(), role = "assistant", content = currentReply),
                    MessageEntity(id = "zip_res_$step", conversationId = baseHistory.firstOrNull()?.conversationId.orEmpty(), role = "user", content = "Local ZIP tool result for $action:\n```\n$outText\n```\nNow answer the user clearly in their language.")
                )
                val followUp = container.aiClient.streamChat(provider = provider, modelId = modelId, apiKey = apiKey, history = workingHistory, systemPrompt = systemPrompt, onDelta = {})
                if (followUp.fullText.isBlank()) return "$logBuilder\n\n```\n${outText.take(2000)}\n```"
                currentReply = followUp.fullText
                return@repeat
            }

            if (blockType == "desktop_call") {
                val action = parsed.optString("action").ifBlank { parsed.optString("tool") }.trim()
                val args = parsed.optJSONObject("arguments") ?: parsed.optJSONObject("args") ?: parsed
                val bridgeUrl = prefs.value.desktopBridgeUrl
                val bridgeToken = getDesktopBridgeToken()
                if (action.isBlank() || bridgeUrl.isBlank() || bridgeToken.isBlank()) {
                    logBuilder.appendLine("> ⚠️ PC Companion ยังไม่ได้เชื่อมต่อ")
                    return "$logBuilder\n\n$currentReply"
                }
                _activeWorkStatus.value = when (action.lowercase()) {
                    "zip_files", "zip" -> "กำลังบีบอัดไฟล์บนคอม..."
                    "unzip_file", "unzip", "extract_zip" -> "กำลังแตกไฟล์ ZIP บนคอม..."
                    "search_files" -> "กำลังค้นหาไฟล์บนคอม..."
                    else -> "กำลังส่งคำสั่งไปคอม..."
                }
                onProgress("$logBuilder\n> 💻 กำลังสั่งงานคอม: **`$action`**...")
                val desktopRes = DesktopBridgeClient.executeCommand(
                    baseUrl = bridgeUrl,
                    token = bridgeToken,
                    accountEmail = _currentUser.value?.email.orEmpty(),
                    action = action,
                    args = args
                )
                val outText = desktopRes.fold(
                    onSuccess = { it.take(6000) },
                    onFailure = { "Error: ${it.localizedMessage ?: "desktop command failed"}" }
                )
                val icon = if (desktopRes.isSuccess) "✅" else "⚠️"
                logBuilder.appendLine("> $icon **PC Companion → `$action`** executed")
                toolStepsOut.add("PC: $action")
                _activeWorkStatus.value = "กำลังเขียนคำตอบ..."
                onProgress("$logBuilder\n\n⏳ กำลังวิเคราะห์ผลลัพธ์จากคอมพิวเตอร์...")
                workingHistory = workingHistory + listOf(
                    MessageEntity(
                        id = "desk_ai_$step",
                        conversationId = baseHistory.firstOrNull()?.conversationId.orEmpty(),
                        role = "assistant",
                        content = currentReply
                    ),
                    MessageEntity(
                        id = "desk_res_$step",
                        conversationId = baseHistory.firstOrNull()?.conversationId.orEmpty(),
                        role = "user",
                        content = "PC Companion result for $action:\n```\n$outText\n```\nNow answer the user's request clearly in their language using this real result."
                    )
                )
                val followUp = container.aiClient.streamChat(
                    provider = provider,
                    modelId = modelId,
                    apiKey = apiKey,
                    history = workingHistory,
                    systemPrompt = systemPrompt,
                    onDelta = {}
                )
                if (followUp.fullText.isBlank()) return "$logBuilder\n\n```\n${outText.take(2000)}\n```"
                currentReply = followUp.fullText
                return@repeat
            }

            val requestedServer = parsed.optString("server").trim().lowercase()
            val toolName = parsed.optString("tool").trim()
            val argsJson = parsed.optJSONObject("arguments")?.toString() ?: "{}"
            if (toolName.isBlank()) {
                return@runMcpToolLoopIfRequested if (logBuilder.isEmpty()) currentReply else "$logBuilder\n\n$currentReply"
            }

            val server = mcpServers.value.firstOrNull { s ->
                s.status == "connected" && (
                    McpClient.commandSlug(s.name, s.presetType) == requestedServer ||
                        s.name.equals(requestedServer, ignoreCase = true) ||
                        s.presetType.equals(requestedServer, ignoreCase = true) ||
                        s.id.equals(requestedServer, ignoreCase = true)
                    )
            } ?: mcpServers.value.firstOrNull { s ->
                s.status == "connected" && McpClient.decodeToolsJson(s.discoveredToolsJson).any { it.name == toolName }
            }

            if (server == null) {
                logBuilder.appendLine("> ⚠️ MCP tool `$toolName` ($requestedServer) is not connected.")
                return "$logBuilder\n\n$currentReply"
            }

            val runningNote = buildString {
                if (logBuilder.isNotEmpty()) appendLine(logBuilder)
                appendLine("> 🔌 Running MCP tool **${server.name} → `$toolName`**...")
            }
            _activeWorkStatus.value = "กำลังเรียกเครื่องมือ MCP..."
            onProgress(runningNote)

            val toolRes = callMcpTool(server, toolName, argsJson)
            val toolText = toolRes.fold(
                onSuccess = { it.take(6000) },
                onFailure = { "Error: ${it.localizedMessage ?: "tool call failed"}" }
            )
            val statusIcon = if (toolRes.isSuccess) "✅" else "⚠️"
            logBuilder.appendLine("> $statusIcon **${server.name} → `$toolName`** executed")
            toolStepsOut.add("MCP: $toolName")
            _activeWorkStatus.value = "กำลังเขียนคำตอบ..."
            onProgress("$logBuilder\n\n⏳ กำลังวิเคราะห์ผลลัพธ์จาก MCP...")

            workingHistory = workingHistory + listOf(
                MessageEntity(
                    id = "mcp_ai_$step",
                    conversationId = baseHistory.firstOrNull()?.conversationId.orEmpty(),
                    role = "assistant",
                    content = currentReply
                ),
                MessageEntity(
                    id = "mcp_res_$step",
                    conversationId = baseHistory.firstOrNull()?.conversationId.orEmpty(),
                    role = "user",
                    content = "MCP tool result from ${server.name} / $toolName:\n```\n$toolText\n```\nNow answer the user's original question directly using this real data. Do not emit another mcp_call block unless strictly necessary."
                )
            )

            val followUp = container.aiClient.streamChat(
                provider = provider,
                modelId = modelId,
                apiKey = apiKey,
                history = workingHistory,
                systemPrompt = systemPrompt,
                onDelta = {}
            )
            if (followUp.fullText.isBlank()) {
                return "$logBuilder\n\n```\n${toolText.take(2000)}\n```"
            }
            currentReply = followUp.fullText
        }

        val cleaned = currentReply.replace(callBlockRegex, "").trim()
        return if (logBuilder.isEmpty()) cleaned else "$logBuilder\n\n$cleaned"
    }

    private fun buildSystemPrompt(
        folderEntries: List<FolderFileEntry> = emptyList(),
        folderName: String = "",
        userPrompt: String = ""
    ): String {
        val slashTokens = Regex("(?:^|\\s)/([a-zA-Z0-9ก-๙_-]+)")
            .findAll(userPrompt)
            .map { it.groupValues[1].lowercase() }
            .toSet()

        val activeSkills = skills.value.filter { s ->
            val slug = McpClient.skillCommandSlug(s.name).lowercase()
            (s.isInstalled && s.isEnabled) || (s.isInstalled && slug in slashTokens)
        }
        val mentionedSkills = skills.value.filter { s ->
            val slug = McpClient.skillCommandSlug(s.name).lowercase()
            s.isInstalled && slug in slashTokens
        }
        val activeMcps = mcpServers.value.filter { m ->
            val slug = McpClient.commandSlug(m.name, m.presetType).lowercase()
            m.isEnabled || slug in slashTokens
        }
        val workspaceContext = container.linuxEngine.buildWorkspaceContextPrompt(userPrompt)
        return buildString {
            appendLine("You are AetherDeckAi, a multi-provider AI assistant created by NonKungCh.")
            if (activeSkills.isNotEmpty()) {
                appendLine("\n### Active Skills")
                activeSkills.forEach { s ->
                    val tag = if (s in mentionedSkills) " (invoked via /${McpClient.skillCommandSlug(s.name)})" else ""
                    appendLine("- **${s.name}**$tag: ${s.systemInstructions}")
                }
            }
            if (activeMcps.isNotEmpty()) {
                appendLine("\n### Connected MCP Servers & Tools")
                val callableServers = mutableListOf<Pair<McpServerEntity, List<com.example.data.remote.McpTool>>>()
                activeMcps.forEach { m ->
                    val slug = McpClient.commandSlug(m.name, m.presetType)
                    val tools = McpClient.decodeToolsJson(m.discoveredToolsJson)
                    val toolList = if (tools.isNotEmpty()) {
                        tools.take(16).joinToString(", ") { it.name }
                    } else {
                        "endpoint configured (${m.status})"
                    }
                    appendLine("- ${m.name} (`/$slug`, status=${m.status}): $toolList")
                    if (m.status == "connected" && tools.isNotEmpty()) {
                        callableServers.add(m to tools)
                    }
                }
                if (callableServers.isNotEmpty()) {
                    appendLine()
                    appendLine("To ACTUALLY call a connected MCP tool and receive live data, respond with a single fenced block in this exact format:")
                    appendLine("```mcp_call")
                    appendLine("{\"server\":\"<slug>\",\"tool\":\"<tool_name>\",\"arguments\":{}}")
                    appendLine("```")
                    appendLine("Wait for the tool result before giving your final answer.")
                }
            }
            if (folderEntries.isNotEmpty()) {
                val label = folderName.ifBlank { "Authorized Folder" }
                appendLine("\n### Authorized Device Folder: $label")
                appendLine("You have permission to inspect files inside this approved folder (listed below). File contents matching the user's request are attached directly. If the user asks about files outside this folder, politely tell them you need their explicit permission first.")
                folderEntries.take(60).forEach { f ->
                    appendLine("- ${f.displayName} (${f.mimeType}, ${AttachmentManager.formatSize(f.sizeBytes)})")
                }
            }
            if (prefs.value.desktopBridgeUrl.isNotBlank() && getDesktopBridgeToken().isNotBlank()) {
                val extReady = _desktopBridgeStatus.value?.extensionConnected == true
                val pcVer = _desktopBridgeStatus.value?.version?.takeIf { it.isNotBlank() } ?: "Desktop"
                val pcModeActive = prefs.value.chatMode == "pc"
                appendLine("\n### Connected PC Companion (AetherDeckAi $pcVer)")
                if (pcModeActive) {
                    appendLine("IMPORTANT: The user explicitly selected **PC Mode**. Treat their request as a command for their paired computer whenever relevant (files, apps, terminal/URL, browser) and emit ```desktop_call``` immediately to perform the action.")
                }
                appendLine("You can control the user's paired computer (cross-version compatible, LAN or remote HTTPS tunnel). Browser Extension connected: $extReady.")
                appendLine("To execute an action on the user's PC, emit ONE fenced block:")
                appendLine("```desktop_call")
                appendLine("{\"action\":\"search_files|read_file|write_file|zip_files|unzip_file|open_url|open_app|browser\",\"arguments\":{}}")
                appendLine("```")
                appendLine("Actions: search_files({query}), read_file({path}), write_file({path,content}), zip_files({sources:[...],output}), unzip_file({zipPath,destDir}), open_url({url}), open_app({app:vscode|chrome|edge|notepad|explorer|terminal|calculator}), browser({action:read_page|list_tabs|open_tab|switch_tab|click|type|scroll|back|forward|reload, url?, selector?, text?, direction?, tabId?}).")
                appendLine("Wait for the real result before replying.")
            }
            appendLine("\n### On-Device ZIP Archive Tool")
            appendLine("You can also compress, extract, or list `.zip` files in the app workspace using ONE fenced block:")
            appendLine("```zip_call")
            appendLine("{\"action\":\"zip|unzip|list\",\"sources\":[\"file.txt\"],\"output\":\"out.zip\",\"zipPath\":\"archive.zip\",\"destDir\":\"out_folder\"}")
            appendLine("```")
            if (workspaceContext.isNotBlank()) {
                appendLine("\n$workspaceContext")
            }
        }.trim()
    }

    // --- Providers & Keys ---
    fun selectModel(providerId: String, modelId: String) {
        viewModelScope.launch {
            container.preferences.setSelectedModel(providerId, modelId)
            scheduleAutoSync()
        }
    }

    fun saveProviderConfig(
        id: String?,
        name: String,
        providerType: String,
        baseUrl: String,
        defaultModel: String,
        modelsCsv: String,
        requiresApiKey: Boolean,
        apiKeyInput: String?
    ) {
        val cleanId = id ?: "custom_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        viewModelScope.launch {
            val safeModels = modelsCsv.ifBlank { defaultModel }
            val cleanBaseUrl = if (providerType == "gemini") {
                container.aiClient.normalizeGeminiBaseUrl(baseUrl)
            } else {
                baseUrl.trim()
            }
            val updatedProvider = ProviderConfigEntity(
                id = cleanId,
                name = name.trim().ifBlank { "Custom Provider" },
                providerType = providerType,
                baseUrl = cleanBaseUrl,
                defaultModel = defaultModel.trim(),
                availableModelsCsv = safeModels.trim(),
                isEnabled = true,
                requiresApiKey = requiresApiKey
            )
            container.database.providerDao().upsert(updatedProvider)
            if (apiKeyInput != null) {
                container.keyVault.setSecret(SecureKeyVault.providerSlot(cleanId), apiKeyInput)
            }
            val p = prefs.value
            val currentProvider = providers.value.firstOrNull { it.id == p.selectedProviderId }
            val hasNewKey = !requiresApiKey || container.keyVault.hasSecret(SecureKeyVault.providerSlot(cleanId))
            if (hasNewKey && (p.selectedProviderId == cleanId || !hasKeyForProvider(currentProvider))) {
                container.preferences.setSelectedModel(cleanId, defaultModel.trim())
            }
            _events.tryEmit("Saved ${name.trim()}")
            scheduleAutoSync()
            if (hasNewKey) {
                testProvider(updatedProvider)
            }
        }
    }

    suspend fun fetchModelsForDialog(
        providerType: String,
        baseUrl: String,
        apiKey: String
    ): Result<List<String>> {
        return container.aiClient.fetchModelsForProvider(providerType, baseUrl, apiKey)
    }

    fun getProviderApiKeyMasked(providerId: String): String {
        val key = container.keyVault.getSecret(SecureKeyVault.providerSlot(providerId)) ?: return ""
        return key
    }

    fun deleteCustomProvider(providerId: String) {
        viewModelScope.launch {
            container.database.providerDao().deleteById(providerId)
            container.keyVault.removeSecret(SecureKeyVault.providerSlot(providerId))
        }
    }

    fun testProvider(provider: ProviderConfigEntity) {
        viewModelScope.launch {
            _providerTestStatus.value = _providerTestStatus.value + (provider.id to TestStatus.Testing)
            val key = container.keyVault.getSecret(SecureKeyVault.providerSlot(provider.id))
            val modelsRes = container.aiClient.fetchModelsForProvider(
                providerType = provider.providerType,
                baseUrl = provider.baseUrl,
                apiKey = key.orEmpty()
            )
            val status = modelsRes.fold(
                onSuccess = { liveModels ->
                    if (liveModels.isNotEmpty()) {
                        val mergedModels = (liveModels + com.example.data.local.ModelCatalog.catalogForProvider(provider.id))
                            .distinct()
                            .take(com.example.data.remote.AiClient.MAX_FETCHED_MODELS)
                        val currentDefault = provider.defaultModel
                        val bestDefault = if (currentDefault in mergedModels) currentDefault else mergedModels.first()
                        val cleanBase = if (provider.providerType == "gemini") {
                            container.aiClient.normalizeGeminiBaseUrl(provider.baseUrl)
                        } else {
                            provider.baseUrl.trim().trimEnd('/')
                        }
                        container.database.providerDao().upsert(
                            provider.copy(
                                baseUrl = cleanBase,
                                defaultModel = bestDefault,
                                availableModelsCsv = mergedModels.joinToString(",")
                            )
                        )
                        val p = prefs.value
                        if (p.selectedProviderId == provider.id && p.selectedModelId !in mergedModels) {
                            container.preferences.setSelectedModel(provider.id, bestDefault)
                        }
                        if (_desktopBridgeStatus.value?.ok == true) {
                            syncAiModelsToDesktop(includeApiKey = false, silent = true)
                        }
                        TestStatus.Success("OK • ${mergedModels.size} models")
                    } else {
                        TestStatus.Success("OK")
                    }
                },
                onFailure = {
                    val fallback = container.aiClient.testConnection(provider, key)
                    fallback.fold(
                        onSuccess = { TestStatus.Success(it) },
                        onFailure = { e -> TestStatus.Error(e.localizedMessage ?: "Failed") }
                    )
                }
            )
            _providerTestStatus.value = _providerTestStatus.value + (provider.id to status)
        }
    }

    fun fetchOllamaModels(provider: ProviderConfigEntity) {
        viewModelScope.launch {
            _providerTestStatus.value = _providerTestStatus.value + (provider.id to TestStatus.Testing)
            val res = container.aiClient.fetchOllamaModels(provider.baseUrl)
            res.fold(
                onSuccess = { models ->
                    if (models.isNotEmpty()) {
                        container.database.providerDao().upsert(
                            provider.copy(
                                defaultModel = models.first(),
                                availableModelsCsv = models.joinToString(",")
                            )
                        )
                        _providerTestStatus.value = _providerTestStatus.value +
                            (provider.id to TestStatus.Success("${models.size} models"))
                    } else {
                        _providerTestStatus.value = _providerTestStatus.value +
                            (provider.id to TestStatus.Error("No models found on server"))
                    }
                },
                onFailure = { e ->
                    _providerTestStatus.value = _providerTestStatus.value +
                        (provider.id to TestStatus.Error(e.localizedMessage ?: "Unreachable"))
                }
            )
        }
    }

    // --- MCP ---
    fun saveMcpServer(
        id: String?,
        name: String,
        presetType: String,
        endpointUrl: String,
        description: String,
        authToken: String?
    ) {
        val cleanId = id ?: "mcp_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val existing = container.database.mcpDao().getAllOnce().firstOrNull { it.id == cleanId }
            container.database.mcpDao().upsert(
                McpServerEntity(
                    id = cleanId,
                    name = name.trim().ifBlank { "MCP Server" },
                    presetType = presetType,
                    endpointUrl = endpointUrl.trim(),
                    description = description.trim(),
                    isEnabled = existing?.isEnabled ?: true,
                    status = existing?.status ?: "disconnected",
                    discoveredToolsJson = existing?.discoveredToolsJson ?: "[]",
                    lastTestedAt = existing?.lastTestedAt ?: 0L,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            if (authToken != null) {
                val slot = SecureKeyVault.mcpSlot(cleanId)
                if (authToken.isBlank()) {
                    container.keyVault.removeSecret(slot)
                } else {
                    container.keyVault.setSecret(slot, authToken)
                }
            }
            scheduleAutoSync()
        }
    }

    fun createMcpFromSmartRequest(
        name: String,
        presetType: String,
        endpointUrl: String,
        description: String,
        authToken: String?,
        onCreated: (String) -> Unit
    ) {
        val cleanId = "mcp_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val now = System.currentTimeMillis()
        val server = McpServerEntity(
            id = cleanId,
            name = name.trim().ifBlank { "Custom MCP" },
            presetType = presetType.ifBlank { "custom" },
            endpointUrl = endpointUrl.trim(),
            description = description.trim(),
            isEnabled = true,
            status = "disconnected",
            discoveredToolsJson = "[]",
            lastTestedAt = 0L,
            createdAt = now,
            updatedAt = now
        )
        viewModelScope.launch {
            container.database.mcpDao().upsert(server)
            val cleanToken = authToken?.trim().orEmpty()
            if (cleanToken.isNotEmpty()) {
                container.keyVault.setSecret(SecureKeyVault.mcpSlot(cleanId), cleanToken)
                discoverMcpTools(server)
            }
            scheduleAutoSync()
            onCreated(cleanId)
        }
    }

    fun getMcpToken(serverId: String): String =
        container.keyVault.getSecret(SecureKeyVault.mcpSlot(serverId)).orEmpty()

    fun hasMcpToken(serverId: String): Boolean =
        container.keyVault.hasSecret(SecureKeyVault.mcpSlot(serverId))

    fun saveMcpTokenAndConnect(server: McpServerEntity, token: String) {
        viewModelScope.launch {
            val slot = SecureKeyVault.mcpSlot(server.id)
            val clean = token.trim()
            if (clean.isEmpty()) {
                container.keyVault.removeSecret(slot)
            } else {
                container.keyVault.setSecret(slot, clean)
            }
            discoverMcpTools(server)
        }
    }

    suspend fun callMcpTool(
        server: McpServerEntity,
        toolName: String,
        argumentsJson: String
    ): Result<String> {
        val token = container.keyVault.getSecret(SecureKeyVault.mcpSlot(server.id))
        return container.mcpClient.callTool(
            endpointUrl = server.endpointUrl,
            authToken = token,
            toolName = toolName,
            argumentsJson = argumentsJson
        )
    }

    fun toggleMcpEnabled(server: McpServerEntity) {
        viewModelScope.launch {
            container.database.mcpDao().upsert(
                server.copy(isEnabled = !server.isEnabled, updatedAt = System.currentTimeMillis())
            )
            scheduleAutoSync()
        }
    }

    fun deleteMcpServer(id: String) {
        viewModelScope.launch {
            container.database.mcpDao().deleteById(id)
            container.keyVault.removeSecret(SecureKeyVault.mcpSlot(id))
        }
    }

    fun discoverMcpTools(server: McpServerEntity) {
        viewModelScope.launch {
            _mcpTestStatus.value = _mcpTestStatus.value + (server.id to TestStatus.Testing)
            val token = container.keyVault.getSecret(SecureKeyVault.mcpSlot(server.id))
            when (val res = container.mcpClient.discoverTools(server.endpointUrl, token, server.presetType)) {
                is McpDiscoverResult.Success -> {
                    container.database.mcpDao().upsert(
                        server.copy(
                            status = "connected",
                            isEnabled = true,
                            discoveredToolsJson = McpClient.encodeToolsJson(res.tools),
                            lastTestedAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _mcpTestStatus.value = _mcpTestStatus.value +
                        (server.id to TestStatus.Success("${res.tools.size} tools"))
                    if (server.status != "connected") {
                        container.notificationHelper.notifyMcpStatusChanged(
                            serverName = server.name,
                            statusText = "Connected (${res.tools.size} tools)"
                        )
                    }
                }
                is McpDiscoverResult.AuthRequired -> {
                    container.database.mcpDao().upsert(
                        server.copy(
                            status = "auth_required",
                            lastTestedAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _mcpTestStatus.value = _mcpTestStatus.value +
                        (server.id to TestStatus.AuthRequired(res.authUrl, res.message))
                    if (server.status != "auth_required") {
                        container.notificationHelper.notifyMcpStatusChanged(
                            serverName = server.name,
                            statusText = "Token or authorization required"
                        )
                    }
                }
                is McpDiscoverResult.Error -> {
                    container.database.mcpDao().upsert(
                        server.copy(
                            status = "error",
                            lastTestedAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _mcpTestStatus.value = _mcpTestStatus.value +
                        (server.id to TestStatus.Error(res.message))
                    if (server.status != "error") {
                        container.notificationHelper.notifyMcpStatusChanged(
                            serverName = server.name,
                            statusText = res.message.take(120)
                        )
                    }
                }
            }
        }
    }

    // --- Skills ---
    fun saveSkill(
        id: String?,
        name: String,
        description: String,
        category: String,
        instructions: String,
        tagsCsv: String
    ) {
        val cleanId = id ?: "skill_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            val existing = container.database.skillDao().getAllOnce().firstOrNull { it.id == cleanId }
            container.database.skillDao().upsert(
                SkillEntity(
                    id = cleanId,
                    name = name.trim().ifBlank { "Custom Skill" }.take(100),
                    description = description.trim().take(500),
                    category = category.trim().ifBlank { "Custom" }.take(50),
                    systemInstructions = instructions.trim().take(8000),
                    tagsCsv = tagsCsv.trim(),
                    isInstalled = existing?.isInstalled ?: true,
                    isEnabled = existing?.isEnabled ?: true,
                    isBuiltIn = existing?.isBuiltIn ?: false,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            scheduleAutoSync()
        }
    }

    fun importSkillMarkdown(markdown: String) {
        val trimmed = markdown.trim()
        if (trimmed.isEmpty()) return
        val lines = trimmed.lines()
        val firstHeading = lines.firstOrNull { it.trim().startsWith("#") }
            ?.trimStart('#', ' ')?.trim().orEmpty()
        val name = firstHeading.ifBlank { lines.first().take(48) }
        val desc = lines.firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }
            ?.take(140).orEmpty()
        saveSkill(
            id = null,
            name = name,
            description = desc,
            category = "Imported",
            instructions = trimmed,
            tagsCsv = "markdown,imported"
        )
    }

    private suspend fun persistImportedDrafts(drafts: List<ImportedSkillDraft>) {
        val now = System.currentTimeMillis()
        drafts.forEach { d ->
            val cleanId = "skill_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            container.database.skillDao().upsert(
                SkillEntity(
                    id = cleanId,
                    name = d.name.trim().ifBlank { "Imported Skill" }.take(100),
                    description = d.description.trim().take(500),
                    category = d.category.trim().ifBlank { "Imported" }.take(50),
                    systemInstructions = d.instructions.trim().take(8000),
                    tagsCsv = d.tagsCsv.trim(),
                    isInstalled = true,
                    isEnabled = true,
                    isBuiltIn = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    fun importSkillFromUri(
        uri: Uri,
        successPrefix: String,
        failedPrefix: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isImportingSkill.value = true
            try {
                val res = container.skillImporter.importFromUri(uri)
                res.fold(
                    onSuccess = { drafts ->
                        persistImportedDrafts(drafts)
                        val msg = "$successPrefix: ${drafts.size}"
                        _events.tryEmit(msg)
                        container.notificationHelper.notifySkillImport(
                            title = "AetherDeckAi",
                            body = msg
                        )
                        onComplete(true)
                    },
                    onFailure = { e ->
                        val msg = "$failedPrefix: ${e.localizedMessage ?: "error"}"
                        _events.tryEmit(msg)
                        container.notificationHelper.notifySkillImport(
                            title = "AetherDeckAi",
                            body = msg
                        )
                        onComplete(false)
                    }
                )
            } finally {
                _isImportingSkill.value = false
            }
        }
    }

    fun importSkillFromGithubUrl(
        url: String,
        successPrefix: String,
        failedPrefix: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isImportingSkill.value = true
            try {
                val res = container.skillImporter.importFromGithubUrl(url)
                res.fold(
                    onSuccess = { drafts ->
                        persistImportedDrafts(drafts)
                        val msg = "$successPrefix: ${drafts.size}"
                        _events.tryEmit(msg)
                        container.notificationHelper.notifySkillImport(
                            title = "AetherDeckAi",
                            body = msg
                        )
                        onComplete(true)
                    },
                    onFailure = { e ->
                        val msg = "$failedPrefix: ${e.localizedMessage ?: "error"}"
                        _events.tryEmit(msg)
                        container.notificationHelper.notifySkillImport(
                            title = "AetherDeckAi",
                            body = msg
                        )
                        onComplete(false)
                    }
                )
            } finally {
                _isImportingSkill.value = false
            }
        }
    }

    fun toggleSkillEnabled(skill: SkillEntity) {
        viewModelScope.launch {
            container.database.skillDao().upsert(
                skill.copy(
                    isInstalled = true,
                    isEnabled = !skill.isEnabled,
                    updatedAt = System.currentTimeMillis()
                )
            )
            scheduleAutoSync()
        }
    }

    fun toggleSkillInstalled(skill: SkillEntity) {
        viewModelScope.launch {
            val install = !skill.isInstalled
            container.database.skillDao().upsert(
                skill.copy(
                    isInstalled = install,
                    isEnabled = if (install) skill.isEnabled else false,
                    updatedAt = System.currentTimeMillis()
                )
            )
            scheduleAutoSync()
        }
    }

    fun deleteSkill(id: String) {
        viewModelScope.launch {
            container.database.skillDao().deleteById(id)
        }
    }

    // --- Linux Workspace ---
    fun setLinuxMode(mode: String) {
        viewModelScope.launch {
            container.preferences.setLinuxMode(mode)
            scheduleAutoSync()
        }
    }

    fun saveRemoteLinuxConfig(url: String, token: String?) {
        viewModelScope.launch {
            container.preferences.setRemoteLinuxUrl(url)
            if (token != null) {
                container.keyVault.setSecret(SecureKeyVault.REMOTE_LINUX_TOKEN, token)
            }
            scheduleAutoSync()
        }
    }

    fun getRemoteLinuxToken(): String =
        container.keyVault.getSecret(SecureKeyVault.REMOTE_LINUX_TOKEN).orEmpty()

    fun runLinuxCommand(rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return
        if (cmd == "clear") {
            clearLinuxLogs()
            return
        }
        viewModelScope.launch {
            _isRunningLinux.value = true
            try {
                val p = prefs.value
                val token = container.keyVault.getSecret(SecureKeyVault.REMOTE_LINUX_TOKEN)
                val res = container.linuxEngine.execute(cmd, p.linuxMode, p.remoteLinuxUrl, token)
                container.database.linuxLogDao().insert(
                    LinuxLogEntity(
                        id = "log_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        sessionId = "default",
                        command = cmd,
                        output = res.output,
                        isError = res.isError,
                        mode = p.linuxMode,
                        timestamp = System.currentTimeMillis()
                    )
                )
            } finally {
                _isRunningLinux.value = false
            }
        }
    }

    fun clearLinuxLogs() {
        viewModelScope.launch {
            container.database.linuxLogDao().clearSession("default")
        }
    }

    fun sendCodeToLinuxPreview(html: String) {
        container.linuxEngine.setPreviewHtml(html)
    }

    fun saveCodeToLinuxFile(filename: String, content: String) {
        container.linuxEngine.upsertFile(filename, content)
    }

    fun deleteLinuxFile(path: String) {
        container.linuxEngine.deleteFile(path)
    }

    fun consumeBrowserUrl() {
        container.linuxEngine.consumeBrowserUrl()
    }

    // --- Preferences & Cloud Sync ---
    fun setDesktopInstalled(installed: Boolean) {
        viewModelScope.launch { container.preferences.setDesktopInstalled(installed) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferences.setLanguage(language)
            scheduleAutoSync()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            container.preferences.setThemeMode(mode)
            scheduleAutoSync()
        }
    }

    fun syncNow(successMsg: String, failedPrefix: String) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val res = container.cloudSync.syncAll()
                res.fold(
                    onSuccess = {
                        container.preferences.setLastSyncAt(System.currentTimeMillis())
                        _events.tryEmit(successMsg)
                    },
                    onFailure = { e ->
                        _events.tryEmit("$failedPrefix: ${e.localizedMessage ?: "error"}")
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    // --- App Updates & APK Installation ---
    fun setUpdateRepoUrl(rawInput: String, savedMsg: String, invalidMsg: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            viewModelScope.launch {
                container.preferences.setUpdateRepoUrl("")
                _updateState.value = UpdateUiState.Idle
                _events.tryEmit(savedMsg)
            }
            return
        }
        val normalized = AppUpdateManager.normalizeUpdateSource(trimmed)
        if (normalized == null) {
            _events.tryEmit(invalidMsg)
            return
        }
        viewModelScope.launch {
            container.preferences.setUpdateRepoUrl(normalized)
            _events.tryEmit(savedMsg)
            checkForAppUpdates(manual = true)
        }
    }

    fun checkForAppUpdates(manual: Boolean = true) {
        val currentState = _updateState.value
        if (currentState is UpdateUiState.Checking || currentState is UpdateUiState.Downloading) return
        viewModelScope.launch {
            val repo = container.preferences.prefsFlow.first().updateRepoUrl.trim()
            _updateState.value = UpdateUiState.Checking
            val result = container.appUpdateManager.checkForUpdates(repo, BuildConfig.VERSION_NAME)
            val now = System.currentTimeMillis()
            when (result) {
                is UpdateCheckResult.UpToDate -> {
                    container.preferences.setUpdateCheckMetadata(
                        checkedAt = now,
                        latestVersion = BuildConfig.VERSION_NAME
                    )
                    _updateState.value = UpdateUiState.UpToDate
                }
                is UpdateCheckResult.UpdateAvailable -> {
                    val release = result.release
                    val prevNotified = container.preferences.prefsFlow.first().lastNotifiedVersion
                    val shouldNotify = prevNotified != release.versionName
                    container.preferences.setUpdateCheckMetadata(
                        checkedAt = now,
                        latestVersion = release.versionName,
                        notifiedVersion = if (shouldNotify) release.versionName else null
                    )
                    _updateState.value = UpdateUiState.Available(release)
                    if (shouldNotify || !manual) {
                        container.notificationHelper.notifyUpdateAvailable(
                            versionName = release.versionName,
                            notes = release.notes
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    container.preferences.setUpdateCheckMetadata(checkedAt = now)
                    _updateState.value = if (manual) UpdateUiState.Error(result.message) else UpdateUiState.Idle
                }
            }
        }
    }

    fun downloadAndInstallUpdate(
        release: AppReleaseInfo,
        onNeedInstallPermission: () -> Unit
    ) {
        val url = release.apkDownloadUrl
        if (url.isNullOrBlank()) {
            if (release.htmlUrl.isNotBlank()) openExternalUrl(release.htmlUrl)
            return
        }
        if (_updateState.value is UpdateUiState.Downloading) return
        viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading(release, 0f)
            val res = container.appUpdateManager.downloadApk(url) { progress ->
                _updateState.value = UpdateUiState.Downloading(release, progress)
            }
            res.fold(
                onSuccess = { apkFile ->
                    _updateState.value = UpdateUiState.ReadyToInstall(release, apkFile)
                    if (container.appUpdateManager.canInstallUnknownApps()) {
                        val installRes = container.appUpdateManager.installApk(apkFile)
                        installRes.onFailure { e ->
                            _events.tryEmit(e.localizedMessage ?: "Failed to open installer")
                        }
                    } else {
                        onNeedInstallPermission()
                    }
                },
                onFailure = { e ->
                    _updateState.value = UpdateUiState.Error(e.localizedMessage ?: "APK download failed")
                }
            )
        }
    }

    fun installDownloadedApk(apkFile: File, onNeedInstallPermission: () -> Unit) {
        if (!container.appUpdateManager.canInstallUnknownApps()) {
            onNeedInstallPermission()
            return
        }
        val res = container.appUpdateManager.installApk(apkFile)
        res.onFailure { e ->
            _events.tryEmit(e.localizedMessage ?: "Failed to open installer")
        }
    }
}
