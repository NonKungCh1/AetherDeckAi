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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DesktopWindows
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.local.LinuxLogEntity
import com.example.data.local.OmniPrefs
import com.example.data.remote.VirtualFile
import com.example.i18n.LocalAppStrings
import com.example.ui.components.HeroBannerImage
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseError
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
    onSetDesktopInstalled: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var commandInput by remember { mutableStateOf("") }
    var showRemoteDialog by remember { mutableStateOf(false) }
    var inspectingFile by remember { mutableStateOf<VirtualFile?>(null) }
    val isRemote = prefs.linuxMode == "remote"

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
                Text(strings.linuxTitle, style = MaterialTheme.typography.headlineMedium)
                Text(
                    strings.linuxSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { showRemoteDialog = true },
                modifier = Modifier.testTag("linux_config_button")
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = strings.configureRemote)
            }
        }

        Spacer(Modifier.height(8.dp))
        // Dual Mode Selector + Status Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !isRemote,
                onClick = { onSetMode("local") },
                label = { Text(strings.modeLocalSandbox) },
                modifier = Modifier.testTag("linux_mode_local")
            )
            FilterChip(
                selected = isRemote,
                onClick = { onSetMode("remote") },
                label = { Text(strings.modeRemoteLinux) },
                modifier = Modifier.testTag("linux_mode_remote")
            )
            StatusPill(
                text = if (isRemote) strings.badgeLiveRemote else strings.badgeLocalSandbox,
                dotColor = if (isRemote) TerminalEmerald else AmberWarning
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = (if (isRemote) TerminalEmerald else AmberWarning).copy(alpha = 0.1f),
            border = BorderStroke(1.dp, (if (isRemote) TerminalEmerald else AmberWarning).copy(alpha = 0.3f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Text(
                text = if (isRemote && prefs.remoteLinuxUrl.isNotBlank())
                    "${strings.remoteNotice} (${prefs.remoteLinuxUrl})"
                else strings.localSandboxNotice,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }

        // Workspace Sub-Tabs
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.tabTerminal) },
                icon = { Icon(Icons.Outlined.Terminal, null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("linux_tab_terminal")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${strings.tabFiles} (${files.size})") },
                icon = { Icon(Icons.Outlined.Description, null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("linux_tab_files")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(strings.tabPreview, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                icon = { Icon(Icons.Outlined.Web, null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("linux_tab_preview")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(strings.desktopTab, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                icon = { Icon(Icons.Outlined.DesktopWindows, null, Modifier.size(18.dp)) },
                modifier = Modifier.testTag("linux_tab_desktop")
            )
        }

        Spacer(Modifier.height(8.dp))

        when (selectedTab) {
            0 -> {
                // Terminal Tab
                val listState = rememberLazyListState()
                LaunchedEffect(logs.size) {
                    if (logs.isNotEmpty()) listState.animateScrollToItem(logs.lastIndex)
                }

                // Quick commands
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(onClick = { onRunCommand("ls -la") }, label = { Text(strings.quickCmdLs, style = MaterialTheme.typography.labelMedium) })
                    AssistChip(onClick = { onRunCommand("find .") }, label = { Text(strings.quickCmdTree, style = MaterialTheme.typography.labelMedium) })
                    AssistChip(onClick = { onRunCommand("uname -a") }, label = { Text(strings.quickCmdUname, style = MaterialTheme.typography.labelMedium) })
                    AssistChip(onClick = {
                        onRunCommand("demo")
                        selectedTab = 2
                    }, label = { Text(strings.quickCmdDemoHtml, style = MaterialTheme.typography.labelMedium) })
                    IconButton(onClick = onClearLogs) {
                        Icon(Icons.Outlined.ClearAll, contentDescription = strings.clearTerminal)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF070A0E),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (logs.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            HeroBannerImage(
                                drawableRes = R.drawable.img_empty_sandbox,
                                contentDescription = strings.linuxTitle,
                                aspectRatio = 16f / 9f,
                                modifier = Modifier.clip(RoundedCornerShape(12.dp))
                            )
                            Text(
                                text = strings.terminalWelcome,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = TerminalEmerald
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(logs, key = { it.id }) { log ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "$ ${log.command}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelMedium,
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
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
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
                // Files Tab
                if (files.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(strings.emptyFiles, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(files, key = { it.path }) { file ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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
                                        tint = if (file.isPreviewableHtml) TerminalEmerald else MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${file.path} • ${file.content.length} B",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Sandboxed Live HTML Preview Tab
                if (previewHtml.isNullOrBlank()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(strings.emptyPreview, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { onRunCommand("demo") }) {
                            Text(strings.runPreviewSample)
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        SandboxedHtmlPreview(html = previewHtml, modifier = Modifier.fillMaxSize())
                    }
                }
            }

            3 -> {
                // Optional Installable Windows-style Linux Desktop with AI Control
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                ) {
                    if (!prefs.desktopInstalled) {
                        DesktopInstallCard(
                            onInstalled = { onSetDesktopInstalled(true) }
                        )
                    } else {
                        LinuxDesktopEnvironment(
                            logs = logs,
                            files = files,
                            previewHtml = previewHtml,
                            isRunningCmd = isRunning,
                            onRunCommand = onRunCommand,
                            onSaveFile = onSaveFile,
                            onPreviewHtml = onPreviewFile,
                            onExitToTerminal = { selectedTab = 0 },
                            onUninstallDesktop = {
                                onSetDesktopInstalled(false)
                                selectedTab = 0
                            }
                        )
                    }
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
