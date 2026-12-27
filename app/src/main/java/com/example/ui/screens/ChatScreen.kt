package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.google.firebase.auth.FirebaseUser
import java.util.Calendar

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
    draftState: TextFieldState,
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

    val selectedProvider = providers.firstOrNull { it.id == prefs.selectedProviderId } ?: providers.firstOrNull()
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
                        BasicTextField(
                            state = draftState,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = primaryText),
                            cursorBrush = SolidColor(SkyCyan),
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 5),
                            decorator = { innerTextField ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                        .heightIn(min = 36.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (draftState.text.isEmpty()) {
                                        Text(
                                            text = if (!isOnline && !isLocalProvider) strings.offlineChatHint else strings.describeTaskHint,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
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
                                                draftState.setTextAndPlaceCursorAtEnd(strings.promptSuggest1)
                                                showPlusMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.promptSuggest2, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null) },
                                            onClick = {
                                                draftState.setTextAndPlaceCursorAtEnd(strings.promptSuggest2)
                                                showPlusMenu = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.promptSuggest3, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                                            onClick = {
                                                draftState.setTextAndPlaceCursorAtEnd(strings.promptSuggest3)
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
                                            Text(
                                                text = if (isLocalProvider) "LAN" else if (hasActiveKey) strings.keyReadyLabel else "KEY",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isLocalProvider || hasActiveKey) TerminalEmerald else AmberWarning
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showModelMenu,
                                        onDismissRequest = { showModelMenu = false },
                                        modifier = Modifier.widthIn(min = 240.dp, max = 320.dp)
                                    ) {
                                        providers.forEach { provider ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = provider.name,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                onClick = {},
                                                enabled = false
                                            )
                                            provider.models.forEach { model ->
                                                DropdownMenuItem(
                                                    text = { Text(model, style = MaterialTheme.typography.labelMedium) },
                                                    onClick = {
                                                        onSelectModel(provider.id, model)
                                                        showModelMenu = false
                                                    }
                                                )
                                            }
                                            HorizontalDivider()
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
                            val canSend by remember(draftState) {
                                derivedStateOf { draftState.text.isNotBlank() }
                            }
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
                                            onSendMessage(draftState.text.toString())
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
