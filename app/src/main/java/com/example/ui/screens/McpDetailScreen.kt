package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.local.McpServerEntity
import com.example.data.local.SkillEntity
import com.example.data.remote.McpClient
import com.example.data.remote.McpTool
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.viewmodel.TestStatus
import kotlinx.coroutines.launch

@Composable
fun McpDetailScreen(
    server: McpServerEntity,
    skills: List<SkillEntity>,
    status: TestStatus,
    hasToken: Boolean,
    initialToken: String,
    onBack: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDiscoverTools: () -> Unit,
    onSaveTokenAndConnect: (String) -> Unit,
    onSaveEndpoint: (String, String, String, String, String?) -> Unit,
    onCallTool: suspend (McpServerEntity, String, String) -> Result<String>,
    onDelete: () -> Unit,
    onOpenUrl: (String) -> Unit,
    initialTab: Int = 0
) {
    BackHandler(onBack = onBack)

    val strings = LocalAppStrings.current
    val isThai = LocalAppLanguage.current == AppLanguage.TH
    val scope = rememberCoroutineScope()

    var selectedTab by remember(server.id, initialTab) { mutableIntStateOf(initialTab) } // 0=Overview, 1=Accounts, 2=Skills, 3=Permissions
    var showOverflowMenu by remember { mutableStateOf(false) }
    var commandsExpanded by remember { mutableStateOf(true) }
    var testingTool by remember { mutableStateOf<McpTool?>(null) }
    var toolArgsInput by remember { mutableStateOf("{}") }
    var toolRunOutput by remember { mutableStateOf<String?>(null) }
    var toolRunError by remember { mutableStateOf(false) }
    var isRunningTool by remember { mutableStateOf(false) }

    var tokenDraft by remember(server.id, initialToken) { mutableStateOf(initialToken) }
    var showToken by remember { mutableStateOf(false) }
    var endpointDraft by remember(server.id, server.endpointUrl) { mutableStateOf(server.endpointUrl) }

    val tools = remember(server.discoveredToolsJson) {
        McpClient.decodeToolsJson(server.discoveredToolsJson)
    }
    val slug = remember(server.name, server.presetType) {
        McpClient.commandSlug(server.name, server.presetType)
    }
    val tokenPageUrl = remember(server.presetType, server.endpointUrl, status) {
        (status as? TestStatus.AuthRequired)?.authUrl
            ?: McpClient.fallbackConnectUrl(server.presetType, server.endpointUrl)
    }
    val relatedSkills = remember(skills, slug, server.name, server.presetType) {
        skills.filter { s ->
            val hay = "${s.name} ${s.description} ${s.tagsCsv} ${s.systemInstructions}".lowercase()
            slug in hay || server.presetType.lowercase().takeIf { it != "custom" }?.let { it in hay } == true
        }
    }

    val isCustom = server.presetType == "custom" ||
        (!server.id.startsWith("mcp_github") && !server.id.startsWith("mcp_supabase") && !server.id.startsWith("mcp_vercel"))
    val isConnected = status is TestStatus.Success || server.status == "connected"
    val isAuthRequired = status is TestStatus.AuthRequired || server.status == "auth_required"
    val isError = status is TestStatus.Error || server.status == "error"

    val icon = when (server.presetType) {
        "github" -> Icons.Outlined.Code
        "supabase" -> Icons.Outlined.Storage
        "vercel" -> Icons.Outlined.Cloud
        else -> Icons.Outlined.Hub
    }

    val statusPillLabel = when {
        status is TestStatus.Testing -> strings.testing
        isConnected -> if (isThai) "✓ เชื่อมต่อแล้ว" else "✓ Connected"
        isAuthRequired -> if (isThai) "ต้องใส่ Key" else "Auth needed"
        isError -> strings.error
        server.isEnabled -> if (isThai) "✓ เพิ่มแล้ว" else "✓ Added"
        else -> if (isThai) "ปิดอยู่" else "Disabled"
    }
    val statusPillColor = when {
        isConnected -> TerminalEmerald
        isAuthRequired -> SkyCyan
        isError -> RoseError
        server.isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> AmberWarning
    }

    val tabs = remember(isThai) {
        if (isThai) listOf("ภาพรวม", "บัญชี / Key", "เครื่องมือ", "สิทธิ์")
        else listOf("Overview", "Accounts", "Skills", "Permissions")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header row matching screenshot: Back + Big Icon + Name + "Added" pill + overflow menu
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("mcp_detail_back")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = strings.close
                            )
                        }

                        val headerCatalogMatch = remember(server.presetType, server.name, server.endpointUrl) {
                            com.example.data.remote.McpCatalog.findMatch(server.presetType, server.name, server.endpointUrl)
                        }
                        if (headerCatalogMatch != null) {
                            McpCatalogMonogramIcon(
                                monogram = headerCatalogMatch.monogram,
                                accentHex = headerCatalogMatch.accentHex,
                                sizeDp = 46,
                                presetType = headerCatalogMatch.presetType,
                                category = headerCatalogMatch.category,
                                name = headerCatalogMatch.name
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = server.name,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = server.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusPillColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, statusPillColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = statusPillLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (isConnected || isAuthRequired || isError) statusPillColor else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("mcp_detail_menu")
                            ) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (server.isEnabled) strings.disabled else strings.enabled) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleEnabled()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.syncTools) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onDiscoverTools()
                                    }
                                )
                                if (isCustom) {
                                    DropdownMenuItem(
                                        text = { Text(strings.delete, color = RoseError) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onDelete()
                                            onBack()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (server.description.isNotBlank()) {
                        Text(
                            text = server.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Pill Tabs matching screenshot: Overview | Accounts | Skills | Permissions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            val active = selectedTab == idx
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedTab = idx }
                                    .testTag("mcp_detail_tab_$idx")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (active) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 0: OVERVIEW (matching screenshot layout)
            if (selectedTab == 0) {
                item(key = "overview_commands") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { commandsExpanded = !commandsExpanded }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isThai) "คำสั่ง (Commands)" else "Commands",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Icon(
                                imageVector = if (commandsExpanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = commandsExpanded) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "/$slug",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = server.description.ifBlank {
                                        if (isThai) "เรียกใช้เครื่องมือของ ${server.name} ในแชท"
                                        else "Use ${server.name} MCP tools directly in chat"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                item(key = "overview_version_and_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Version",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = BuildConfig.VERSION_NAME,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = server.endpointUrl,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onDiscoverTools,
                                enabled = status !is TestStatus.Testing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("mcp_detail_sync_btn")
                            ) {
                                if (status is TestStatus.Testing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (isConnected) strings.syncTools else strings.mcpConnectButton)
                            }
                            OutlinedButton(
                                onClick = { selectedTab = 1 },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("mcp_detail_go_accounts")
                            ) {
                                Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (hasToken) (if (isThai) "แก้ Key" else "Edit Key") else (if (isThai) "ใส่ Key" else "Add Key"))
                            }
                        }

                        if (status is TestStatus.Error) {
                            Text(
                                text = "⚠️ ${status.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoseError
                            )
                        } else if (status is TestStatus.AuthRequired) {
                            Text(
                                text = if (isThai) "ℹ️ ต้องใส่ Token ในแท็บ \"บัญชี / Key\" ก่อนเชื่อมต่อ (${status.message})"
                                else "ℹ️ Add an access token in the Accounts tab to connect (${status.message})",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkyCyan
                            )
                        }
                    }
                }
            }

            // TAB 1: ACCOUNTS (Key / Token entry moved here for every MCP server!)
            if (selectedTab == 1) {
                item(key = "accounts_tab") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = if (hasToken) TerminalEmerald else SkyCyan
                                )
                                Column {
                                    Text(
                                        text = if (isThai) "Token / API Key สำหรับ ${server.name}" else "${server.name} Token / API Key",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = if (hasToken) {
                                            if (isThai) "บันทึกไว้ใน Android Keystore แล้ว" else "Encrypted in Android Keystore"
                                        } else {
                                            if (isThai) "ยังไม่ได้ตั้งค่า Key" else "No token saved yet"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hasToken) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = tokenDraft,
                                onValueChange = { tokenDraft = it },
                                label = { Text(strings.mcpTokenLabel) },
                                placeholder = { Text("ghp_... / sbp_... / vcp_...") },
                                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showToken = !showToken }) {
                                        Icon(
                                            if (showToken) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (showToken) strings.hideKey else strings.showKey
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mcp_detail_token_input")
                            )

                            if (!tokenPageUrl.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { onOpenUrl(tokenPageUrl) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mcp_detail_open_token_page")
                                ) {
                                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.mcpOpenConnectPage)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onSaveTokenAndConnect(tokenDraft) },
                                    enabled = status !is TestStatus.Testing,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mcp_detail_save_connect")
                                ) {
                                    if (status is TestStatus.Testing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (isThai) "บันทึก & เชื่อมต่อ" else "Save & Connect")
                                }
                                if (hasToken) {
                                    OutlinedButton(
                                        onClick = {
                                            tokenDraft = ""
                                            onSaveTokenAndConnect("")
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("mcp_detail_clear_token")
                                    ) {
                                        Text(if (isThai) "ลบ Key" else "Remove", color = RoseError)
                                    }
                                }
                            }

                            when (status) {
                                is TestStatus.Success -> Text(
                                    text = "✓ ${if (isThai) "เชื่อมต่อสำเร็จ" else "Connected"} • ${status.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TerminalEmerald
                                )
                                is TestStatus.AuthRequired -> Text(
                                    text = "⚠️ ${status.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkyCyan
                                )
                                is TestStatus.Error -> Text(
                                    text = "✗ ${status.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RoseError
                                )
                                else -> Unit
                            }
                        }
                    }
                }
            }

            // TAB 2: SKILLS & DISCOVERED MCP TOOLS (with real Test Run!)
            if (selectedTab == 2) {
                item(key = "tools_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.discoveredTools} (${tools.size})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        TextButton(
                            onClick = onDiscoverTools,
                            enabled = status !is TestStatus.Testing
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.syncTools)
                        }
                    }
                }

                if (tools.isEmpty()) {
                    item(key = "no_tools") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (isThai) "ยังไม่มีรายการ Tools — กรุณาใส่ Token และกดเชื่อมต่อ"
                                    else "No tools discovered yet. Add a token and connect first.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = { selectedTab = 1 }) {
                                    Text(if (isThai) "ไปหน้าใส่ Key" else "Open Accounts")
                                }
                            }
                        }
                    }
                } else {
                    items(tools, key = { "tool_${it.name}" }) { tool ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = tool.name,
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = SkyCyan
                                    )
                                    if (tool.description.isNotBlank()) {
                                        Text(
                                            text = tool.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        testingTool = tool
                                        toolArgsInput = "{}"
                                        toolRunOutput = null
                                        toolRunError = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("mcp_run_tool_${tool.name}")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isThai) "ทดสอบ" else "Run", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                if (relatedSkills.isNotEmpty()) {
                    item(key = "related_skills_header") {
                        Text(
                            text = if (isThai) "สกิลที่เกี่ยวข้อง (${relatedSkills.size})" else "Related Skills (${relatedSkills.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(relatedSkills, key = { "rel_skill_${it.id}" }) { sk ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.AutoAwesome, null, tint = TerminalEmerald, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sk.name, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "/${McpClient.skillCommandSlug(sk.name)}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TerminalEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 3: PERMISSIONS & ENDPOINT
            if (selectedTab == 3) {
                item(key = "permissions_tab") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isThai) "อนุญาตให้ AI ใช้งาน MCP นี้" else "Allow AI to use this MCP",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = if (isThai) "เมื่อเปิดใช้งาน AI จะเรียกดูรายการ Tools และสั่ง tools/call ได้จริง"
                                        else "AI can discover and invoke connected tools when enabled.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = server.isEnabled,
                                    onCheckedChange = { onToggleEnabled() },
                                    modifier = Modifier.testTag("mcp_detail_enable_switch")
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = endpointDraft,
                                    onValueChange = { endpointDraft = it },
                                    label = { Text(strings.mcpEndpointLabel) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onSaveEndpoint(
                                            server.name,
                                            server.presetType,
                                            endpointDraft.trim(),
                                            server.description,
                                            null
                                        )
                                    },
                                    enabled = McpClient.isSafeWebUrl(endpointDraft),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.save)
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = TerminalEmerald.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Outlined.Lock, null, tint = TerminalEmerald, modifier = Modifier.size(18.dp))
                                Text(
                                    text = strings.mcpSecurityNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isCustom) {
                            OutlinedButton(
                                onClick = {
                                    onDelete()
                                    onBack()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, null, tint = RoseError, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.delete, color = RoseError)
                            }
                        }
                    }
                }
            }
        }
    }

    // Live MCP tool test-run dialog
    testingTool?.let { tool ->
        AlertDialog(
            onDismissRequest = { if (!isRunningTool) testingTool = null },
            title = {
                Text(
                    text = tool.name,
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (tool.description.isNotBlank()) {
                        Text(
                            text = tool.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = toolArgsInput,
                        onValueChange = { toolArgsInput = it },
                        label = { Text(if (isThai) "Arguments (JSON)" else "Arguments (JSON)") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        minLines = 2,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (toolRunOutput != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = toolRunOutput.orEmpty(),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (toolRunError) RoseError else TerminalEmerald,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            isRunningTool = true
                            val res = onCallTool(server, tool.name, toolArgsInput)
                            res.fold(
                                onSuccess = {
                                    toolRunError = false
                                    toolRunOutput = it.take(4000)
                                },
                                onFailure = {
                                    toolRunError = true
                                    toolRunOutput = it.localizedMessage ?: "Tool call failed"
                                }
                            )
                            isRunningTool = false
                        }
                    },
                    enabled = !isRunningTool
                ) {
                    if (isRunningTool) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(if (isThai) "รันคำสั่ง" else "Execute")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { testingTool = null },
                    enabled = !isRunningTool
                ) {
                    Text(strings.close)
                }
            }
        )
    }
}
