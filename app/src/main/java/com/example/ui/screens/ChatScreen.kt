package com.example.ui.screens

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.local.McpServerEntity
import com.example.data.local.MessageEntity
import com.example.data.local.OmniPrefs
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.SkillEntity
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
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isDark = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var showModelMenu by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var showContextMenu by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }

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
    val selectedProvider = providers.firstOrNull { it.id == prefs.selectedProviderId }
        ?: readyProviders.firstOrNull()
        ?: providers.firstOrNull()
    val selectedModel = prefs.selectedModelId.ifBlank { selectedProvider?.defaultModel.orEmpty() }
    val activeSkillsCount = skills.count { it.isInstalled && it.isEnabled }
    val activeMcpCount = mcpServers.count { it.isEnabled }
    val isLocalProvider = selectedProvider?.providerType == "ollama"

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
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
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = if (isDark) Color(0xFF141921).copy(alpha = 0.9f) else Color.White,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("chat_quick_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = strings.navSettings,
                                    tint = mutedText,
                                    modifier = Modifier.size(20.dp)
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
                        items(messages, key = { it.id }) { msg ->
                            ChatBubbleMinimal(
                                message = msg,
                                isDark = isDark,
                                isStreamingThis = isStreaming && msg.id == messages.lastOrNull()?.id && msg.role == "assistant",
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
                    // Pill 1: Cloud / Local Ollama / Remote mode
                    Box {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = pillBg,
                            border = BorderStroke(1.dp, cardBorder),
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
                                    providers.firstOrNull { it.providerType == "ollama" }?.let {
                                        onSelectModel(it.id, it.defaultModel)
                                    }
                                }
                            )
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
                                            text = { Text(strings.promptSuggest1, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                                            onClick = {
                                                setComposerText(strings.promptSuggest1)
                                                showPlusMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.promptSuggest2, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                                            onClick = {
                                                setComposerText(strings.promptSuggest2)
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
                                                Icons.Outlined.AutoAwesome,
                                                contentDescription = strings.selectModel,
                                                tint = SkyCyan,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = selectedModel.substringAfterLast('/').ifBlank { strings.selectModel },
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
                            val canSend = draftText.isNotBlank()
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

    if (showModelMenu) {
        ModelPickerBottomSheet(
            readyProviders = readyProviders,
            unconfiguredProviders = unconfiguredProviders,
            selectedProviderId = selectedProvider?.id.orEmpty(),
            selectedModelId = selectedModel,
            providerTestStatuses = providerTestStatuses,
            isDark = isDark,
            onDismiss = { showModelMenu = false },
            onSelectModel = { pId, mId ->
                onSelectModel(pId, mId)
                showModelMenu = false
            },
            onRefreshProvider = onRefreshProviderModels,
            onOpenSettings = {
                showModelMenu = false
                onOpenSettings()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelPickerBottomSheet(
    readyProviders: List<ProviderConfigEntity>,
    unconfiguredProviders: List<ProviderConfigEntity>,
    selectedProviderId: String,
    selectedModelId: String,
    providerTestStatuses: Map<String, TestStatus>,
    isDark: Boolean,
    onDismiss: () -> Unit,
    onSelectModel: (String, String) -> Unit,
    onRefreshProvider: (ProviderConfigEntity) -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val cardBg = if (isDark) Color(0xFF141B26) else Color(0xFFF1F5F9)
    val cardBorder = if (isDark) Color(0xFF253245) else Color(0xFFD5DFEB)
    val mutedText = if (isDark) Color(0xFF8C97A8) else Color(0xFF64748B)

    val filteredReady = remember(readyProviders, query) {
        val q = query.trim()
        if (q.isEmpty()) readyProviders
        else readyProviders.mapNotNull { p ->
            val matchedModels = p.models.filter { it.contains(q, true) || p.name.contains(q, true) }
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

            // Search Bar for live model lists
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(strings.selectModel, style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("model_sheet_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                                            Text(
                                                text = if (provider.providerType == "ollama") strings.providerReadyOffline else strings.providerKeySaved,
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
                                            horizontalArrangement = Arrangement.SpaceBetween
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
}

@Composable
private fun ChatBubbleMinimal(
    message: MessageEntity,
    isDark: Boolean,
    isStreamingThis: Boolean,
    onRunCodeInLinux: (String, String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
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
                        text = strings.thinking,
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
    }
}
