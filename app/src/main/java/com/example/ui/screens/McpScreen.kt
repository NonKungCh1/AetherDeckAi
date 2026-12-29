package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.McpServerEntity
import com.example.data.remote.McpClient
import com.example.i18n.LocalAppStrings
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.viewmodel.TestStatus

import androidx.compose.material.icons.outlined.ChevronRight
import com.example.data.local.SkillEntity

@Composable
fun McpScreen(
    servers: List<McpServerEntity>,
    skills: List<SkillEntity> = emptyList(),
    testStatuses: Map<String, TestStatus>,
    hasToken: (String) -> Boolean,
    getToken: (String) -> String,
    onToggleEnabled: (McpServerEntity) -> Unit,
    onDiscoverTools: (McpServerEntity) -> Unit,
    onSaveServer: (String?, String, String, String, String, String?) -> Unit,
    onSaveTokenAndConnect: (McpServerEntity, String) -> Unit = { _, _ -> },
    onCallTool: suspend (McpServerEntity, String, String) -> Result<String> = { _, _, _ -> Result.failure(IllegalStateException("Not wired")) },
    onDeleteServer: (String) -> Unit,
    onOpenUrl: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var selectedServerId by remember { mutableStateOf<String?>(null) }
    var editingServer by remember { mutableStateOf<McpServerEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val selectedServer = remember(servers, selectedServerId) {
        selectedServerId?.let { id -> servers.firstOrNull { it.id == id } }
    }
    if (selectedServer != null) {
        McpDetailScreen(
            server = selectedServer,
            skills = skills,
            status = testStatuses[selectedServer.id] ?: TestStatus.Idle,
            hasToken = hasToken(selectedServer.id),
            initialToken = getToken(selectedServer.id),
            onBack = { selectedServerId = null },
            onToggleEnabled = { onToggleEnabled(selectedServer) },
            onDiscoverTools = { onDiscoverTools(selectedServer) },
            onSaveTokenAndConnect = { tok -> onSaveTokenAndConnect(selectedServer, tok) },
            onSaveEndpoint = { name, preset, url, desc, tok ->
                onSaveServer(selectedServer.id, name, preset, url, desc, tok)
            },
            onCallTool = onCallTool,
            onDelete = { onDeleteServer(selectedServer.id) },
            onOpenUrl = onOpenUrl
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(strings.mcpTitle, style = MaterialTheme.typography.headlineMedium)
                Text(
                    strings.mcpSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = {
                    editingServer = null
                    showAddDialog = true
                },
                modifier = Modifier.testTag("add_mcp_button")
            ) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.add)
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Lock, null, tint = TerminalEmerald, modifier = Modifier.size(16.dp))
                Text(
                    strings.mcpSecurityNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(servers, key = { it.id }) { server ->
                McpServerCard(
                    server = server,
                    status = testStatuses[server.id] ?: TestStatus.Idle,
                    onClick = { selectedServerId = server.id }
                )
            }
        }
    }

    if (showAddDialog) {
        McpEditorDialog(
            initial = editingServer,
            initialToken = editingServer?.let { getToken(it.id) }.orEmpty(),
            onDismiss = { showAddDialog = false },
            onSave = { name, preset, url, desc, token ->
                onSaveServer(editingServer?.id, name, preset, url, desc, token)
                showAddDialog = false
            },
            onOpenUrl = onOpenUrl
        )
    }
}

@Composable
internal fun McpServerCard(
    server: McpServerEntity,
    status: TestStatus,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isAuthRequired = status is TestStatus.AuthRequired || server.status == "auth_required"
    val isConnected = status is TestStatus.Success || server.status == "connected"
    val isError = status is TestStatus.Error || server.status == "error"

    val icon = when (server.presetType) {
        "github" -> Icons.Outlined.Code
        "supabase" -> Icons.Outlined.Storage
        "vercel" -> Icons.Outlined.Cloud
        else -> Icons.Outlined.Hub
    }
    val dotColor = when {
        isConnected -> TerminalEmerald
        isAuthRequired -> SkyCyan
        isError -> RoseError
        else -> AmberWarning
    }
    val pillText = when {
        status is TestStatus.Testing -> strings.testing
        isConnected -> strings.connected
        isAuthRequired -> strings.mcpAuthRequired
        isError -> strings.error
        else -> strings.disconnected
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isConnected) TerminalEmerald.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mcp_card_${server.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val catalogMatch = remember(server.presetType, server.name, server.endpointUrl) {
                com.example.data.remote.McpCatalog.findMatch(server.presetType, server.name, server.endpointUrl)
            }
            if (catalogMatch != null) {
                McpCatalogMonogramIcon(
                    monogram = catalogMatch.monogram,
                    accentHex = catalogMatch.accentHex,
                    sizeDp = 44,
                    presetType = catalogMatch.presetType,
                    category = catalogMatch.category,
                    name = catalogMatch.name
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = server.name,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(text = pillText, dotColor = dotColor)
                }
                if (server.description.isNotBlank()) {
                    Text(
                        text = server.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = server.name,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun McpEditorDialog(
    initial: McpServerEntity?,
    initialToken: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
    onOpenUrl: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var preset by remember { mutableStateOf(initial?.presetType ?: "custom") }
    var endpoint by remember { mutableStateOf(initial?.endpointUrl.orEmpty()) }
    var desc by remember { mutableStateOf(initial?.description.orEmpty()) }
    var token by remember { mutableStateOf(initialToken) }
    val presetUrls = remember {
        setOf("github", "supabase", "vercel").mapNotNull { McpClient.presetEndpoint(it) }.toSet()
    }
    val connectUrl = remember(preset, endpoint) {
        McpClient.fallbackConnectUrl(preset, endpoint)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addCustomMcp else strings.editMcp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.mcpNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(strings.mcpPresetLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("github", "supabase", "vercel", "custom").forEach { p ->
                        FilterChip(
                            selected = preset == p,
                            onClick = {
                                preset = p
                                val suggested = McpClient.presetEndpoint(p)
                                if (suggested != null && (endpoint.isBlank() || endpoint in presetUrls)) {
                                    endpoint = suggested
                                }
                                if (p != "custom" && name.isBlank()) {
                                    name = "${p.replaceFirstChar { it.uppercase() }} MCP"
                                }
                            },
                            label = { Text(p.replaceFirstChar { it.uppercase() }, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text(strings.mcpEndpointLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(strings.mcpTokenLabel) },
                    supportingText = { Text(strings.mcpTokenOptionalHint) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!connectUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenUrl(connectUrl) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mcp_dialog_open_connect")
                    ) {
                        Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.mcpOpenConnectPage)
                    }
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(strings.mcpDescLabel) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, preset, endpoint, desc, token) },
                enabled = name.isNotBlank() && endpoint.isNotBlank()
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
