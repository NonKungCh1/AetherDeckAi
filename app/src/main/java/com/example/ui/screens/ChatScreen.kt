package com.example.ui.screens

import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.AttachmentKind
import com.example.data.local.AttachmentManager
import com.example.data.local.ChatAttachment
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.verticalScroll
import com.example.data.local.McpServerEntity
import com.example.data.local.MessageEntity
import com.example.data.local.ModelGroup
import com.example.data.local.ModelGroupMember
import com.example.data.local.OmniPrefs
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.SkillEntity
import com.example.data.remote.AiClient
import com.example.data.remote.DesktopHealthStatus
import com.example.data.remote.McpClient
import com.example.data.remote.ProviderQuotaState
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.MarkdownMessageBody
import com.example.ui.components.OmniLogoAvatar
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.TestStatus
import com.google.firebase.auth.FirebaseUser
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    prefs: OmniPrefs,
    isOnline: Boolean,
    messages: List<MessageEntity>,
    providers: List<ProviderConfigEntity>,
    mcpServers: List<McpServerEntity>,
    skills: List<SkillEntity>,
    currentUser: FirebaseUser?,
    isStreaming: Boolean,
    hasActiveKey: Boolean,
    configuredKeys: Set<String>,
    hasKeyForProvider: (ProviderConfigEntity) -> Boolean,
    providerTestStatuses: Map<String, TestStatus>,
    onRefreshProviderModels: (ProviderConfigEntity) -> Unit,
    initialDraft: String,
    onDraftChanged: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onSendMessage: (String) -> Boolean,
    onStopStreaming: () -> Unit,
    onSelectModel: (String, String) -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenMcp: () -> Unit,
    onOpenLinux: () -> Unit,
    onRunCodeInLinux: (String, String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    pendingAttachments: List<ChatAttachment> = emptyList(),
    authorizedFolderFileCount: Int = 0,
    onAttachUri: (Uri) -> Unit = {},
    onRemoveAttachment: (String) -> Unit = {},
    onGrantFolderAccess: (Uri) -> Unit = {},
    onSaveModelGroup: (String?, String, List<ModelGroupMember>, Int) -> Unit = { _, _, _, _ -> },
    onDeleteModelGroup: (String) -> Unit = {},
    providerQuotas: Map<String, ProviderQuotaState> = emptyMap(),
    onRefreshProviderBalance: (ProviderConfigEntity) -> Unit = {},
    onRefreshAllBalances: () -> Unit = {},
    onOpenBillingUrl: (String) -> Unit = {},
    desktopBridgeStatus: DesktopHealthStatus? = null,
    hasDesktopBridgeConfig: Boolean = false,
    onSetChatMode: (String) -> Unit = {},
    onTestDesktopBridge: () -> Unit = {},
    activeWorkStatus: String = "",
    activeWorkStartedAtMs: Long = 0L
) {
    val strings = LocalAppStrings.current
    val isThai = LocalAppLanguage.current.name == "TH"
    val isDark = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var showModelMenu by remember { mutableStateOf(false) }
    var showCreditsSheet by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var showContextMenu by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }
    var showOutsidePermDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> uris.forEach { onAttachUri(it) } }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onAttachUri(uri) }

    val anyFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onAttachUri(uri) }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) onGrantFolderAccess(uri) }

    var draftText by remember { mutableStateOf(initialDraft) }
    var pendingText by remember { mutableStateOf<String?>(null) }
    var commandVersion by remember { mutableIntStateOf(0) }
    fun setComposerText(text: String) {
        draftText = text
        onDraftChanged(text)
        pendingText = text
        commandVersion++
    }

    val readyProviders = remember(providers, configuredKeys) {
        providers.filter { it.providerType == "ollama" || hasKeyForProvider(it) }
    }
    val unconfiguredProviders = remember(providers, configuredKeys) {
        providers.filter { it.providerType != "ollama" && !hasKeyForProvider(it) }
    }
    val isGroupSelected = prefs.selectedProviderId == ModelGroup.GROUP_PROVIDER_ID
    val selectedGroup = remember(isGroupSelected, prefs.modelGroups, prefs.selectedModelId) {
        if (isGroupSelected) prefs.modelGroups.firstOrNull { it.id == prefs.selectedModelId } else null
    }
    val selectedProvider = remember(isGroupSelected, providers, prefs.selectedProviderId, readyProviders) {
        if (!isGroupSelected) {
            providers.firstOrNull { it.id == prefs.selectedProviderId }
                ?: readyProviders.firstOrNull()
                ?: providers.firstOrNull()
        } else null
    }
    val selectedModel = if (selectedGroup != null) selectedGroup.name
    else prefs.selectedModelId.ifBlank { selectedProvider?.defaultModel.orEmpty() }
    val activeSkillsCount = remember(skills) { skills.count { it.isInstalled && it.isEnabled } }
    val activeMcpCount = remember(mcpServers) { mcpServers.count { it.isEnabled } }
    val isLocalProvider = selectedProvider?.providerType == "ollama"

    val activeQuota = selectedProvider?.let { providerQuotas[it.id] }
    val hasQuotaAlert = activeQuota?.isQuotaExhausted == true ||
        activeQuota?.isRateLimited == true ||
        activeQuota?.balance?.isAvailable == false

    val listState = rememberLazyListState()
    // Animate smoothly only when message count changes (new turn), not on every streamed chunk
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }
    // Lightweight instant snap during streaming only if user is already following the bottom
    LaunchedEffect(isStreaming, messages.lastOrNull()?.content?.length) {
        if (isStreaming && messages.isNotEmpty()) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= messages.lastIndex - 1) {
                listState.scrollToItem(messages.lastIndex)
            }
        }
    }

    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF06080B), Color(0xFF090D13), Color(0xFF0D131B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF6F8FB), Color(0xFFEDF2F7)))
    }
    val cardBg = if (isDark) Color(0xFF141921) else Color.White
    val cardBorder = if (isDark) Color(0xFF252F3D) else Color(0xFFD5DFEB)
    val pillBg = if (isDark) Color(0xFF121720) else Color(0xFFEAF0F6)
    val mutedText = if (isDark) Color(0xFF8C97A8) else Color(0xFF64748B)
    val primaryText = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)

    val greeting = remember(currentUser?.displayName, strings) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val salutation = when {
            hour < 12 -> strings.greetingMorning
            hour < 17 -> strings.greetingAfternoon
            else -> strings.greetingEvening
        }
        val name = currentUser?.displayName?.substringBefore(" ")?.takeIf { it.isNotBlank() }
            ?: strings.creatorName
        "$salutation, $name"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal Floating Header (matches sleek screenshot with 3-line menu button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDark) Color(0xFF141921).copy(alpha = 0.9f) else Color.White,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("chat_menu_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = strings.openMenu,
                            tint = primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Subtle center active model/title when inside an active conversation
                if (messages.isNotEmpty()) {
                    Text(
                        text = selectedModel.ifBlank { strings.appName },
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (messages.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color(0xFF141921).copy(alpha = 0.9f) else Color.White,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onNewChat,
                                modifier = Modifier.testTag("new_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = strings.newChat,
                                    tint = primaryText,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF141921).copy(alpha = 0.9f) else Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (hasQuotaAlert) AmberWarning.copy(alpha = 0.7f) else cardBorder
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = { showCreditsSheet = true },
                                modifier = Modifier.testTag("chat_credits_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = if (isThai) "เครดิตและโควต้า AI" else "AI Credits & Quota",
                                    tint = when {
                                        activeQuota?.isQuotaExhausted == true -> MaterialTheme.colorScheme.error
                                        hasQuotaAlert -> AmberWarning
                                        else -> TerminalEmerald
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (hasQuotaAlert) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 9.dp, end = 9.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (activeQuota?.isQuotaExhausted == true) MaterialTheme.colorScheme.error
                                            else AmberWarning
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Center Area: Minimal Greeting OR Conversation Messages
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 32.dp)
                            .padding(bottom = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Subtle Ambient Glow behind OmniAI emblem
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                SkyCyan.copy(alpha = 0.24f),
                                                TerminalEmerald.copy(alpha = 0.12f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 68)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = strings.whatShouldWeWorkOn,
                            style = MaterialTheme.typography.bodyLarge,
                            color = mutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val lastMsgId = messages.lastOrNull()?.id
                        items(
                            items = messages,
                            key = { it.id },
                            contentType = { it.role }
                        ) { msg ->
                            ChatBubbleMinimal(
                                message = msg,
                                isDark = isDark,
                                isStreamingThis = isStreaming && msg.id == lastMsgId && msg.role == "assistant",
                                activeWorkStatus = activeWorkStatus,
                                activeWorkStartedAtMs = activeWorkStartedAtMs,
                                onRunCodeInLinux = onRunCodeInLinux,
                                onPreviewHtml = onPreviewHtml,
                                onShowMessage = onShowMessage
                            )
                        }
                    }
                }
            }

            // Bottom Floating Area: 2 Pill Chips + Rounded Composer Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Row of 2 compact pill chips (like "Remote v" and "+ No project v")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isPcConnected = desktopBridgeStatus?.ok == true
                    val isPcModeActive = prefs.chatMode == "pc" && (isPcConnected || hasDesktopBridgeConfig)

                    // Pill 1: Cloud / Local Ollama mode
                    Box {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isPcModeActive) pillBg else pillBg,
                            border = BorderStroke(
                                1.dp,
                                if (!isPcModeActive && isOnline) SkyCyan.copy(alpha = 0.45f) else cardBorder
                            ),
                            modifier = Modifier
                                .clickable { showModeMenu = true }
                                .testTag("chat_mode_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLocalProvider || !isOnline) Icons.Outlined.Computer else Icons.Outlined.Cloud,
                                    contentDescription = null,
                                    tint = if (isOnline) SkyCyan else AmberWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isLocalProvider) strings.modeLocal else strings.modeCloud,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = primaryText
                                )
                                Icon(
                                    Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showModeMenu,
                            onDismissRequest = { showModeMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("${strings.modeCloud} (API Keys)") },
                                leadingIcon = { Icon(Icons.Outlined.Cloud, null) },
                                onClick = {
                                    showModeMenu = false
                                    onSetChatMode("cloud")
                                    providers.firstOrNull { it.requiresApiKey }?.let {
                                        onSelectModel(it.id, it.defaultModel)
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("${strings.modeLocal} (Ollama Offline)") },
                                leadingIcon = { Icon(Icons.Outlined.Computer, null) },
                                onClick = {
                                    showModeMenu = false
                                    onSetChatMode("local")
                                    providers.firstOrNull { it.providerType == "ollama" }?.let {
                                        onSelectModel(it.id, it.defaultModel)
                                    }
                                }
                            )
                            if (hasDesktopBridgeConfig || isPcConnected) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isPcConnected) "${strings.modePc} (v${desktopBridgeStatus?.version ?: ""})"
                                            else "${strings.modePc} (${strings.modePcOffline})"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.Laptop,
                                            null,
                                            tint = if (isPcConnected) TerminalEmerald else AmberWarning
                                        )
                                    },
                                    onClick = {
                                        showModeMenu = false
                                        onSetChatMode("pc")
                                        if (!isPcConnected) onTestDesktopBridge()
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(strings.navLinux) },
                                leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                                onClick = {
                                    showModeMenu = false
                                    onOpenLinux()
                                }
                            )
                        }
                    }

                    // Pill 1.5: Dedicated PC Mode toggle right beside Cloud
                    if (isPcConnected || hasDesktopBridgeConfig) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isPcModeActive) TerminalEmerald.copy(alpha = 0.16f) else pillBg,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isPcModeActive && isPcConnected -> TerminalEmerald.copy(alpha = 0.7f)
                                    isPcConnected -> TerminalEmerald.copy(alpha = 0.35f)
                                    else -> AmberWarning.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier
                                .clickable {
                                    if (isPcModeActive) {
                                        onSetChatMode("cloud")
                                    } else {
                                        onSetChatMode("pc")
                                        if (!isPcConnected) {
                                            onTestDesktopBridge()
                                        }
                                    }
                                }
                                .testTag("chat_mode_pc_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isPcConnected) TerminalEmerald else AmberWarning)
                                )
                                Text(
                                    text = strings.modePc,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isPcModeActive) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isPcModeActive) TerminalEmerald else primaryText
                                )
                            }
                        }
                    }

                    // Pill 2: Skills & MCP Context selector
                    Box {
                        val contextLabel = if (activeSkillsCount == 0 && activeMcpCount == 0) {
                            strings.noContextPill
                        } else {
                            "${strings.navSkills}: $activeSkillsCount • MCP: $activeMcpCount"
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = pillBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .clickable { showContextMenu = true }
                                .testTag("chat_context_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddBox,
                                    contentDescription = null,
                                    tint = if (activeSkillsCount > 0 || activeMcpCount > 0) TerminalEmerald else mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = contextLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showContextMenu,
                            onDismissRequest = { showContextMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("${strings.skillsTitle} ($activeSkillsCount)") },
                                leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                                onClick = {
                                    showContextMenu = false
                                    onOpenSkills()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("${strings.mcpTitle} ($activeMcpCount)") },
                                leadingIcon = { Icon(Icons.Outlined.Hub, null) },
                                onClick = {
                                    showContextMenu = false
                                    onOpenMcp()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(strings.linuxTitle) },
                                leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                                onClick = {
                                    showContextMenu = false
                                    onOpenLinux()
                                }
                            )
                        }
                    }
                }

                // Slash (/) Skill & MCP Command Picker directly above composer
                val slashRegex = remember { Regex("(^|\\s)/([^\\s]*)$") }
                val slashMatch = remember(draftText) { slashRegex.find(draftText) }
                val slashQuery = slashMatch?.groupValues?.getOrNull(2)?.lowercase()
                data class SlashCommandItem(
                    val slug: String,
                    val title: String,
                    val subtitle: String,
                    val isMcp: Boolean
                )
                val slashItems = remember(slashQuery, skills, mcpServers) {
                    if (slashQuery == null) emptyList()
                    else {
                        val skillEntries = skills
                            .filter { it.isInstalled }
                            .map { s ->
                                SlashCommandItem(
                                    slug = McpClient.skillCommandSlug(s.name),
                                    title = s.name,
                                    subtitle = s.description.ifBlank { s.category },
                                    isMcp = false
                                )
                            }
                        val mcpEntries = mcpServers
                            .filter { it.isEnabled || it.status == "connected" }
                            .map { m ->
                                SlashCommandItem(
                                    slug = McpClient.commandSlug(m.name, m.presetType),
                                    title = m.name,
                                    subtitle = m.description.ifBlank { "MCP Server" },
                                    isMcp = true
                                )
                            }
                        (skillEntries + mcpEntries).filter { item ->
                            slashQuery.isEmpty() ||
                                item.slug.contains(slashQuery, ignoreCase = true) ||
                                item.title.contains(slashQuery, ignoreCase = true) ||
                                item.subtitle.contains(slashQuery, ignoreCase = true)
                        }.take(8)
                    }
                }

                if (slashItems.isNotEmpty() && slashMatch != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("slash_command_picker")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = "Skills & MCP ( / )",
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                            )
                            slashItems.forEach { item ->
                                val accent = if (item.isMcp) SkyCyan else TerminalEmerald
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val prefixEnd = slashMatch.range.first + slashMatch.groupValues[1].length
                                            val updated = draftText.substring(0, prefixEnd) + "/${item.slug} "
                                            setComposerText(updated)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("slash_item_${item.slug}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.14f),
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (item.isMcp) Icons.Outlined.Hub else Icons.Outlined.AutoAwesome,
                                                contentDescription = item.title,
                                                tint = accent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "/${item.slug}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                color = accent,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Rounded Composer Card (matches screenshot!)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (prefs.authorizedFolderName.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TerminalEmerald.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.35f)),
                                modifier = Modifier.clickable { folderTreeLauncher.launch(null) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.FolderOpen,
                                        contentDescription = null,
                                        tint = TerminalEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${prefs.authorizedFolderName} ($authorizedFolderFileCount)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TerminalEmerald,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (pendingAttachments.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pendingAttachments.forEach { att ->
                                    val icon = when (att.kind) {
                                        AttachmentKind.IMAGE -> Icons.Outlined.Image
                                        AttachmentKind.AUDIO -> Icons.Outlined.AudioFile
                                        else -> Icons.Outlined.AttachFile
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = pillBg,
                                        border = BorderStroke(1.dp, cardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 8.dp, top = 2.dp, bottom = 2.dp, end = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(icon, contentDescription = null, tint = SkyCyan, modifier = Modifier.size(15.dp))
                                            Text(
                                                text = att.displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 110.dp)
                                            )
                                            val sz = AttachmentManager.formatSize(att.sizeBytes)
                                            if (sz.isNotEmpty()) {
                                                Text(
                                                    text = sz,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = mutedText,
                                                    maxLines = 1
                                                )
                                            }
                                            IconButton(
                                                onClick = { onRemoveAttachment(att.id) },
                                                modifier = Modifier.testTag("remove_attachment_${att.id}")
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = strings.delete,
                                                    tint = mutedText,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val inputHint = if (!isOnline && !isLocalProvider) strings.offlineChatHint else strings.describeTaskHint
                        AndroidView(
                            factory = { ctx ->
                                EditText(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.WRAP_CONTENT
                                    )
                                    background = null
                                    setPadding(0, 8, 12, 8)
                                    gravity = Gravity.TOP or Gravity.START
                                    inputType = InputType.TYPE_CLASS_TEXT or
                                        InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                                        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                                    minLines = 1
                                    maxLines = 5
                                    isVerticalScrollBarEnabled = true
                                    textSize = 15.5f
                                    runCatching {
                                        typeface = ResourcesCompat.getFont(ctx, R.font.noto_sans_thai)
                                    }
                                    hint = inputHint
                                    contentDescription = inputHint
                                    setTextColor(primaryText.toArgb())
                                    setHintTextColor(mutedText.toArgb())
                                    highlightColor = SkyCyan.copy(alpha = 0.25f).toArgb()
                                    if (draftText.isNotEmpty()) {
                                        setText(draftText)
                                        setSelection(text.length)
                                    }
                                    tag = commandVersion
                                    addTextChangedListener(object : TextWatcher {
                                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                                        override fun afterTextChanged(s: Editable?) {
                                            val current = s?.toString().orEmpty()
                                            if (current != draftText) {
                                                draftText = current
                                                onDraftChanged(current)
                                            }
                                        }
                                    })
                                }
                            },
                            update = { editText ->
                                editText.hint = inputHint
                                editText.contentDescription = inputHint
                                editText.setTextColor(primaryText.toArgb())
                                editText.setHintTextColor(mutedText.toArgb())
                                // Only replace text when explicitly commanded (clear after send / quick suggestion)
                                val lastHandled = editText.tag as? Int ?: 0
                                if (lastHandled != commandVersion) {
                                    val target = pendingText.orEmpty()
                                    editText.tag = commandVersion
                                    if (editText.text?.toString() != target) {
                                        editText.setText(target)
                                        editText.setSelection(editText.text?.length ?: 0)
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .testTag("chat_message_input")
                        )

                        // Bottom Composer Toolbar: +  [✦ Model]  🛡       (↑)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // + Quick Actions
                                Box {
                                    IconButton(
                                        onClick = { showPlusMenu = true },
                                        modifier = Modifier.testTag("chat_plus_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.Add,
                                            contentDescription = strings.quickActions,
                                            tint = primaryText,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showPlusMenu,
                                        onDismissRequest = { showPlusMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(strings.attachImage) },
                                            leadingIcon = { Icon(Icons.Outlined.Image, null, tint = SkyCyan) },
                                            onClick = {
                                                showPlusMenu = false
                                                imagePickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.attachAudio) },
                                            leadingIcon = { Icon(Icons.Outlined.AudioFile, null, tint = TerminalEmerald) },
                                            onClick = {
                                                showPlusMenu = false
                                                audioPickerLauncher.launch(arrayOf("audio/*"))
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.attachAnyFile) },
                                            leadingIcon = { Icon(Icons.Outlined.AttachFile, null) },
                                            onClick = {
                                                showPlusMenu = false
                                                showOutsidePermDialog = true
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.grantFolderAccess) },
                                            leadingIcon = { Icon(Icons.Outlined.FolderOpen, null, tint = AmberWarning) },
                                            onClick = {
                                                showPlusMenu = false
                                                folderTreeLauncher.launch(null)
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(strings.promptSuggest1, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                                            onClick = {
                                                setComposerText(strings.promptSuggest1)
                                                showPlusMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.promptSuggest3, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                                            onClick = {
                                                setComposerText(strings.promptSuggest3)
                                                showPlusMenu = false
                                            }
                                        )
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text(strings.quickSetupKeys) },
                                            leadingIcon = { Icon(Icons.Outlined.Key, null) },
                                            onClick = {
                                                showPlusMenu = false
                                                onOpenSettings()
                                            }
                                        )
                                    }
                                }

                                // ✦ Model Selector Pill
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isDark) Color(0xFF1D2430) else Color(0xFFEAF0F6),
                                        modifier = Modifier
                                            .clickable { showModelMenu = true }
                                            .testTag("model_selector_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                if (selectedGroup != null) Icons.Outlined.Groups else Icons.Outlined.AutoAwesome,
                                                contentDescription = strings.selectModel,
                                                tint = if (selectedGroup != null) TerminalEmerald else SkyCyan,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = if (selectedGroup != null) selectedGroup.name
                                                else selectedModel.substringAfterLast('/').ifBlank { strings.selectModel },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 126.dp)
                                            )
                                        Icon(
                                            Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = mutedText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                                // Shield Key Status Icon
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("chat_key_shield_button")
                                ) {
                                    Icon(
                                        imageVector = if (hasActiveKey || isLocalProvider) Icons.Outlined.VerifiedUser else Icons.Outlined.Shield,
                                        contentDescription = if (hasActiveKey || isLocalProvider) strings.providerKeySaved else strings.missingKeyTitle,
                                        tint = if (hasActiveKey || isLocalProvider) TerminalEmerald else AmberWarning,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            // Circular Up-Arrow Send Button (↑)
                            val canSend = draftText.isNotBlank() || pendingAttachments.isNotEmpty()
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isStreaming -> MaterialTheme.colorScheme.error
                                    canSend -> SkyCyan
                                    isDark -> Color(0xFF232C3A)
                                    else -> Color(0xFFDDE5EF)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = isStreaming || canSend) {
                                        if (isStreaming) {
                                            onStopStreaming()
                                        } else {
                                            val ok = onSendMessage(draftText)
                                            if (ok) {
                                                setComposerText("")
                                            }
                                        }
                                    }
                                    .testTag(if (isStreaming) "chat_stop_button" else "chat_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isStreaming) Icons.Outlined.Stop else Icons.Outlined.ArrowUpward,
                                        contentDescription = if (isStreaming) strings.stop else strings.send,
                                        tint = when {
                                            isStreaming -> Color.White
                                            canSend -> Color(0xFF06080B)
                                            else -> mutedText
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOutsidePermDialog) {
        AlertDialog(
            onDismissRequest = { showOutsidePermDialog = false },
            title = { Text(strings.outsideFilePermTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.outsideFilePermBody, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        strings.attachmentLimitHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showOutsidePermDialog = false
                        anyFileLauncher.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.testTag("confirm_outside_file_perm")
                ) {
                    Text(strings.allowAccess)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOutsidePermDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showModelMenu) {
        ModelPickerBottomSheet(
            modelGroups = prefs.modelGroups,
            readyProviders = readyProviders,
            unconfiguredProviders = unconfiguredProviders,
            selectedProviderId = if (selectedGroup != null) ModelGroup.GROUP_PROVIDER_ID else selectedProvider?.id.orEmpty(),
            selectedModelId = if (selectedGroup != null) selectedGroup.id else selectedModel,
            providerTestStatuses = providerTestStatuses,
            isDark = isDark,
            onDismiss = { showModelMenu = false },
            onSelectModel = { pId, mId ->
                onSelectModel(pId, mId)
                showModelMenu = false
            },
            onSaveGroup = onSaveModelGroup,
            onDeleteGroup = onDeleteModelGroup,
            onRefreshProvider = onRefreshProviderModels,
            onOpenSettings = {
                showModelMenu = false
                onOpenSettings()
            }
        )
    }

    if (showCreditsSheet) {
        ProviderCreditsSheet(
            providers = providers,
            activeProviderId = selectedProvider?.id,
            hasKeyForProvider = hasKeyForProvider,
            quotas = providerQuotas,
            isDark = isDark,
            onDismiss = { showCreditsSheet = false },
            onRefreshProvider = onRefreshProviderBalance,
            onRefreshAll = onRefreshAllBalances,
            onOpenBillingUrl = onOpenBillingUrl,
            onOpenSettings = onOpenSettings
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ModelPickerBottomSheet(
    modelGroups: List<ModelGroup>,
    readyProviders: List<ProviderConfigEntity>,
    unconfiguredProviders: List<ProviderConfigEntity>,
    selectedProviderId: String,
    selectedModelId: String,
    providerTestStatuses: Map<String, TestStatus>,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSelectModel: (String, String) -> Unit,
    onSaveGroup: (String?, String, List<ModelGroupMember>, Int) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onRefreshProvider: (ProviderConfigEntity) -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var freeOnly by remember { mutableStateOf(false) }
    var showGroupEditor by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<ModelGroup?>(null) }

    val cardBg = if (isDark) Color(0xFF141B26) else Color(0xFFF1F5F9)
    val cardBorder = if (isDark) Color(0xFF253245) else Color(0xFFD5DFEB)
    val mutedText = if (isDark) Color(0xFF8C97A8) else Color(0xFF64748B)

    val totalModelsCount = remember(readyProviders) {
        readyProviders.sumOf { it.models.size }
    }
    val totalFreeCount = remember(readyProviders) {
        readyProviders.sumOf { p ->
            p.models.count { m -> AiClient.isFreeModel(p.providerType, p.baseUrl, m) }
        }
    }

    val filteredReady = remember(readyProviders, query, freeOnly) {
        val q = query.trim()
        readyProviders.mapNotNull { p ->
            val matchedModels = p.models
                .filter { m ->
                    val okQuery = q.isEmpty() || m.contains(q, true) || p.name.contains(q, true)
                    val okFree = !freeOnly || AiClient.isFreeModel(p.providerType, p.baseUrl, m)
                    okQuery && okFree
                }
                .sortedWith(
                    compareBy<String>(
                        { if (AiClient.isFreeModel(p.providerType, p.baseUrl, it)) 0 else 1 },
                        { it.lowercase() }
                    )
                )
            if (matchedModels.isEmpty()) null else p.copy(availableModelsCsv = matchedModels.joinToString(","))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) Color(0xFF0D131C) else Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SkyCyan.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = SkyCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = strings.selectModel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${strings.configuredProvidersHeader}: ${readyProviders.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TerminalEmerald
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("model_sheet_settings_button")
                ) {
                    Icon(
                        Icons.Outlined.Settings,
                        contentDescription = strings.navSettings,
                        tint = mutedText
                    )
                }
            }

            // Search Bar + FREE filter chip
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("${strings.selectModel} ($totalModelsCount)", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("model_sheet_search_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !freeOnly,
                    onClick = { freeOnly = false },
                    label = { Text("ทั้งหมด ($totalModelsCount)", maxLines = 1) },
                    modifier = Modifier.testTag("model_sheet_filter_all")
                )
                FilterChip(
                    selected = freeOnly,
                    onClick = { freeOnly = !freeOnly },
                    label = { Text("FREE ($totalFreeCount)", maxLines = 1) },
                    leadingIcon = if (freeOnly) {
                        { Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp), tint = TerminalEmerald) }
                    } else null,
                    modifier = Modifier.testTag("model_sheet_filter_free")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (query.isBlank()) {
                    item(key = "groups_section") {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = TerminalEmerald.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Groups,
                                            contentDescription = null,
                                            tint = TerminalEmerald,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            text = strings.aiGroupsTitle,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            editingGroup = null
                                            showGroupEditor = true
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("create_model_group_button")
                                    ) {
                                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(strings.createGroupBtn, maxLines = 1)
                                    }
                                }

                                if (modelGroups.isEmpty()) {
                                    Text(
                                        text = strings.groupEmptyHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedText
                                    )
                                } else {
                                    modelGroups.forEach { grp ->
                                        val isGrpSelected = selectedProviderId == ModelGroup.GROUP_PROVIDER_ID && selectedModelId == grp.id
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isGrpSelected) TerminalEmerald.copy(alpha = 0.16f) else cardBg,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isGrpSelected) TerminalEmerald.copy(alpha = 0.6f) else cardBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onSelectModel(ModelGroup.GROUP_PROVIDER_ID, grp.id) }
                                                .testTag("model_group_item_${grp.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = grp.name,
                                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                        color = if (isGrpSelected) TerminalEmerald else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = grp.members.joinToString(" + ") { it.modelId.substringAfterLast('/') },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = mutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row {
                                                    IconButton(onClick = {
                                                        editingGroup = grp
                                                        showGroupEditor = true
                                                    }) {
                                                        Icon(Icons.Outlined.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = { onDeleteGroup(grp.id) }) {
                                                        Icon(
                                                            Icons.Outlined.DeleteOutline,
                                                            contentDescription = strings.delete,
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (filteredReady.isNotEmpty()) {
                    items(filteredReady, key = { it.id }) { provider ->
                        val status = providerTestStatuses[provider.id]
                        val isRefreshing = status is TestStatus.Testing
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            if (provider.providerType == "ollama") Icons.Outlined.Computer else Icons.Outlined.Cloud,
                                            contentDescription = null,
                                            tint = if (provider.providerType == "ollama") TerminalEmerald else SkyCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column {
                                            Text(
                                                text = provider.name,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val pFreeCount = provider.models.count { m -> AiClient.isFreeModel(provider.providerType, provider.baseUrl, m) }
                                            Text(
                                                text = buildString {
                                                    append(if (provider.providerType == "ollama") strings.providerReadyOffline else strings.providerKeySaved)
                                                    append(" • ${provider.models.size} โมเดล")
                                                    if (pFreeCount > 0) append(" • ฟรี $pFreeCount")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TerminalEmerald
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRefreshProvider(provider) },
                                        enabled = !isRefreshing,
                                        modifier = Modifier.testTag("refresh_models_${provider.id}")
                                    ) {
                                        if (isRefreshing) {
                                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = SkyCyan)
                                        } else {
                                            Icon(
                                                Icons.Outlined.Refresh,
                                                contentDescription = strings.fetchModelsBtn,
                                                tint = SkyCyan,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                                provider.models.forEach { model ->
                                    val isSelected = provider.id == selectedProviderId && model == selectedModelId
                                    val isFree = AiClient.isFreeModel(provider.providerType, provider.baseUrl, model)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) SkyCyan.copy(alpha = 0.14f) else Color.Transparent,
                                        border = if (isSelected) BorderStroke(1.dp, SkyCyan.copy(alpha = 0.5f)) else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectModel(provider.id, model) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = model,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                color = if (isSelected) SkyCyan else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (isFree) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = TerminalEmerald.copy(alpha = 0.16f),
                                                    border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.45f))
                                                ) {
                                                    Text(
                                                        text = "FREE",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = TerminalEmerald,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Outlined.CheckCircle,
                                                    contentDescription = null,
                                                    tint = SkyCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (unconfiguredProviders.isNotEmpty() && query.isBlank()) {
                    item(key = "unconfigured_header") {
                        Text(
                            text = strings.providerKeyMissing,
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedText,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }
                    items(unconfiguredProviders, key = { "u_${it.id}" }) { provider ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Outlined.Key,
                                        contentDescription = null,
                                        tint = AmberWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = provider.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = strings.setupKeyToUse,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberWarning
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGroupEditor) {
        ModelGroupEditorDialog(
            initial = editingGroup,
            readyProviders = readyProviders,
            onDismiss = { showGroupEditor = false },
            onSave = { name, members, synthIdx ->
                onSaveGroup(editingGroup?.id, name, members, synthIdx)
                showGroupEditor = false
                onDismiss()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelGroupEditorDialog(
    initial: ModelGroup?,
    readyProviders: List<ProviderConfigEntity>,
    onDismiss: () -> Unit,
    onSave: (String, List<ModelGroupMember>, Int) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var selected by remember { mutableStateOf(initial?.members.orEmpty()) }
    var synthIndex by remember { mutableIntStateOf(initial?.synthesizerIndex ?: 0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedProviderFilter by remember { mutableStateOf<String?>(null) }

    val allChoices = remember(readyProviders) {
        readyProviders.flatMap { p ->
            p.models.map { m -> p to m }
        }
    }

    val filteredChoices = remember(allChoices, searchQuery, selectedProviderFilter) {
        val q = searchQuery.trim()
        allChoices.filter { (provider, model) ->
            val matchProvider = selectedProviderFilter == null || provider.id == selectedProviderFilter
            val matchQuery = q.isEmpty() ||
                model.contains(q, ignoreCase = true) ||
                provider.name.contains(q, ignoreCase = true)
            matchProvider && matchQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (initial == null) strings.createGroupBtn else strings.editGroupTitle)
                Text(
                    text = "${strings.groupTotalModelsLabel}: ${allChoices.size} • ${strings.groupSelectedCountLabel}: ${selected.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyCyan
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.groupNameLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input")
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.groupSearchHint, style = MaterialTheme.typography.bodySmall) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_model_search_input")
                )

                if (readyProviders.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedProviderFilter == null,
                            onClick = { selectedProviderFilter = null },
                            label = {
                                Text("${strings.groupAllProvidersLabel} (${allChoices.size})", maxLines = 1)
                            }
                        )
                        readyProviders.forEach { p ->
                            FilterChip(
                                selected = selectedProviderFilter == p.id,
                                onClick = {
                                    selectedProviderFilter = if (selectedProviderFilter == p.id) null else p.id
                                },
                                label = {
                                    Text("${p.name} (${p.models.size})", maxLines = 1)
                                }
                            )
                        }
                    }
                }

                Text(
                    text = strings.selectGroupMembersHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (allChoices.isEmpty()) {
                    Text(
                        text = strings.groupNoReadyMembers,
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarning
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 280.dp)
                            .testTag("group_models_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = filteredChoices,
                            key = { (provider, model) -> "${provider.id}::$model" }
                        ) { (provider, model) ->
                            val member = ModelGroupMember(provider.id, model)
                            val checked = member in selected
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (checked) TerminalEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (checked) TerminalEmerald.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selected = if (checked) selected - member else selected + member
                                        if (synthIndex >= selected.size) synthIndex = 0
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selected = if (isChecked) selected + member else selected - member
                                            if (synthIndex >= selected.size) synthIndex = 0
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = model,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = provider.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selected.size >= 2) {
                    Text(
                        text = strings.leadModelLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selected.forEachIndexed { idx, m ->
                            FilterChip(
                                selected = idx == synthIndex,
                                onClick = { synthIndex = idx },
                                label = { Text(m.modelId.substringAfterLast('/'), maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, selected, synthIndex) },
                enabled = name.isNotBlank() && selected.size >= 2,
                modifier = Modifier.testTag("save_model_group_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun ChatBubbleMinimal(
    message: MessageEntity,
    isDark: Boolean,
    isStreamingThis: Boolean,
    activeWorkStatus: String = "",
    activeWorkStartedAtMs: Long = 0L,
    onRunCodeInLinux: (String, String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isUser = message.role == "user"
    var showStepDetail by remember(message.id) { mutableStateOf(false) }
    var elapsedSec by remember(message.id, isStreamingThis, activeWorkStartedAtMs) {
        mutableIntStateOf(
            if (activeWorkStartedAtMs > 0L) ((System.currentTimeMillis() - activeWorkStartedAtMs) / 1000L).toInt().coerceAtLeast(1)
            else 1
        )
    }

    LaunchedEffect(isStreamingThis, activeWorkStartedAtMs) {
        if (isStreamingThis && activeWorkStartedAtMs > 0L) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - activeWorkStartedAtMs) / 1000L).toInt().coerceAtLeast(1)
                kotlinx.coroutines.delay(1_000L)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp
            ),
            color = when {
                isUser && isDark -> Color(0xFF1A2535)
                isUser -> Color(0xFFE0F2FE)
                isDark -> Color(0xFF10151D)
                else -> Color.White
            },
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> SkyCyan.copy(alpha = 0.35f)
                    isDark -> Color(0xFF222C3A)
                    else -> Color(0xFFD5DFEB)
                }
            ),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 22)
                        Text(
                            text = "AetherDeckAi",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkyCyan
                        )
                        if (isStreamingThis) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = SkyCyan
                            )
                        }
                    }
                }
                if (message.content.isEmpty() && isStreamingThis) {
                    Text(
                        text = activeWorkStatus.ifBlank { strings.thinking },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MarkdownMessageBody(
                        text = message.content,
                        textColor = if (isUser && !isDark) Color(0xFF0C4A6E) else MaterialTheme.colorScheme.onSurface,
                        onRunInLinux = onRunCodeInLinux,
                        onPreviewHtml = onPreviewHtml,
                        onCopied = onShowMessage
                    )
                }
            }
        }

        // Under-message live status & "Worked for Xs" row (matching requested screenshot)
        if (!isUser && (isStreamingThis || message.workedSeconds != null)) {
            val mutedTint = if (isDark) Color(0xFF8B949E) else Color(0xFF64748B)
            val labelText = if (isStreamingThis) {
                "${activeWorkStatus.ifBlank { "กำลังคิด..." }} (${elapsedSec}s)"
            } else {
                "Worked for ${message.workedSeconds}s"
            }
            val hasDetails = !isStreamingThis && !message.statusSummary.isNullOrBlank()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .then(
                        if (hasDetails) {
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showStepDetail = !showStepDetail }
                                .padding(horizontal = 4.dp, vertical = 12.dp)
                        } else {
                            Modifier.padding(top = 6.dp, start = 2.dp, bottom = 2.dp)
                        }
                    )
                    .testTag(if (isStreamingThis) "msg_live_status" else "msg_worked_row")
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = labelText,
                    tint = mutedTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = mutedTint
                )
            }
            if (hasDetails && showStepDetail) {
                Text(
                    text = message.statusSummary.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedTint.copy(alpha = 0.85f),
                    modifier = Modifier.padding(start = 26.dp, bottom = 4.dp)
                )
            }
        }
    }
}
