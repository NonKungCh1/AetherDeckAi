package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.data.local.ModelGroup
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.ui.components.OfflineBanner
import com.example.ui.components.OmniLogoAvatar
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ExtensionsScreen
import com.example.ui.screens.LinuxWorkspaceScreen
import com.example.ui.screens.PermissionOnboardingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.viewmodel.OmniViewModel
import com.example.ui.viewmodel.UpdateUiState
import kotlinx.coroutines.launch

enum class OmniDestination(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT("chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    TOOLS("tools", Icons.Filled.Extension, Icons.Outlined.Extension),
    LINUX("linux", Icons.Filled.Terminal, Icons.Outlined.Terminal),
    SETTINGS("settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OmniAIApp(viewModel: OmniViewModel) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val configuredKeys by viewModel.configuredKeys.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val providers by viewModel.providers.collectAsStateWithLifecycle()
    val mcpServers by viewModel.mcpServers.collectAsStateWithLifecycle()
    val skills by viewModel.skills.collectAsStateWithLifecycle()
    val linuxLogs by viewModel.linuxLogs.collectAsStateWithLifecycle()
    val linuxFiles by viewModel.linuxFiles.collectAsStateWithLifecycle()
    val previewHtml by viewModel.previewHtml.collectAsStateWithLifecycle()
    val requestedBrowserUrl by viewModel.requestedBrowserUrl.collectAsStateWithLifecycle()
    val isStreaming by viewModel.isStreaming.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isRunningLinux by viewModel.isRunningLinux.collectAsStateWithLifecycle()
    val providerTestStatus by viewModel.providerTestStatus.collectAsStateWithLifecycle()
    val providerQuotas by viewModel.providerQuotas.collectAsStateWithLifecycle()
    val desktopBridgeStatus by viewModel.desktopBridgeStatus.collectAsStateWithLifecycle()
    val linkedDesktops by viewModel.linkedDesktops.collectAsStateWithLifecycle()
    val isDiscoveringDesktops by viewModel.isDiscoveringDesktops.collectAsStateWithLifecycle()
    val activeWorkStatus by viewModel.activeWorkStatus.collectAsStateWithLifecycle()
    val activeWorkStartedAtMs by viewModel.activeWorkStartedAtMs.collectAsStateWithLifecycle()
    val mcpTestStatus by viewModel.mcpTestStatus.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val authorizedFolderFiles by viewModel.authorizedFolderFiles.collectAsStateWithLifecycle()
    val isImportingSkill by viewModel.isImportingSkill.collectAsStateWithLifecycle()
    val prefsLoaded by viewModel.prefsLoaded.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val hasAppUpdate = updateState is UpdateUiState.Available ||
        updateState is UpdateUiState.Downloading ||
        updateState is UpdateUiState.ReadyToInstall

    val strings = remember(prefs.language) { stringsFor(prefs.language) }
    var currentTabRoute by rememberSaveable { mutableStateOf(OmniDestination.CHAT.route) }
    val currentTab = OmniDestination.entries.firstOrNull { it.route == currentTabRoute } ?: OmniDestination.CHAT
    fun setTab(dest: OmniDestination) { currentTabRoute = dest.route }
    var toolsInitialSection by rememberSaveable { mutableIntStateOf(1) }
    var linuxInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var drawerSearch by rememberSaveable { mutableStateOf("") }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(strings) {
        viewModel.events.collect { msg ->
            if (msg == strings.missingKeyTitle) {
                val res = snackbarHostState.showSnackbar(
                    message = strings.missingKeyHint,
                    actionLabel = strings.openSettings
                )
                if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    setTab(OmniDestination.SETTINGS)
                }
            } else {
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    LaunchedEffect(strings, context) {
        viewModel.openUrlEvents.collect { url ->
            val parsed = runCatching { Uri.parse(url) }.getOrNull()
            val scheme = parsed?.scheme?.lowercase()
            if (parsed != null && (scheme == "https" || scheme == "http") && !parsed.host.isNullOrBlank()) {
                val launched = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.isSuccess
                if (!launched) {
                    snackbarHostState.showSnackbar(strings.mcpNoBrowserError)
                }
            }
        }
    }

    if (drawerState.isOpen) {
        BackHandler { scope.launch { drawerState.close() } }
    } else if (currentTab != OmniDestination.CHAT) {
        BackHandler { setTab(OmniDestination.CHAT) }
    }

    val navItems = listOf(
        OmniDestination.CHAT to strings.navChat,
        OmniDestination.TOOLS to strings.navTools,
        OmniDestination.LINUX to strings.navLinux
    )

    val filteredChats = remember(conversations, drawerSearch) {
        if (drawerSearch.isBlank()) conversations
        else conversations.filter {
            it.title.contains(drawerSearch, true) || it.lastPreview.contains(drawerSearch, true)
        }
    }
    val pinnedChats = remember(filteredChats) { filteredChats.filter { it.isPinned } }
    val recentChats = remember(filteredChats) { filteredChats.filter { !it.isPinned } }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalAppLanguage provides prefs.language
    ) {
        if (prefsLoaded && !prefs.permissionOnboardingDone) {
            PermissionOnboardingScreen(
                authorizedFolderName = prefs.authorizedFolderName,
                onGrantFolderAccess = { uri ->
                    viewModel.setAuthorizedFolder(uri, strings.folderGrantedMsg)
                },
                onImageTested = { uri ->
                    viewModel.addAttachmentUri(
                        uri = uri,
                        fromAuthorizedFolder = false,
                        addedPrefix = strings.attachmentAdded,
                        failedPrefix = strings.attachmentFailed
                    )
                },
                onComplete = { viewModel.completePermissionOnboarding() }
            )
            return@CompositionLocalProvider
        }
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(304.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Drawer Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 32)
                                Column {
                                    Text(strings.appName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${strings.creatorLabel} ${strings.creatorName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    viewModel.startNewChat()
                                    setTab(OmniDestination.CHAT)
                                    scope.launch { drawerState.close() }
                                },
                                modifier = Modifier.testTag("drawer_new_chat_icon")
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = strings.newChat)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.startNewChat()
                                setTab(OmniDestination.CHAT)
                                scope.launch { drawerState.close() }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_new_chat_button")
                        ) {
                            Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.newChat)
                        }

                        OutlinedTextField(
                            value = drawerSearch,
                            onValueChange = { drawerSearch = it },
                            placeholder = { Text(strings.searchChats, style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Saved Chats List
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (filteredChats.isEmpty()) {
                                item {
                                    Text(
                                        text = strings.noChatsYet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 18.dp)
                                    )
                                }
                            }
                            if (pinnedChats.isNotEmpty()) {
                                item {
                                    Text(
                                        text = strings.pinnedChats,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SkyCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                items(pinnedChats, key = { "p_${it.id}" }) { conv ->
                                    DrawerChatRow(
                                        conv = conv,
                                        isActive = conv.id == activeConvId && currentTab == OmniDestination.CHAT,
                                        onSelect = {
                                            viewModel.selectConversation(conv.id)
                                            setTab(OmniDestination.CHAT)
                                            scope.launch { drawerState.close() }
                                        },
                                        onTogglePin = { viewModel.togglePinConversation(conv) },
                                        onDelete = { viewModel.deleteConversation(conv.id) }
                                    )
                                }
                            }
                            if (recentChats.isNotEmpty()) {
                                item {
                                    Text(
                                        text = strings.recentChats,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                items(recentChats, key = { it.id }) { conv ->
                                    DrawerChatRow(
                                        conv = conv,
                                        isActive = conv.id == activeConvId && currentTab == OmniDestination.CHAT,
                                        onSelect = {
                                            viewModel.selectConversation(conv.id)
                                            setTab(OmniDestination.CHAT)
                                            scope.launch { drawerState.close() }
                                        },
                                        onTogglePin = { viewModel.togglePinConversation(conv) },
                                        onDelete = { viewModel.deleteConversation(conv.id) }
                                    )
                                }
                            }
                        }

                        HorizontalDivider()

                        // Workspace Navigation Shortcuts in Drawer (Chat, Tools, Linux, Settings)
                        navItems.forEach { (dest, label) ->
                            val selected = currentTab == dest
                            DrawerShortcutRow(
                                icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                label = label,
                                selected = selected,
                                onClick = {
                                    if (dest == OmniDestination.TOOLS) toolsInitialSection = 1
                                    setTab(dest)
                                    scope.launch { drawerState.close() }
                                },
                                testTag = "drawer_nav_${dest.route}"
                            )
                        }
                        DrawerShortcutRow(
                            icon = if (currentTab == OmniDestination.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                            label = strings.navSettings,
                            selected = currentTab == OmniDestination.SETTINGS,
                            badgeText = if (hasAppUpdate) strings.updateDrawerBadge else null,
                            onClick = {
                                setTab(OmniDestination.SETTINGS)
                                scope.launch { drawerState.close() }
                            },
                            testTag = "drawer_nav_settings"
                        )

                        // Signed-in User Status Strip
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    setTab(OmniDestination.SETTINGS)
                                    scope.launch { drawerState.close() }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.AccountCircle,
                                    contentDescription = null,
                                    tint = if (currentUser != null) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = currentUser?.displayName ?: currentUser?.email ?: strings.offline,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    // Hide bulky TopAppBar on CHAT and LINUX so both fill the screen cleanly
                    if (currentTab != OmniDestination.CHAT && currentTab != OmniDestination.LINUX) {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("top_menu_drawer_button")
                                ) {
                                    Icon(Icons.Outlined.Menu, contentDescription = strings.openMenu)
                                }
                            },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 26)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = when (currentTab) {
                                            OmniDestination.TOOLS -> strings.toolsTitle
                                            OmniDestination.LINUX -> strings.navLinux
                                            OmniDestination.SETTINGS -> strings.navSettings
                                            OmniDestination.CHAT -> strings.appName
                                        },
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                            },
                            actions = {
                                if (currentTab != OmniDestination.SETTINGS && currentTab != OmniDestination.TOOLS) {
                                    IconButton(
                                        onClick = { setTab(OmniDestination.SETTINGS) },
                                        modifier = Modifier.testTag("top_settings_button")
                                    ) {
                                        Icon(Icons.Outlined.Settings, contentDescription = strings.navSettings)
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    OfflineBanner(isOnline = isOnline)
                    Box(modifier = Modifier.weight(1f)) {
                                val isGroupSelected = prefs.selectedProviderId == ModelGroup.GROUP_PROVIDER_ID
                                val selectedGroup = remember(prefs.modelGroups, prefs.selectedProviderId, prefs.selectedModelId) {
                                    if (isGroupSelected) prefs.modelGroups.firstOrNull { it.id == prefs.selectedModelId } else null
                                }
                                val selectedProvider = remember(providers, prefs.selectedProviderId) {
                                    providers.firstOrNull { it.id == prefs.selectedProviderId } ?: providers.firstOrNull()
                                }
                                val hasActiveKey = remember(selectedProvider, selectedGroup, providers, configuredKeys) {
                                    if (selectedGroup != null) {
                                        selectedGroup.members.any { m ->
                                            val p = providers.firstOrNull { it.id == m.providerId }
                                            viewModel.hasKeyForProvider(p)
                                        }
                                    } else {
                                        viewModel.hasKeyForProvider(selectedProvider)
                                    }
                                }

                                when (currentTab) {
                                    OmniDestination.CHAT -> ChatScreen(
                                        prefs = prefs,
                                        isOnline = isOnline,
                                        messages = messages,
                                        providers = providers,
                                        mcpServers = mcpServers,
                                        skills = skills,
                                        currentUser = currentUser,
                                        isStreaming = isStreaming,
                                        hasActiveKey = hasActiveKey,
                                        configuredKeys = configuredKeys,
                                        hasKeyForProvider = viewModel::hasKeyForProvider,
                                        providerTestStatuses = providerTestStatus,
                                        onRefreshProviderModels = viewModel::testProvider,
                                        initialDraft = viewModel.currentDraft,
                                        onDraftChanged = { viewModel.currentDraft = it },
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onSendMessage = { prompt ->
                                            viewModel.sendMessage(prompt, strings.missingKeyTitle)
                                        },
                                        onStopStreaming = viewModel::stopStreaming,
                                        onSelectModel = viewModel::selectModel,
                                        onNewChat = viewModel::startNewChat,
                                        onOpenSettings = { setTab(OmniDestination.SETTINGS) },
                                        onOpenSkills = {
                                            toolsInitialSection = 2
                                            setTab(OmniDestination.TOOLS)
                                        },
                                        onOpenMcp = {
                                            toolsInitialSection = 1
                                            setTab(OmniDestination.TOOLS)
                                        },
                                        onOpenLinux = {
                                            linuxInitialTab = 0
                                            setTab(OmniDestination.LINUX)
                                        },
                                        onRunCodeInLinux = { code, lang ->
                                            if (lang in listOf("bash", "sh", "shell", "zsh")) {
                                                viewModel.runLinuxCommand(code.lines().firstOrNull().orEmpty())
                                                linuxInitialTab = 0
                                            } else {
                                                viewModel.saveCodeToLinuxFile("snippet.$lang", code)
                                                linuxInitialTab = 1
                                            }
                                            setTab(OmniDestination.LINUX)
                                        },
                                        onPreviewHtml = { html ->
                                            viewModel.sendCodeToLinuxPreview(html)
                                            linuxInitialTab = 2
                                            setTab(OmniDestination.LINUX)
                                        },
                                        onShowMessage = viewModel::emitMessage,
                                        pendingAttachments = pendingAttachments,
                                        authorizedFolderFileCount = authorizedFolderFiles.size,
                                        onAttachUri = { uri ->
                                            viewModel.addAttachmentUri(
                                                uri = uri,
                                                fromAuthorizedFolder = false,
                                                addedPrefix = strings.attachmentAdded,
                                                failedPrefix = strings.attachmentFailed
                                            )
                                        },
                                        onRemoveAttachment = viewModel::removePendingAttachment,
                                        onGrantFolderAccess = { uri ->
                                            viewModel.setAuthorizedFolder(uri, strings.folderGrantedMsg)
                                        },
                                        onSaveModelGroup = viewModel::saveModelGroup,
                                        onDeleteModelGroup = viewModel::deleteModelGroup,
                                        providerQuotas = providerQuotas,
                                        onRefreshProviderBalance = viewModel::refreshProviderBalance,
                                        onRefreshAllBalances = viewModel::refreshAllProviderBalances,
                                        onOpenBillingUrl = viewModel::openExternalUrl,
                                        desktopBridgeStatus = desktopBridgeStatus,
                                        hasDesktopBridgeConfig = prefs.desktopBridgeUrl.isNotBlank() && viewModel.getDesktopBridgeToken().isNotBlank(),
                                        onSetChatMode = viewModel::setChatMode,
                                        onTestDesktopBridge = { viewModel.testDesktopBridge() },
                                        activeWorkStatus = activeWorkStatus,
                                        activeWorkStartedAtMs = activeWorkStartedAtMs
                                    )

                                    OmniDestination.TOOLS -> ExtensionsScreen(
                                        servers = mcpServers,
                                        mcpTestStatuses = mcpTestStatus,
                                        hasMcpToken = { id -> viewModel.hasMcpToken(id) },
                                        getMcpToken = { id -> viewModel.getMcpToken(id) },
                                        onToggleMcpEnabled = viewModel::toggleMcpEnabled,
                                        onDiscoverMcpTools = viewModel::discoverMcpTools,
                                        onSaveMcpServer = viewModel::saveMcpServer,
                                        onDeleteMcpServer = viewModel::deleteMcpServer,
                                        skills = skills,
                                        onToggleSkillEnabled = viewModel::toggleSkillEnabled,
                                        onToggleSkillInstalled = viewModel::toggleSkillInstalled,
                                        onSaveSkill = viewModel::saveSkill,
                                        onImportSkillMarkdown = viewModel::importSkillMarkdown,
                                        onDeleteSkill = viewModel::deleteSkill,
                                        initialSection = toolsInitialSection,
                                        onOpenMcpUrl = viewModel::openExternalUrl,
                                        isImportingSkill = isImportingSkill,
                                        onImportSkillUri = { uri, onDone ->
                                            viewModel.importSkillFromUri(
                                                uri = uri,
                                                successPrefix = strings.skillImportedCount,
                                                failedPrefix = strings.skillImportFailed,
                                                onComplete = { ok -> if (ok) onDone() }
                                            )
                                        },
                                        onImportSkillGithubUrl = { url, onDone ->
                                            viewModel.importSkillFromGithubUrl(
                                                url = url,
                                                successPrefix = strings.skillImportedCount,
                                                failedPrefix = strings.skillImportFailed,
                                                onComplete = { ok -> if (ok) onDone() }
                                            )
                                        },
                                        onSaveMcpTokenAndConnect = viewModel::saveMcpTokenAndConnect,
                                        onCallMcpTool = viewModel::callMcpTool,
                                        onCreateSmartMcp = viewModel::createMcpFromSmartRequest
                                    )

                                    OmniDestination.LINUX -> LinuxWorkspaceScreen(
                                        prefs = prefs,
                                        logs = linuxLogs,
                                        files = linuxFiles,
                                        previewHtml = previewHtml,
                                        isRunning = isRunningLinux,
                                        initialTab = linuxInitialTab,
                                        getRemoteToken = viewModel::getRemoteLinuxToken,
                                        onSetMode = viewModel::setLinuxMode,
                                        onRunCommand = viewModel::runLinuxCommand,
                                        onClearLogs = viewModel::clearLinuxLogs,
                                        onSaveRemoteConfig = viewModel::saveRemoteLinuxConfig,
                                        onPreviewFile = viewModel::sendCodeToLinuxPreview,
                                        onSaveFile = viewModel::saveCodeToLinuxFile,
                                        onDeleteFile = viewModel::deleteLinuxFile,
                                        onSetDesktopInstalled = viewModel::setDesktopInstalled,
                                        requestedBrowserUrl = requestedBrowserUrl,
                                        onConsumeBrowserUrl = viewModel::consumeBrowserUrl,
                                        onOpenExternalUrl = viewModel::openExternalUrl,
                                        onOpenDrawer = { scope.launch { drawerState.open() } }
                                    )

                                    OmniDestination.SETTINGS -> SettingsScreen(
                                        prefs = prefs,
                                        providers = providers,
                                        providerTestStatuses = providerTestStatus,
                                        hasKey = { p -> viewModel.hasKeyForProvider(p) },
                                        getKey = { id -> viewModel.getProviderApiKeyMasked(id) },
                                        currentUser = currentUser,
                                        isSyncing = isSyncing,
                                        isOnline = isOnline,
                                        onSaveProvider = viewModel::saveProviderConfig,
                                        onDeleteProvider = viewModel::deleteCustomProvider,
                                        onTestProvider = viewModel::testProvider,
                                        onFetchOllamaModels = viewModel::fetchOllamaModels,
                                        onFetchModelsForDialog = viewModel::fetchModelsForDialog,
                                        onSelectLanguage = viewModel::setLanguage,
                                        onSelectTheme = viewModel::setThemeMode,
                                        onSyncNow = {
                                            viewModel.syncNow(strings.syncSuccess, strings.syncFailed)
                                        },
                                        onAuthChanged = viewModel::refreshAuthUser,
                                        onShowMessage = viewModel::emitMessage,
                                        authorizedFolderFileCount = authorizedFolderFiles.size,
                                        onGrantFolderAccess = { uri ->
                                            viewModel.setAuthorizedFolder(uri, strings.folderGrantedMsg)
                                        },
                                        onRevokeFolderAccess = {
                                            viewModel.revokeAuthorizedFolder(strings.folderRevokedMsg)
                                        },
                                        updateState = updateState,
                                        onSaveUpdateRepo = { repo ->
                                            viewModel.setUpdateRepoUrl(
                                                repo,
                                                strings.updateRepoSavedMsg,
                                                strings.updateRepoInvalidMsg
                                            )
                                        },
                                        onCheckUpdates = { viewModel.checkForAppUpdates(manual = true) },
                                        onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                                        onInstallDownloadedApk = viewModel::installDownloadedApk,
                                        onOpenExternalUrl = viewModel::openExternalUrl,
                                        desktopBridgeStatus = desktopBridgeStatus,
                                        hasDesktopBridgeToken = viewModel.getDesktopBridgeToken().isNotBlank(),
                                        onSaveDesktopBridge = viewModel::saveDesktopBridgeConfig,
                                        onTestDesktopBridge = { viewModel.testDesktopBridge() },
                                        onSyncAiToDesktop = { includeKey -> viewModel.syncAiModelsToDesktop(includeKey) },
                                        linkedDesktops = linkedDesktops,
                                        isDiscoveringDesktops = isDiscoveringDesktops,
                                        onRefreshLinkedDesktops = { viewModel.refreshLinkedDesktops(silent = false) },
                                        onConnectLinkedDesktop = viewModel::connectToLinkedDesktop
                                    )
                                }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerChatRow(
    conv: ConversationEntity,
    isActive: Boolean,
    onSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
        border = if (isActive) BorderStroke(1.dp, SkyCyan.copy(alpha = 0.4f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect)
            .testTag("drawer_chat_${conv.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conv.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (conv.lastPreview.isNotBlank()) {
                    Text(
                        text = conv.lastPreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onTogglePin) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = if (conv.isPinned) strings.unpinChat else strings.pinChat,
                    tint = if (conv.isPinned) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = strings.deleteChat,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerShortcutRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    badgeText: String? = null,
    testTag: String? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) SkyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = SkyCyan.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
