package com.example.ui.screens

import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.LinuxLogEntity
import com.example.data.local.OmniPrefs
import com.example.data.remote.LinuxWorkspaceEngine
import com.example.data.remote.VirtualFile
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald

@Composable
fun LinuxWorkspaceScreen(
    prefs: OmniPrefs,
    logs: List<LinuxLogEntity>,
    files: List<VirtualFile>,
    previewHtml: String?,
    isRunning: Boolean,
    initialTab: Int = 0,
    getRemoteToken: () -> String,
    onSetMode: (String) -> Unit,
    onRunCommand: (String) -> Unit,
    onClearLogs: () -> Unit,
    onSaveRemoteConfig: (String, String?) -> Unit,
    onPreviewFile: (String) -> Unit,
    onSaveFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit = {},
    onSetDesktopInstalled: (Boolean) -> Unit,
    requestedBrowserUrl: String? = null,
    onConsumeBrowserUrl: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenDrawer: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isThai = LocalAppLanguage.current == AppLanguage.TH
    // If Desktop Mode is already installed, default straight to full-screen computer desktop!
    var selectedTab by remember(initialTab, prefs.desktopInstalled) {
        mutableIntStateOf(if (prefs.desktopInstalled && initialTab == 0) 3 else initialTab)
    }
    var activeBrowserUrl by remember { mutableStateOf<String?>(null) }
    var commandInput by remember { mutableStateOf("") }
    var showRemoteDialog by remember { mutableStateOf(false) }
    var inspectingFile by remember { mutableStateOf<VirtualFile?>(null) }
    val isRemote = prefs.linuxMode == "remote"

    LaunchedEffect(requestedBrowserUrl) {
        if (!requestedBrowserUrl.isNullOrBlank()) {
            activeBrowserUrl = requestedBrowserUrl
            if (selectedTab != 3) {
                selectedTab = 4
            }
        }
    }

    // FULL-SCREEN WINDOWS-STYLE LINUX DESKTOP (no bulky phone headers/tabs!)
    if (selectedTab == 3 && prefs.desktopInstalled) {
        Box(modifier = Modifier.fillMaxSize()) {
            LinuxDesktopEnvironment(
                logs = logs,
                files = files,
                previewHtml = previewHtml,
                isRunningCmd = isRunning,
                isRemoteMode = isRemote,
                requestedBrowserUrl = activeBrowserUrl,
                onConsumeBrowserUrl = {
                    activeBrowserUrl = null
                    onConsumeBrowserUrl()
                },
                onRunCommand = onRunCommand,
                onSaveFile = onSaveFile,
                onPreviewHtml = onPreviewFile,
                onToggleMode = { onSetMode(if (isRemote) "local" else "remote") },
                onConfigureRemote = { showRemoteDialog = true },
                onOpenMintPage = { onOpenExternalUrl(LinuxWorkspaceEngine.LINUX_MINT_EDITION_URL) },
                onOpenExternalUrl = onOpenExternalUrl,
                onOpenDrawer = onOpenDrawer,
                onExitToTerminal = { selectedTab = 0 },
                onUninstallDesktop = {
                    onSetDesktopInstalled(false)
                    selectedTab = 0
                }
            )
        }
    } else {
        // Sleek Monitor-Framed Terminal / Files / Preview / Desktop Installer
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070A0F))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Top Bar inside Monitor Frame (no duplicate title or giant notice box)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF141B25),
                        border = BorderStroke(1.dp, Color(0xFF253244)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(onClick = onOpenDrawer) {
                            Icon(
                                Icons.Outlined.Menu,
                                contentDescription = strings.openMenu,
                                tint = Color(0xFFE6EDF3),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    MonitorTabPill(
                        label = strings.tabTerminal,
                        icon = Icons.Outlined.Terminal,
                        selected = selectedTab == 0,
                        accent = TerminalEmerald,
                        testTag = "linux_tab_terminal",
                        onClick = { selectedTab = 0 }
                    )
                    MonitorTabPill(
                        label = "${strings.tabFiles} (${files.size})",
                        icon = Icons.Outlined.Description,
                        selected = selectedTab == 1,
                        accent = AmberWarning,
                        testTag = "linux_tab_files",
                        onClick = { selectedTab = 1 }
                    )
                    MonitorTabPill(
                        label = strings.tabPreview,
                        icon = Icons.Outlined.Web,
                        selected = selectedTab == 2,
                        accent = SkyCyan,
                        testTag = "linux_tab_preview",
                        onClick = { selectedTab = 2 }
                    )
                    MonitorTabPill(
                        label = if (isThai) "เว็บ" else "Browser",
                        icon = Icons.Outlined.Public,
                        selected = selectedTab == 4,
                        accent = TerminalEmerald,
                        testTag = "linux_tab_browser",
                        onClick = { selectedTab = 4 }
                    )
                    MonitorTabPill(
                        label = strings.desktopTab,
                        icon = Icons.Outlined.DesktopWindows,
                        selected = selectedTab == 3,
                        accent = Color(0xFFA78BFA),
                        testTag = "linux_tab_desktop",
                        onClick = { selectedTab = 3 }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // Realistic Computer Terminal Window
                    val listState = rememberLazyListState()
                    LaunchedEffect(logs.size) {
                        if (logs.isNotEmpty()) {
                            if (logs.size > 20) listState.scrollToItem(logs.lastIndex)
                            else listState.animateScrollToItem(logs.lastIndex)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0A0F16),
                        border = BorderStroke(1.dp, Color(0xFF243244)),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Window Title Bar (looks like a PC terminal window!)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF121A24))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFF5F57)))
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFEBC2E)))
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(0xFF28C840)))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isRemote) "remote@linux:/workspace — bash" else "user@aetherdeck:/workspace — bash",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF9FB0C3),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = onClearLogs
                                ) {
                                    Icon(
                                        Icons.Outlined.ClearAll,
                                        contentDescription = strings.clearTerminal,
                                        tint = Color(0xFF8B9BB0),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            // Terminal Screen Output
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            ) {
                                item(key = "welcome_banner") {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "AetherOS GNU/Linux 24.04 LTS (${if (isRemote) "Remote API" else "Local Sandbox"})",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SkyCyan
                                        )
                                        Text(
                                            text = strings.terminalWelcome,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TerminalEmerald
                                        )
                                    }
                                }
                                items(logs, key = { it.id }) { log ->
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            text = "user@aetherdeck:~$ ${log.command}",
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TerminalEmerald
                                        )
                                        Text(
                                            text = log.output,
                                            fontFamily = JetBrainsMonoFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (log.isError) RoseError else Color(0xFFE6EDF3)
                                        )
                                    }
                                }
                            }

                            // Quick Commands inside Terminal bottom strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E141C))
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AssistChip(onClick = { onRunCommand("ls -la") }, label = { Text(strings.quickCmdLs, style = MaterialTheme.typography.labelSmall) })
                                AssistChip(onClick = { onRunCommand("find .") }, label = { Text(strings.quickCmdTree, style = MaterialTheme.typography.labelSmall) })
                                AssistChip(onClick = { onRunCommand("uname -a") }, label = { Text(strings.quickCmdUname, style = MaterialTheme.typography.labelSmall) })
                                AssistChip(
                                    onClick = {
                                        onRunCommand("demo")
                                        selectedTab = 2
                                    },
                                    label = { Text(strings.quickCmdDemoHtml, style = MaterialTheme.typography.labelSmall) }
                                )
                                AssistChip(
                                    onClick = { selectedTab = 4 },
                                    label = { Text(if (isThai) "เปิดเบราว์เซอร์" else "browser", style = MaterialTheme.typography.labelSmall) }
                                )
                                AssistChip(
                                    onClick = { onRunCommand("search Linux Mint") },
                                    label = { Text("search", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    // Command Input Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commandInput,
                            onValueChange = { commandInput = it },
                            placeholder = { Text(strings.commandHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("linux_command_input")
                        )
                        FilledIconButton(
                            onClick = {
                                val cmd = commandInput
                                commandInput = ""
                                onRunCommand(cmd)
                            },
                            enabled = commandInput.isNotBlank() && !isRunning,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("linux_run_button")
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.runCommand)
                            }
                        }
                    }
                }

                1 -> {
                    if (files.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(strings.emptyFiles, color = Color(0xFF9FB0C3))
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(files, key = { it.path }) { file ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF101722)),
                                    border = BorderStroke(1.dp, Color(0xFF243244)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { inspectingFile = file }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            if (file.isPreviewableHtml) Icons.Outlined.Web else Icons.Outlined.Description,
                                            contentDescription = file.name,
                                            tint = if (file.isPreviewableHtml) TerminalEmerald else SkyCyan
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(file.name, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                            Text(
                                                "${file.path} • ${file.content.length} B",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF8B9BB0)
                                            )
                                        }
                                        if (file.isPreviewableHtml) {
                                            TextButton(onClick = {
                                                onPreviewFile(file.content)
                                                selectedTab = 2
                                            }) {
                                                Text(strings.tabPreview)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteFile(file.path) }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = strings.delete,
                                                tint = RoseError,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (previewHtml.isNullOrBlank()) {
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(strings.emptyPreview, color = Color(0xFF9FB0C3))
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { onRunCommand("demo") }) {
                                Text(strings.runPreviewSample)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFF243244)),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            SandboxedHtmlPreview(html = previewHtml, modifier = Modifier.fillMaxSize())
                        }
                    }
                }

                3 -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        DesktopInstallCard(
                            onInstalled = { onSetDesktopInstalled(true) },
                            onOpenMintPage = { onOpenExternalUrl(LinuxWorkspaceEngine.LINUX_MINT_EDITION_URL) },
                            onConfigureRemote = { showRemoteDialog = true }
                        )
                    }
                }

                4 -> {
                    InAppLinuxBrowser(
                        initialUrl = activeBrowserUrl,
                        onSavePageToWorkspace = onSaveFile,
                        onOpenExternalUrl = onOpenExternalUrl,
                        onUrlConsumed = {
                            activeBrowserUrl = null
                            onConsumeBrowserUrl()
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showRemoteDialog) {
        var url by remember { mutableStateOf(prefs.remoteLinuxUrl) }
        var token by remember { mutableStateOf(getRemoteToken()) }
        AlertDialog(
            onDismissRequest = { showRemoteDialog = false },
            title = { Text(strings.configureRemote) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(strings.remoteUrlLabel) },
                        supportingText = { Text(strings.remoteUrlHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text(strings.remoteTokenLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveRemoteConfig(url, token)
                    if (url.isNotBlank()) onSetMode("remote")
                    showRemoteDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showRemoteDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    inspectingFile?.let { file ->
        AlertDialog(
            onDismissRequest = { inspectingFile = null },
            title = { Text(file.name) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF070A0E))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = file.content.ifEmpty { "(empty)" },
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE6EDF3)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingFile = null }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun MonitorTabPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else Color(0xFF121A24),
        border = BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.6f) else Color(0xFF243244)),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else Color(0xFF8B9BB0),
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (selected) Color.White else Color(0xFF9FB0C3),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SandboxedHtmlPreview(html: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.domStorageEnabled = false
                settings.loadsImagesAutomatically = false
                settings.cacheMode = WebSettings.LOAD_NO_CACHE
                setBackgroundColor(android.graphics.Color.parseColor("#0B0F14"))
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        return true // Block external navigation from untrusted HTML previews
                    }
                }
            }
        },
        update = { webView ->
            if (webView.tag != html) {
                webView.tag = html
                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.destroy()
        }
    )
}
