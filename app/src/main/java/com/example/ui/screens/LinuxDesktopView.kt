package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Minimize
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.LinuxLogEntity
import com.example.data.remote.VirtualFile
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.HeroBannerImage
import com.example.ui.components.OmniLogoAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class DesktopAppWindow {
    TERMINAL, FILES, EDITOR, PREVIEW, BROWSER
}

@Composable
fun DesktopInstallCard(
    onInstalled: () -> Unit,
    onOpenMintPage: () -> Unit = {},
    onConfigureRemote: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isThai = LocalAppLanguage.current == AppLanguage.TH

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HeroBannerImage(
                    drawableRes = R.drawable.img_empty_sandbox,
                    contentDescription = strings.desktopInstallTitle,
                    aspectRatio = 16f / 8.5f,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                )
                StatusPill(
                    text = if (isThai) "พื้นที่ทำงานไฟล์จริง (Persistent Workspace)" else "Persistent Local Workspace",
                    dotColor = TerminalEmerald
                )
                Text(
                    text = strings.desktopInstallTitle,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isThai) {
                        "เปิดใช้งานพื้นที่ทำงาน /workspace ที่บันทึกไฟล์จริงลงในเครื่องได้ถาวร ให้ AI อ่านไฟล์ สร้างโค้ด HTML/CSS/JS และเปิดดูตัวอย่างเว็บได้ทันที"
                    } else {
                        "Open the persistent /workspace stored on-device so AI can read files, write HTML/CSS/JS sites, and preview them live."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onInstalled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("install_desktop_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isThai) "เปิดใช้งาน Workspace Desktop" else "Open Workspace Desktop"
                    )
                }
            }
        }

        // Honest Linux Mint (edition.php?id=329) info & Remote Bridge card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0E1713),
            border = BorderStroke(1.dp, TerminalEmerald.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Cloud,
                        contentDescription = "Linux Mint",
                        tint = TerminalEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isThai) "Linux Mint (edition.php?id=329)" else "Linux Mint (edition.php?id=329)",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFFE6EDF3),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = if (isThai) {
                        "หมายเหตุ: ไฟล์ Linux Mint (id=329) เป็นอิมเมจ PC แบบ x86_64 (~2.8 GB) จึงไม่สามารถดาวน์โหลดและบูตติดตั้งอัตโนมัติในแอป Android ได้โดยตรง (และข้อจำกัดความปลอดภัยของระบบไม่รองรับการรัน OS ภายนอก)\n\nแต่คุณสามารถใช้งาน 2 ทางเลือกได้จริง:\n1. ใช้ Workspace ในแอป (บันทึกไฟล์จริง, AI อ่าน/เขียนเว็บ HTML/CSS/JS ได้ทันที)\n2. เชื่อมต่อเครื่องคอม Linux Mint ผ่าน Remote Linux Bridge เพื่อรัน bash/node/python เต็มรูปแบบ"
                    } else {
                        "Note: Linux Mint (id=329) is a ~2.8 GB x86_64 desktop PC ISO, so it cannot auto-download or boot natively inside Android.\n\nUse either real option:\n1. In-app persistent /workspace (AI reads & builds web files directly).\n2. Connect a Linux Mint PC via Remote Linux Bridge for full bash/node/python."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB7C9C0)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenMintPage,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_linux_mint_page_button")
                    ) {
                        Icon(Icons.Outlined.Web, null, Modifier.size(16.dp), tint = TerminalEmerald)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isThai) "เปิดเว็บ Linux Mint" else "Linux Mint Page",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = TerminalEmerald
                        )
                    }
                    Button(
                        onClick = onConfigureRemote,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("connect_remote_mint_button")
                    ) {
                        Icon(Icons.Outlined.Cloud, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isThai) "เชื่อม Remote PC" else "Remote Linux",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LinuxDesktopEnvironment(
    logs: List<LinuxLogEntity>,
    files: List<VirtualFile>,
    previewHtml: String?,
    isRunningCmd: Boolean,
    isRemoteMode: Boolean = false,
    requestedBrowserUrl: String? = null,
    onConsumeBrowserUrl: () -> Unit = {},
    onRunCommand: (String) -> Unit,
    onSaveFile: (String, String) -> Unit,
    onPreviewHtml: (String) -> Unit,
    onToggleMode: () -> Unit = {},
    onConfigureRemote: () -> Unit = {},
    onOpenMintPage: () -> Unit = {},
    onOpenExternalUrl: (String) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onExitToTerminal: () -> Unit,
    onUninstallDesktop: () -> Unit
) {
    val strings = LocalAppStrings.current
    val isThai = LocalAppLanguage.current == AppLanguage.TH
    val scope = rememberCoroutineScope()

    var openWindows by remember { mutableStateOf(listOf(DesktopAppWindow.TERMINAL)) }
    var activeWindow by remember { mutableStateOf(DesktopAppWindow.TERMINAL) }
    var isMaximized by remember { mutableStateOf(false) }
    var showStartMenu by remember { mutableStateOf(false) }
    var showAiBar by remember { mutableStateOf(false) }

    var editingFilePath by remember { mutableStateOf("/workspace/README.md") }
    var editorDraft by remember(files, editingFilePath) {
        mutableStateOf(files.firstOrNull { it.path == editingFilePath }?.content.orEmpty())
    }
    var termInput by remember { mutableStateOf("") }
    var aiTaskInput by remember { mutableStateOf("") }

    // Animated AI Control Cursor state (normalized 0f..1f coordinates)
    var aiActive by remember { mutableStateOf(false) }
    var aiCaption by remember { mutableStateOf("") }
    var cursorTargetX by remember { mutableFloatStateOf(0.5f) }
    var cursorTargetY by remember { mutableFloatStateOf(0.5f) }
    var aiJob by remember { mutableStateOf<Job?>(null) }

    val animCursorX by animateFloatAsState(
        targetValue = cursorTargetX,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "aiCursorX"
    )
    val animCursorY by animateFloatAsState(
        targetValue = cursorTargetY,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "aiCursorY"
    )

    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            clockText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            delay(15000)
        }
    }

    fun openApp(app: DesktopAppWindow) {
        if (!openWindows.contains(app)) openWindows = openWindows + app
        activeWindow = app
        showStartMenu = false
    }

    LaunchedEffect(requestedBrowserUrl) {
        if (!requestedBrowserUrl.isNullOrBlank()) {
            openApp(DesktopAppWindow.BROWSER)
        }
    }

    fun closeApp(app: DesktopAppWindow) {
        openWindows = openWindows.filterNot { it == app }
        if (activeWindow == app) {
            activeWindow = openWindows.lastOrNull() ?: DesktopAppWindow.TERMINAL
        }
    }

    fun stopAiAgent() {
        aiJob?.cancel()
        aiActive = false
        aiCaption = ""
    }

    fun launchAiWorkflow(mode: String, customPrompt: String = "") {
        aiJob?.cancel()
        showStartMenu = false
        showAiBar = false
        aiActive = true
        aiJob = scope.launch {
            try {
                when (mode) {
                    "dashboard" -> {
                        aiCaption = "Moving to Terminal..."
                        cursorTargetX = 0.14f; cursorTargetY = 0.12f
                        delay(700)
                        openApp(DesktopAppWindow.TERMINAL)
                        aiCaption = "Running: demo"
                        cursorTargetX = 0.50f; cursorTargetY = 0.45f
                        delay(650)
                        onRunCommand("demo")
                        delay(800)
                        aiCaption = "Opening Live Preview..."
                        cursorTargetX = 0.14f; cursorTargetY = 0.54f
                        delay(700)
                        openApp(DesktopAppWindow.PREVIEW)
                        aiCaption = "Dashboard ready in Preview!"
                        cursorTargetX = 0.52f; cursorTargetY = 0.38f
                        delay(1100)
                    }
                    "syscheck" -> {
                        aiCaption = "Launching Terminal..."
                        cursorTargetX = 0.14f; cursorTargetY = 0.12f
                        delay(650)
                        openApp(DesktopAppWindow.TERMINAL)
                        aiCaption = "Checking kernel: uname -a"
                        cursorTargetX = 0.42f; cursorTargetY = 0.40f
                        onRunCommand("uname -a")
                        delay(850)
                        aiCaption = "Listing files: ls -la"
                        cursorTargetX = 0.58f; cursorTargetY = 0.52f
                        onRunCommand("ls -la")
                        delay(850)
                        aiCaption = "Opening Files Manager..."
                        cursorTargetX = 0.14f; cursorTargetY = 0.26f
                        delay(650)
                        openApp(DesktopAppWindow.FILES)
                        aiCaption = "System check complete"
                        delay(900)
                    }
                    "readme" -> {
                        aiCaption = "Opening Code Editor..."
                        cursorTargetX = 0.14f; cursorTargetY = 0.40f
                        delay(650)
                        editingFilePath = "/workspace/README.md"
                        openApp(DesktopAppWindow.EDITOR)
                        aiCaption = "Updating README.md via AI..."
                        cursorTargetX = 0.55f; cursorTargetY = 0.48f
                        delay(750)
                        val updated = "# AetherDeckAi Linux Desktop (Windows-style)\nCreated by NonKungCh\n\nLast updated by AI Agent at ${
                            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                        }\nTask: ${customPrompt.ifBlank { "Automated workspace documentation" }}"
                        onSaveFile(editingFilePath, updated)
                        editorDraft = updated
                        aiCaption = "Saved README.md!"
                        delay(950)
                    }
                }
            } finally {
                aiActive = false
                aiCaption = ""
            }
        }
    }

    // Window drag offset when not maximized
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF06101E), Color(0xFF0B2239), Color(0xFF091426))
                )
            )
    ) {
        val desktopW = constraints.maxWidth.toFloat()
        val desktopH = (constraints.maxHeight - 54).coerceAtLeast(100).toFloat()

        // Atmospheric OS Desktop Wallpaper Layer
        Image(
            painter = painterResource(id = R.drawable.img_omniai_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.35f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(
                            SkyCyan.copy(alpha = 0.14f),
                            Color(0xFF060B12).copy(alpha = 0.55f),
                            Color(0xFF04070B).copy(alpha = 0.85f)
                        )
                    )
                )
        )

        // Subtle Top-Left Drawer Menu Button + Desktop Wallpaper Icons Column
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 10.dp, bottom = 64.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xCC111824),
                border = BorderStroke(1.dp, Color(0xFF2B3B50)),
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = strings.openMenu,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            DesktopIconTile(Icons.Outlined.Terminal, strings.desktopAppTerminal, SkyCyan) {
                openApp(DesktopAppWindow.TERMINAL)
            }
            DesktopIconTile(Icons.Outlined.Folder, strings.desktopAppFiles, AmberWarning) {
                openApp(DesktopAppWindow.FILES)
            }
            DesktopIconTile(Icons.Outlined.Code, strings.desktopAppEditor, Color(0xFFA78BFA)) {
                openApp(DesktopAppWindow.EDITOR)
            }
            DesktopIconTile(Icons.Outlined.Web, strings.desktopAppPreview, TerminalEmerald) {
                openApp(DesktopAppWindow.PREVIEW)
            }
            DesktopIconTile(Icons.Outlined.Public, if (isThai) "เว็บ" else "Browser", Color(0xFF34D399)) {
                openApp(DesktopAppWindow.BROWSER)
            }
        }

        // Top-right Mode Badge + AI Control Button
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xCC101824),
                border = BorderStroke(1.dp, (if (isRemoteMode) TerminalEmerald else AmberWarning).copy(alpha = 0.5f)),
                modifier = Modifier.clickable(onClick = onToggleMode)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isRemoteMode) TerminalEmerald else AmberWarning)
                    )
                    Text(
                        text = if (isRemoteMode) strings.badgeLiveRemote else "AetherOS",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (aiActive) RoseError.copy(alpha = 0.25f) else SkyCyan.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, if (aiActive) RoseError else SkyCyan),
                modifier = Modifier
                    .clickable {
                        if (aiActive) stopAiAgent() else showAiBar = !showAiBar
                    }
                    .testTag("desktop_ai_control_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        if (aiActive) Icons.Outlined.Stop else Icons.Outlined.AutoAwesome,
                        contentDescription = strings.desktopAiControl,
                        tint = if (aiActive) RoseError else SkyCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (aiActive) strings.desktopAiStop else strings.desktopAiControl,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Active Floating Window
        if (openWindows.isNotEmpty()) {
            val winModifier = if (isMaximized) {
                Modifier
                    .fillMaxSize()
                    .padding(start = 78.dp, end = 8.dp, top = 48.dp, bottom = 62.dp)
            } else {
                Modifier
                    .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
                    .fillMaxWidth(0.84f)
                    .height(if (activeWindow == DesktopAppWindow.BROWSER) 460.dp else 320.dp)
                    .align(Alignment.Center)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount.x
                            dragY += dragAmount.y
                        }
                    }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0E151F),
                border = BorderStroke(1.dp, Color(0xFF2B3B50)),
                shadowElevation = 8.dp,
                modifier = winModifier.zIndex(2f)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Windows-style Title Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF152030))
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val (icon, title) = when (activeWindow) {
                                DesktopAppWindow.TERMINAL -> Icons.Outlined.Terminal to strings.desktopAppTerminal
                                DesktopAppWindow.FILES -> Icons.Outlined.Folder to strings.desktopAppFiles
                                DesktopAppWindow.EDITOR -> Icons.Outlined.Code to editingFilePath.substringAfterLast('/')
                                DesktopAppWindow.PREVIEW -> Icons.Outlined.Web to strings.desktopAppPreview
                                DesktopAppWindow.BROWSER -> Icons.Outlined.Public to (if (isThai) "AetherBrowser" else "Browser")
                            }
                            Icon(icon, null, tint = SkyCyan, modifier = Modifier.size(16.dp))
                            Text(
                                title,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE6EDF3),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            IconButton(onClick = { isMaximized = false }) {
                                Icon(Icons.Outlined.Minimize, "Minimize", tint = Color(0xFF9FB0C3), modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = {
                                isMaximized = !isMaximized
                                dragX = 0f; dragY = 0f
                            }) {
                                Icon(Icons.Outlined.Fullscreen, "Maximize", tint = Color(0xFF9FB0C3), modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { closeApp(activeWindow) }) {
                                Icon(Icons.Outlined.Close, "Close", tint = RoseError, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Window Body
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (activeWindow) {
                            DesktopAppWindow.TERMINAL -> Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(logs, key = { it.id }) { log ->
                                        Column {
                                            Text(
                                                "$ ${log.command}",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TerminalEmerald
                                            )
                                            Text(
                                                log.output,
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (log.isError) RoseError else Color(0xFFE6EDF3)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = termInput,
                                        onValueChange = { termInput = it },
                                        placeholder = { Text("ls, demo, help", style = MaterialTheme.typography.labelSmall) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilledIconButton(
                                        onClick = {
                                            val cmd = termInput
                                            termInput = ""
                                            onRunCommand(cmd)
                                        },
                                        enabled = termInput.isNotBlank() && !isRunningCmd,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        if (isRunningCmd) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                        else Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(18.dp))
                                    }
                                }
                            }

                            DesktopAppWindow.FILES -> LazyColumn(
                                contentPadding = PaddingValues(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(files, key = { it.path }) { f ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF152030),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                editingFilePath = f.path
                                                editorDraft = f.content
                                                if (f.isPreviewableHtml) {
                                                    onPreviewHtml(f.content)
                                                    openApp(DesktopAppWindow.PREVIEW)
                                                } else {
                                                    openApp(DesktopAppWindow.EDITOR)
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                if (f.isPreviewableHtml) Icons.Outlined.Web else Icons.Outlined.Description,
                                                null,
                                                tint = if (f.isPreviewableHtml) TerminalEmerald else SkyCyan,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(f.name, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                                Text("${f.content.length} B", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8B9BB0))
                                            }
                                        }
                                    }
                                }
                            }

                            DesktopAppWindow.EDITOR -> Column(
                                modifier = Modifier.fillMaxSize().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = editorDraft,
                                    onValueChange = { editorDraft = it },
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily, color = Color(0xFFE6EDF3)),
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { onSaveFile(editingFilePath, editorDraft) }) {
                                        Text(strings.save)
                                    }
                                }
                            }

                            DesktopAppWindow.PREVIEW -> {
                                if (!previewHtml.isNullOrBlank()) {
                                    SandboxedHtmlPreview(html = previewHtml, modifier = Modifier.fillMaxSize())
                                } else {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(strings.emptyPreview, color = Color(0xFF8B9BB0), modifier = Modifier.padding(16.dp))
                                    }
                                }
                            }

                            DesktopAppWindow.BROWSER -> {
                                InAppLinuxBrowser(
                                    initialUrl = requestedBrowserUrl,
                                    onSavePageToWorkspace = onSaveFile,
                                    onOpenExternalUrl = onOpenExternalUrl,
                                    onUrlConsumed = onConsumeBrowserUrl,
                                    compact = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Control Command Bar Popup
        AnimatedVisibility(
            visible = showAiBar,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 52.dp, start = 16.dp, end = 16.dp)
                .zIndex(10f)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xF5111821),
                border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.6f)),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        strings.desktopAiNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9FB0C3)
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { launchAiWorkflow("dashboard") },
                            label = { Text(strings.desktopTaskDashboard, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("ai_task_dashboard")
                        )
                        AssistChip(
                            onClick = { launchAiWorkflow("syscheck") },
                            label = { Text(strings.desktopTaskSysCheck, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("ai_task_syscheck")
                        )
                        AssistChip(
                            onClick = { launchAiWorkflow("readme") },
                            label = { Text(strings.desktopTaskEditReadme, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("ai_task_readme")
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = aiTaskInput,
                            onValueChange = { aiTaskInput = it },
                            placeholder = { Text(strings.desktopAiTaskHint, style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val t = aiTaskInput.trim()
                                aiTaskInput = ""
                                if (t.contains("html", true) || t.contains("dash", true) || t.contains("เว็บ")) {
                                    launchAiWorkflow("dashboard", t)
                                } else if (t.contains("file", true) || t.contains("ls", true) || t.contains("sys", true)) {
                                    launchAiWorkflow("syscheck", t)
                                } else {
                                    launchAiWorkflow("readme", t)
                                }
                            },
                            enabled = aiTaskInput.isNotBlank()
                        ) {
                            Text(strings.runCommand)
                        }
                    }
                }
            }
        }

        // Start Menu Popup (Windows / Zorin style)
        AnimatedVisibility(
            visible = showStartMenu,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 10.dp, bottom = 60.dp)
                .zIndex(12f)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xF5111821),
                border = BorderStroke(1.dp, Color(0xFF2B3B50)),
                shadowElevation = 14.dp,
                modifier = Modifier.width(240.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 28)
                        Column {
                            Text("AetherOS Desktop", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text("Windows-style Linux", style = MaterialTheme.typography.labelSmall, color = SkyCyan)
                        }
                    }
                    HorizontalDivider(color = Color(0xFF243040))
                    StartMenuRow(Icons.Outlined.Terminal, strings.desktopAppTerminal) { openApp(DesktopAppWindow.TERMINAL) }
                    StartMenuRow(Icons.Outlined.Folder, strings.desktopAppFiles) { openApp(DesktopAppWindow.FILES) }
                    StartMenuRow(Icons.Outlined.Code, strings.desktopAppEditor) { openApp(DesktopAppWindow.EDITOR) }
                    StartMenuRow(Icons.Outlined.Web, strings.desktopAppPreview) { openApp(DesktopAppWindow.PREVIEW) }
                    StartMenuRow(Icons.Outlined.Public, if (isThai) "AetherBrowser (ค้นหาเว็บ)" else "AetherBrowser (Web)", tint = TerminalEmerald) { openApp(DesktopAppWindow.BROWSER) }
                    HorizontalDivider(color = Color(0xFF243040))
                    StartMenuRow(Icons.Outlined.Cloud, if (isRemoteMode) strings.modeLocalSandbox else strings.modeRemoteLinux, tint = SkyCyan) {
                        showStartMenu = false
                        onToggleMode()
                    }
                    StartMenuRow(Icons.Outlined.Settings, strings.configureRemote) {
                        showStartMenu = false
                        onConfigureRemote()
                    }
                    StartMenuRow(Icons.Outlined.Web, "Linux Mint (id=329)", tint = TerminalEmerald) {
                        showStartMenu = false
                        onOpenMintPage()
                    }
                    StartMenuRow(Icons.Outlined.Terminal, strings.desktopBackToTerminal, tint = AmberWarning) {
                        showStartMenu = false
                        onExitToTerminal()
                    }
                    StartMenuRow(Icons.Outlined.DeleteOutline, strings.desktopUninstall, tint = RoseError) {
                        showStartMenu = false
                        onUninstallDesktop()
                    }
                }
            }
        }

        // Animated AI Cursor Overlay
        if (aiActive) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (animCursorX * desktopW).roundToInt(),
                            (animCursorY * desktopH).roundToInt()
                        )
                    }
                    .zIndex(20f)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Navigation,
                        contentDescription = strings.desktopAiRunning,
                        tint = SkyCyan,
                        modifier = Modifier.size(26.dp)
                    )
                    if (aiCaption.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xE60B0F14),
                            border = BorderStroke(1.dp, SkyCyan)
                        ) {
                            Text(
                                text = "AI: $aiCaption",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Windows-Style Taskbar
        Surface(
            color = Color(0xEE0D141E),
            border = BorderStroke(1.dp, Color(0xFF243040)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(52.dp)
                .zIndex(15f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState())
                ) {
                    // Start button
                    IconButton(
                        onClick = { showStartMenu = !showStartMenu },
                        modifier = Modifier.testTag("desktop_start_button")
                    ) {
                        OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 26)
                    }
                    TaskbarIcon(Icons.Outlined.Terminal, strings.desktopAppTerminal, openWindows.contains(DesktopAppWindow.TERMINAL), activeWindow == DesktopAppWindow.TERMINAL) {
                        openApp(DesktopAppWindow.TERMINAL)
                    }
                    TaskbarIcon(Icons.Outlined.Folder, strings.desktopAppFiles, openWindows.contains(DesktopAppWindow.FILES), activeWindow == DesktopAppWindow.FILES) {
                        openApp(DesktopAppWindow.FILES)
                    }
                    TaskbarIcon(Icons.Outlined.Code, strings.desktopAppEditor, openWindows.contains(DesktopAppWindow.EDITOR), activeWindow == DesktopAppWindow.EDITOR) {
                        openApp(DesktopAppWindow.EDITOR)
                    }
                    TaskbarIcon(Icons.Outlined.Web, strings.desktopAppPreview, openWindows.contains(DesktopAppWindow.PREVIEW), activeWindow == DesktopAppWindow.PREVIEW) {
                        openApp(DesktopAppWindow.PREVIEW)
                    }
                    TaskbarIcon(Icons.Outlined.Public, if (isThai) "เว็บเบราว์เซอร์" else "Browser", openWindows.contains(DesktopAppWindow.BROWSER), activeWindow == DesktopAppWindow.BROWSER) {
                        openApp(DesktopAppWindow.BROWSER)
                    }
                }

                // System Tray
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (aiActive) SkyCyan else TerminalEmerald)
                    )
                    Text(
                        text = clockText.ifBlank { "12:00" },
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE6EDF3)
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopIconTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tint.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
            modifier = Modifier.size(38.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.padding(8.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFE6EDF3),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TaskbarIcon(
    icon: ImageVector,
    label: String,
    isOpen: Boolean,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(contentAlignment = Alignment.BottomCenter) {
        IconButton(onClick = onClick) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (isActive) SkyCyan else Color(0xFF9FB0C3),
                modifier = Modifier.size(20.dp)
            )
        }
        if (isOpen) {
            Box(
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .width(if (isActive) 16.dp else 6.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isActive) SkyCyan else Color(0xFF64748B))
            )
        }
    }
}

@Composable
private fun StartMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = Color(0xFFE6EDF3),
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = tint)
    }
}
