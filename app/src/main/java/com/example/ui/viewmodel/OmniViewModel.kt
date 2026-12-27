package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ConversationEntity
import com.example.data.local.LinuxLogEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MessageEntity
import com.example.data.local.OmniPrefs
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.SecureKeyVault
import com.example.data.local.SkillEntity
import com.example.data.remote.McpClient
import com.example.data.remote.VirtualFile
import com.example.di.AppContainer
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
    data class Error(val message: String) : TestStatus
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

    private val _currentUser = MutableStateFlow<FirebaseUser?>(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            container.database.ensureSeeded()
            val p = container.preferences.prefsFlow.first()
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
        }
    }

    fun refreshAuthUser() {
        _currentUser.value = Firebase.auth.currentUser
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

    fun sendMessage(rawPrompt: String, missingKeyMsg: String): Boolean {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isStreaming.value) return false

        val currentPrefs = prefs.value
        val provider = providers.value.firstOrNull { it.id == currentPrefs.selectedProviderId }
            ?: providers.value.firstOrNull()
        if (provider == null) return false

        val apiKey = container.keyVault.getSecret(SecureKeyVault.providerSlot(provider.id))
        if (provider.requiresApiKey && apiKey.isNullOrBlank()) {
            _events.tryEmit(missingKeyMsg)
            return false
        }

        // Clear draft only after validation passes and sending is committed
        currentDraft = ""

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
                content = prompt,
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
            _activeConversationId.value = convId
            _isStreaming.value = true

            val writeMutex = Mutex()
            var lastWrittenLength = 0

            try {
                val history = container.database.messageDao().getForConversationOnce(convId)
                    .filter { it.id != assistantMsgId }
                val systemPrompt = buildSystemPrompt()

                val result = container.aiClient.streamChat(
                    provider = provider,
                    modelId = modelId,
                    apiKey = apiKey,
                    history = history,
                    systemPrompt = systemPrompt,
                    onDelta = { partial ->
                        viewModelScope.launch {
                            writeMutex.withLock {
                                if (partial.length >= lastWrittenLength) {
                                    lastWrittenLength = partial.length
                                    container.database.messageDao().updateContent(assistantMsgId, partial)
                                }
                            }
                        }
                    }
                )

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
                writeMutex.withLock {
                    lastWrittenLength = Int.MAX_VALUE
                    container.database.messageDao().updateContent(assistantMsgId, finalContent)
                }
                container.database.conversationDao().upsert(
                    ConversationEntity(
                        id = convId,
                        title = title,
                        providerId = provider.id,
                        modelId = effectiveModel,
                        isPinned = existingConv?.isPinned ?: false,
                        lastPreview = finalContent.take(140).replace("\n", " "),
                        messageCount = history.size + 1,
                        syncPending = true,
                        createdAt = existingConv?.createdAt ?: now,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                writeMutex.withLock {
                    lastWrittenLength = Int.MAX_VALUE
                    container.database.messageDao().updateContent(
                        assistantMsgId,
                        "⚠️ ${e.localizedMessage ?: "Request failed"}"
                    )
                }
            } finally {
                _isStreaming.value = false
            }
        }
        return true
    }

    private fun buildSystemPrompt(): String {
        val activeSkills = skills.value.filter { it.isInstalled && it.isEnabled }
        val activeMcps = mcpServers.value.filter { it.isEnabled }
        return buildString {
            appendLine("You are AetherDeckAi, a multi-provider AI assistant created by NonKungCh.")
            if (activeSkills.isNotEmpty()) {
                appendLine("\n### Active Skills")
                activeSkills.forEach { s ->
                    appendLine("- **${s.name}**: ${s.systemInstructions}")
                }
            }
            if (activeMcps.isNotEmpty()) {
                appendLine("\n### Connected MCP Context")
                activeMcps.forEach { m ->
                    val tools = McpClient.decodeToolsJson(m.discoveredToolsJson)
                    val toolList = if (tools.isNotEmpty()) tools.take(8).joinToString { it.name } else "endpoint ready"
                    appendLine("- ${m.name} (${m.presetType}): $toolList")
                }
            }
        }.trim()
    }

    // --- Providers & Keys ---
    fun selectModel(providerId: String, modelId: String) {
        viewModelScope.launch {
            container.preferences.setSelectedModel(providerId, modelId)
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
                        val currentDefault = provider.defaultModel
                        val bestDefault = if (currentDefault in liveModels) currentDefault else liveModels.first()
                        val cleanBase = if (provider.providerType == "gemini") {
                            container.aiClient.normalizeGeminiBaseUrl(provider.baseUrl)
                        } else {
                            provider.baseUrl.trim().trimEnd('/')
                        }
                        container.database.providerDao().upsert(
                            provider.copy(
                                baseUrl = cleanBase,
                                defaultModel = bestDefault,
                                availableModelsCsv = liveModels.take(30).joinToString(",")
                            )
                        )
                        val p = prefs.value
                        if (p.selectedProviderId == provider.id && p.selectedModelId !in liveModels) {
                            container.preferences.setSelectedModel(provider.id, bestDefault)
                        }
                        TestStatus.Success("OK • ${liveModels.size} models")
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
                container.keyVault.setSecret(SecureKeyVault.mcpSlot(cleanId), authToken)
            }
        }
    }

    fun getMcpToken(serverId: String): String =
        container.keyVault.getSecret(SecureKeyVault.mcpSlot(serverId)).orEmpty()

    fun hasMcpToken(serverId: String): Boolean =
        container.keyVault.hasSecret(SecureKeyVault.mcpSlot(serverId))

    fun toggleMcpEnabled(server: McpServerEntity) {
        viewModelScope.launch {
            container.database.mcpDao().upsert(
                server.copy(isEnabled = !server.isEnabled, updatedAt = System.currentTimeMillis())
            )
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
            val res = container.mcpClient.discoverTools(server.endpointUrl, token)
            res.fold(
                onSuccess = { tools ->
                    container.database.mcpDao().upsert(
                        server.copy(
                            status = "connected",
                            isEnabled = true,
                            discoveredToolsJson = McpClient.encodeToolsJson(tools),
                            lastTestedAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _mcpTestStatus.value = _mcpTestStatus.value +
                        (server.id to TestStatus.Success("${tools.size} tools"))
                },
                onFailure = { e ->
                    container.database.mcpDao().upsert(
                        server.copy(
                            status = "error",
                            lastTestedAt = System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _mcpTestStatus.value = _mcpTestStatus.value +
                        (server.id to TestStatus.Error(e.localizedMessage ?: "Failed"))
                }
            )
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

    fun toggleSkillEnabled(skill: SkillEntity) {
        viewModelScope.launch {
            container.database.skillDao().upsert(
                skill.copy(
                    isInstalled = true,
                    isEnabled = !skill.isEnabled,
                    updatedAt = System.currentTimeMillis()
                )
            )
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
        }
    }

    fun deleteSkill(id: String) {
        viewModelScope.launch {
            container.database.skillDao().deleteById(id)
        }
    }

    // --- Linux Workspace ---
    fun setLinuxMode(mode: String) {
        viewModelScope.launch { container.preferences.setLinuxMode(mode) }
    }

    fun saveRemoteLinuxConfig(url: String, token: String?) {
        viewModelScope.launch {
            container.preferences.setRemoteLinuxUrl(url)
            if (token != null) {
                container.keyVault.setSecret(SecureKeyVault.REMOTE_LINUX_TOKEN, token)
            }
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

    // --- Preferences & Cloud Sync ---
    fun setDesktopInstalled(installed: Boolean) {
        viewModelScope.launch { container.preferences.setDesktopInstalled(installed) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { container.preferences.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { container.preferences.setThemeMode(mode) }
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
}
