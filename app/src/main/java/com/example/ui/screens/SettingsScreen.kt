package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.local.OmniPrefs
import com.example.data.local.ProviderConfigEntity
import com.example.data.sync.onGoogleSignInClicked
import com.example.data.sync.performSignOut
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.data.remote.AiClient
import com.example.data.remote.AppReleaseInfo
import com.example.ui.components.AppUpdateSettingsCard
import com.example.ui.components.OmniLogoAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.TestStatus
import com.example.ui.viewmodel.UpdateUiState
import com.google.firebase.auth.FirebaseUser
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    prefs: OmniPrefs,
    providers: List<ProviderConfigEntity>,
    providerTestStatuses: Map<String, TestStatus>,
    hasKey: (ProviderConfigEntity) -> Boolean,
    getKey: (String) -> String,
    currentUser: FirebaseUser?,
    isSyncing: Boolean,
    isOnline: Boolean,
    onSaveProvider: (String?, String, String, String, String, String, Boolean, String?) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onTestProvider: (ProviderConfigEntity) -> Unit,
    onFetchOllamaModels: (ProviderConfigEntity) -> Unit,
    onFetchModelsForDialog: suspend (String, String, String) -> Result<List<String>>,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSyncNow: () -> Unit,
    onAuthChanged: () -> Unit,
    onShowMessage: (String) -> Unit,
    authorizedFolderFileCount: Int = 0,
    onGrantFolderAccess: (Uri) -> Unit = {},
    onRevokeFolderAccess: () -> Unit = {},
    updateState: UpdateUiState = UpdateUiState.Idle,
    onSaveUpdateRepo: (String) -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onDownloadAndInstallUpdate: (AppReleaseInfo, () -> Unit) -> Unit = { _, _ -> },
    onInstallDownloadedApk: (File, () -> Unit) -> Unit = { _, _ -> },
    onOpenExternalUrl: (String) -> Unit = {},
    desktopBridgeStatus: com.example.data.remote.DesktopHealthStatus? = null,
    hasDesktopBridgeToken: Boolean = false,
    onSaveDesktopBridge: (String, String) -> Unit = { _, _ -> },
    onTestDesktopBridge: () -> Unit = {},
    onSyncAiToDesktop: (Boolean) -> Unit = {},
    linkedDesktops: List<com.example.data.sync.SyncedDevice> = emptyList(),
    isDiscoveringDesktops: Boolean = false,
    onRefreshLinkedDesktops: () -> Unit = {},
    onConnectLinkedDesktop: (com.example.data.sync.SyncedDevice) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> if (uri != null) onGrantFolderAccess(uri) }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }
    var notifGranted by remember(context) {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        )
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    var isSigningIn by remember { mutableStateOf(false) }
    var showApiKeysScreen by remember { mutableStateOf(false) }

    val lastSyncLabel = remember(prefs.lastSyncAt, strings) {
        if (prefs.lastSyncAt == 0L) strings.neverSynced
        else SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(prefs.lastSyncAt))
    }

    val readyProvidersCount = remember(providers) {
        providers.count { it.providerType == "ollama" || hasKey(it) }
    }

    if (showApiKeysScreen) {
        ApiKeysScreen(
            providers = providers,
            providerTestStatuses = providerTestStatuses,
            hasKey = hasKey,
            getKey = getKey,
            onSaveProvider = onSaveProvider,
            onDeleteProvider = onDeleteProvider,
            onTestProvider = onTestProvider,
            onFetchOllamaModels = onFetchOllamaModels,
            onFetchModelsForDialog = onFetchModelsForDialog,
            onBack = { showApiKeysScreen = false }
        )
        return
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // 1. Google Account & Cloud Sync Card
            item(key = "cloud_sync") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (currentUser != null) TerminalEmerald.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = (if (currentUser != null) TerminalEmerald else SkyCyan).copy(alpha = 0.14f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = if (currentUser != null) Icons.Outlined.AccountCircle else Icons.Outlined.CloudSync,
                                    contentDescription = strings.sectionCloudSync,
                                    tint = if (currentUser != null) TerminalEmerald else SkyCyan,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentUser?.displayName ?: strings.sectionCloudSync,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentUser?.email ?: strings.notSignedIn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (currentUser == null) {
                            Button(
                                onClick = {
                                    isSigningIn = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            onAuthChanged()
                                            onSyncNow()
                                        },
                                        onAuthError = { err ->
                                            isSigningIn = false
                                            onShowMessage(err)
                                        },
                                        onAuthCancelled = {
                                            isSigningIn = false
                                        }
                                    )
                                },
                                enabled = !isSigningIn,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Outlined.AccountCircle, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.signInWithGoogle)
                                }
                            }
                        } else {
                            StatusPill(
                                text = "${strings.lastSynced}: $lastSyncLabel",
                                dotColor = TerminalEmerald
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !isSyncing && isOnline,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sync_now_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(Icons.Outlined.CloudSync, null, Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isSyncing) strings.syncing else strings.syncNow,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        performSignOut(credentialManager, scope) {
                                            onAuthChanged()
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("sign_out_button")
                                ) {
                                    Icon(Icons.Outlined.Logout, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.signOut, maxLines = 1)
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = TerminalEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = strings.syncPrivacyNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 1.5 Device Folder Access (Scoped SAF Permission for AI)
            item(key = "folder_access") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = TerminalEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.folderAccessTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        Text(
                            text = when {
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager() ->
                                    "เปิดสิทธิ์ไฟล์ทั้งเครื่องแล้ว (/storage/emulated/0)"
                                prefs.authorizedFolderName.isNotBlank() ->
                                    "${strings.folderAccessActive} ${prefs.authorizedFolderName} ($authorizedFolderFileCount)"
                                else ->
                                    "เลือกโฟลเดอร์ หรือเปิดสิทธิ์ทั้งเครื่อง (แก้ปัญหา Can't use this folder)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                val allGranted = Environment.isExternalStorageManager()
                                Button(
                                    onClick = {
                                        val ok = runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                }
                                            )
                                        }.isSuccess
                                        if (!ok) {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_all_files_access_button")
                                ) {
                                    Text(if (allGranted) "ไฟล์ทั้งเครื่อง ✓" else "อนุญาตทั้งเครื่อง", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Button(
                                    onClick = { folderTreeLauncher.launch(null) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_grant_folder_button")
                                ) {
                                    Text(strings.grantFolderAccess, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (prefs.authorizedFolderUri.isNotBlank()) {
                                OutlinedButton(
                                    onClick = onRevokeFolderAccess,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("settings_revoke_folder_button")
                                ) {
                                    Text(strings.revokeFolderAccess, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 1.55 AetherDeckAi PC Companion (Account-Based Linking + Optional Manual LAN Fallback)
            item(key = "desktop_companion_card") {
                var pcUrl by remember(prefs.desktopBridgeUrl) { mutableStateOf(prefs.desktopBridgeUrl) }
                var pcToken by remember { mutableStateOf("") }
                var showManualFallback by remember { mutableStateOf(false) }
                var syncApiKeyToPc by remember { mutableStateOf(false) }
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (desktopBridgeStatus?.ok == true) TerminalEmerald.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Computer,
                                contentDescription = "PC Companion",
                                tint = if (desktopBridgeStatus?.ok == true) TerminalEmerald else SkyCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (desktopBridgeStatus?.ok == true) {
                                    "เชื่อมคอม (v${desktopBridgeStatus.version})"
                                } else {
                                    "เชื่อมคอมด้วยบัญชีเดียวกัน"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                text = when {
                                    desktopBridgeStatus?.ok == true && desktopBridgeStatus.extensionConnected -> "PC + Web พร้อม"
                                    desktopBridgeStatus?.ok == true -> "PC พร้อม"
                                    else -> "ยังไม่เชื่อม"
                                },
                                dotColor = if (desktopBridgeStatus?.ok == true) TerminalEmerald else AmberWarning
                            )
                        }
                        Text(
                            text = "ล็อกอินบัญชี Google เดียวกันทั้งมือถือและคอม แล้วกดค้นหาเพื่อเชื่อมต่อได้ทันทีโดยไม่ต้องกรอก IP หรือ Token เอง (แชทซิงก์ข้ามเครื่องอัตโนมัติ)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (currentUser == null) {
                            Text(
                                text = "กรุณาเข้าสู่ระบบบัญชี Google ด้านบนเพื่อค้นหาคอมในบัญชีเดียวกัน",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberWarning
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onRefreshLinkedDesktops,
                                    enabled = isOnline && !isDiscoveringDesktops,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("pc_discover_button")
                                ) {
                                    if (isDiscoveringDesktops) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(if (isDiscoveringDesktops) "กำลังค้นหา..." else "ค้นหาคอมในบัญชีเดียวกัน", maxLines = 1)
                                }
                                if (desktopBridgeStatus?.ok == true) {
                                    OutlinedButton(
                                        onClick = onTestDesktopBridge,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("pc_bridge_test_button")
                                    ) {
                                        Text("ทดสอบ", maxLines = 1)
                                    }
                                }
                            }

                            if (linkedDesktops.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    linkedDesktops.forEach { dev ->
                                        val lastMs = dev.lastSeenAt?.toDate()?.time ?: 0L
                                        val isRecent = lastMs > 0L && (System.currentTimeMillis() - lastMs) < 120_000L
                                        val routeLabel = buildString {
                                            if (dev.lanUrls.isNotEmpty()) append("Wi-Fi LAN")
                                            if (dev.tunnelUrl.isNotBlank()) {
                                                if (isNotEmpty()) append(" • ")
                                                append("Remote HTTPS")
                                            }
                                        }.ifBlank { "ออฟไลน์" }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isRecent) TerminalEmerald.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = dev.deviceName.ifBlank { "Windows PC" },
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "v${dev.version} • $routeLabel • ${if (isRecent) "ออนไลน์" else "เห็นล่าสุด"}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isRecent) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Button(
                                                    onClick = { onConnectLinkedDesktop(dev) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = Modifier.testTag("pc_connect_${dev.id}")
                                                ) {
                                                    Text("เชื่อมต่อ", maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!desktopBridgeStatus?.error.isNullOrBlank() && desktopBridgeStatus?.ok != true) {
                            Text(
                                text = "ข้อผิดพลาดล่าสุด: ${desktopBridgeStatus?.error}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoseError
                            )
                        }

                        if (desktopBridgeStatus?.ok == true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "ส่ง API Key ไปพร้อมโมเดล (เฉพาะ Wi-Fi ส่วนตัว)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = syncApiKeyToPc,
                                    onCheckedChange = { syncApiKeyToPc = it }
                                )
                            }
                            OutlinedButton(
                                onClick = { onSyncAiToDesktop(syncApiKeyToPc) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("pc_bridge_sync_ai_button")
                            ) {
                                Text("ซิงก์โมเดล AI ทั้งหมดจากมือถือไปคอม", maxLines = 1)
                            }
                        }

                        TextButton(
                            onClick = { showManualFallback = !showManualFallback },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("pc_manual_toggle")
                        ) {
                            Text(
                                text = if (showManualFallback) "ซ่อนตั้งค่าขั้นสูง (IP / Token)" else "ตั้งค่าขั้นสูง (กรอก IP / Token เอง)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (showManualFallback) {
                            OutlinedTextField(
                                value = pcUrl,
                                onValueChange = { pcUrl = it },
                                label = { Text("URL ของคอม (LAN หรือ https://xxx.trycloudflare.com)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("pc_bridge_url_input")
                            )
                            OutlinedTextField(
                                value = pcToken,
                                onValueChange = { pcToken = it },
                                label = { Text(if (hasDesktopBridgeToken) "Pairing Token (บันทึกแล้ว — ใส่ใหม่เพื่อเปลี่ยน)" else "Pairing Token (ad_...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("pc_bridge_token_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onSaveDesktopBridge(pcUrl, pcToken)
                                        pcToken = ""
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("pc_bridge_save_button")
                                ) {
                                    Text("บันทึก & เชื่อมต่อ", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onTestDesktopBridge,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("ทดสอบ", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // 1.6 Notification Permission Status Card
            item(key = "notification_permission") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (notifGranted) TerminalEmerald.copy(alpha = 0.4f)
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.NotificationsActive,
                                contentDescription = strings.permNotifSettingsTitle,
                                tint = if (notifGranted) TerminalEmerald else AmberWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = strings.permNotifSettingsTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                text = if (notifGranted) strings.permGrantedBadge else strings.disabled,
                                dotColor = if (notifGranted) TerminalEmerald else AmberWarning
                            )
                        }
                        Text(
                            text = if (notifGranted) strings.permNotifSettingsGranted else strings.permNotifSettingsDenied,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Button(
                                    onClick = {
                                        runCatching { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_enable_notif_button")
                                ) {
                                    Text(strings.permNotifSettingsEnableBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_notif_settings_button")
                            ) {
                                Text(strings.permNotifOpenSettingsBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 2. Language & Theme Segmented Controls Card
            item(key = "preferences") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Language
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Language,
                                    contentDescription = strings.languageLabel,
                                    tint = SkyCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.languageLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            SettingsSegmentBar {
                                AppLanguage.entries.forEach { lang ->
                                    SettingsSegmentOption(
                                        label = lang.displayName,
                                        selected = prefs.language == lang,
                                        accent = SkyCyan,
                                        onClick = { onSelectLanguage(lang) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("lang_chip_${lang.code}")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        // Appearance / Theme
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Palette,
                                    contentDescription = strings.themeLabel,
                                    tint = TerminalEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.themeLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            SettingsSegmentBar {
                                SettingsSegmentOption(
                                    label = strings.themeDark,
                                    selected = prefs.themeMode == ThemeMode.DARK,
                                    accent = TerminalEmerald,
                                    onClick = { onSelectTheme(ThemeMode.DARK) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_dark")
                                )
                                SettingsSegmentOption(
                                    label = strings.themeLight,
                                    selected = prefs.themeMode == ThemeMode.LIGHT,
                                    accent = TerminalEmerald,
                                    onClick = { onSelectTheme(ThemeMode.LIGHT) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_light")
                                )
                                SettingsSegmentOption(
                                    label = strings.themeSystem,
                                    selected = prefs.themeMode == ThemeMode.SYSTEM,
                                    accent = TerminalEmerald,
                                    onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_system")
                                )
                            }
                        }
                    }
                }
            }

            // 3. Dedicated Button to Open API Keys & AI Providers Page (keeps Settings clean & snappy)
            item(key = "open_api_keys_page") {
                Card(
                    onClick = { showApiKeysScreen = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_api_keys_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SkyCyan.copy(alpha = 0.14f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Key,
                                contentDescription = strings.sectionProviders,
                                tint = SkyCyan,
                                modifier = Modifier.padding(9.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.sectionProviders,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${strings.keyReadyLabel}: $readyProvidersCount / ${providers.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkyCyan,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = strings.sectionProviders,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3.5 App Updates & External Install Permission Card
            item(key = "app_updates") {
                AppUpdateSettingsCard(
                    prefs = prefs,
                    updateState = updateState,
                    isOnline = isOnline,
                    onSaveRepo = onSaveUpdateRepo,
                    onCheckUpdates = onCheckUpdates,
                    onDownloadAndInstall = onDownloadAndInstallUpdate,
                    onInstallApk = onInstallDownloadedApk,
                    onOpenUrl = onOpenExternalUrl
                )
            }

            // 4. Security & About OmniAI Card
            item(key = "about") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 46)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.appName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "${strings.creatorLabel} ${strings.creatorName} • ${strings.versionLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkyCyan
                                )
                            }
                        }
                        Text(
                            text = strings.aboutDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = strings.securitySummaryTitle,
                                tint = TerminalEmerald,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = strings.securitySummaryTitle,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = strings.securitySummaryBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

}

@Composable
private fun SettingsSegmentBar(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsSegmentOption(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent,
        label = "settings_seg_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "settings_seg_fg"
    )
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.4f)) else null,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProviderEditorDialog(
    initial: ProviderConfigEntity?,
    initialKey: String,
    onFetchModels: suspend (String, String, String) -> Result<List<String>>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Boolean, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var type by remember { mutableStateOf(initial?.providerType ?: "openai") }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: "https://api.openai.com/v1") }
    var availableModels by remember {
        mutableStateOf(initial?.models?.takeIf { it.isNotEmpty() } ?: listOf("gpt-4o-mini", "gpt-4o"))
    }
    var selectedModel by remember {
        mutableStateOf(initial?.defaultModel?.ifBlank { availableModels.firstOrNull().orEmpty() } ?: "gpt-4o-mini")
    }
    var apiKey by remember { mutableStateOf(initialKey) }
    var showKey by remember { mutableStateOf(false) }
    var showModelDropdown by remember { mutableStateOf(false) }
    var isFetchingModels by remember { mutableStateOf(false) }
    var fetchStatusText by remember { mutableStateOf<String?>(null) }
    var fetchIsError by remember { mutableStateOf(false) }

    suspend fun loadModels() {
        if (type != "ollama" && apiKey.trim().isBlank()) return
        isFetchingModels = true
        fetchStatusText = null
        val res = onFetchModels(type, baseUrl, apiKey)
        res.fold(
            onSuccess = { list ->
                if (list.isNotEmpty()) {
                    availableModels = list
                    if (selectedModel !in list) selectedModel = list.first()
                    fetchIsError = false
                    fetchStatusText = "✓ ${list.size} models"
                } else {
                    fetchIsError = false
                    fetchStatusText = "✓ Connected"
                }
            },
            onFailure = { e ->
                fetchIsError = true
                fetchStatusText = "✗ ${e.localizedMessage ?: "Failed"}"
            }
        )
        isFetchingModels = false
    }

    LaunchedEffect(initial?.id) {
        if (initial != null && (type == "ollama" || initialKey.isNotBlank())) {
            loadModels()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addCustomProvider else initial.name) },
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
                    label = { Text(strings.providerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial == null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val presets = listOf(
                            "openai" to "OpenAI",
                            "anthropic" to "Claude",
                            "gemini" to "Gemini",
                            "opencode" to "OpenCode",
                            "deepseek" to "DeepSeek",
                            "grok" to "Grok",
                            "antigravity" to "Antigravity",
                            "qwen" to "Qwen",
                            "kimi" to "Kimi",
                            "ollama" to "Ollama"
                        )
                        presets.forEach { (presetKey, label) ->
                            val isSelected = when (presetKey) {
                                "opencode" -> baseUrl.contains("opencode.ai", true)
                                "deepseek" -> baseUrl.contains("deepseek.com", true)
                                "grok" -> baseUrl.contains("api.x.ai", true)
                                "antigravity" -> name.contains("Antigravity", true)
                                "qwen" -> baseUrl.contains("dashscope", true)
                                "kimi" -> baseUrl.contains("moonshot", true)
                                else -> type == presetKey && !baseUrl.contains("opencode") && !baseUrl.contains("deepseek") && !baseUrl.contains("api.x.ai") && !baseUrl.contains("dashscope") && !baseUrl.contains("moonshot") && !name.contains("Antigravity", true)
                            }
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    fetchStatusText = null
                                    when (presetKey) {
                                        "opencode" -> {
                                            name = "OpenCode Zen"
                                            type = "openai"
                                            baseUrl = "https://opencode.ai/zen/v1"
                                            availableModels = listOf("deepseek-r1-0528", "qwen3-coder", "kimi-k2", "grok-3")
                                        }
                                        "deepseek" -> {
                                            name = "DeepSeek"
                                            type = "openai"
                                            baseUrl = "https://api.deepseek.com/v1"
                                            availableModels = listOf("deepseek-chat", "deepseek-reasoner")
                                        }
                                        "grok" -> {
                                            name = "Grok (xAI)"
                                            type = "openai"
                                            baseUrl = "https://api.x.ai/v1"
                                            availableModels = listOf("grok-3", "grok-3-mini", "grok-2-latest")
                                        }
                                        "antigravity" -> {
                                            name = "Google Antigravity"
                                            type = "gemini"
                                            baseUrl = "https://generativelanguage.googleapis.com/v1beta"
                                            availableModels = listOf("gemini-flash-latest", "gemini-pro-latest", "gemini-2.5-flash", "gemini-2.5-pro")
                                        }
                                        "qwen" -> {
                                            name = "Qwen (DashScope)"
                                            type = "openai"
                                            baseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1"
                                            availableModels = listOf("qwen-max", "qwen-plus", "qwen-turbo", "qwen-coder-plus")
                                        }
                                        "kimi" -> {
                                            name = "Kimi (Moonshot)"
                                            type = "openai"
                                            baseUrl = "https://api.moonshot.ai/v1"
                                            availableModels = listOf("kimi-k2-0711-preview", "moonshot-v1-8k", "moonshot-v1-32k")
                                        }
                                        "ollama" -> {
                                            type = "ollama"
                                            baseUrl = "http://10.0.2.2:11434"
                                            availableModels = listOf("llama3.2", "qwen2.5-coder:7b", "gemma3:4b")
                                        }
                                        "anthropic" -> {
                                            type = "anthropic"
                                            baseUrl = "https://api.anthropic.com/v1"
                                            availableModels = listOf("claude-3-7-sonnet-20250219", "claude-3-5-sonnet-latest", "claude-3-5-haiku-latest")
                                        }
                                        "gemini" -> {
                                            type = "gemini"
                                            baseUrl = "https://generativelanguage.googleapis.com/v1beta"
                                            availableModels = listOf("gemini-flash-latest", "gemini-pro-latest", "gemini-2.5-flash", "gemini-2.5-pro")
                                        }
                                        else -> {
                                            type = "openai"
                                            baseUrl = "https://api.openai.com/v1"
                                            availableModels = listOf("gpt-4o-mini", "gpt-4o", "o3-mini")
                                        }
                                    }
                                    selectedModel = availableModels.first()
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text(strings.baseUrlLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == "ollama") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "Emulator (10.0.2.2)" to "http://10.0.2.2:11434",
                            "Local/Termux (127.0.0.1)" to "http://127.0.0.1:11434",
                            "Wi-Fi LAN (192.168.1.x)" to "http://192.168.1.10:11434"
                        ).forEach { (chipLabel, chipUrl) ->
                            FilterChip(
                                selected = baseUrl.trim().equals(chipUrl, ignoreCase = true),
                                onClick = { baseUrl = chipUrl },
                                label = { Text(chipLabel, maxLines = 1) }
                            )
                        }
                    }
                    Text(
                        text = "หมายเหตุ: ตั้ง OLLAMA_HOST=0.0.0.0 บนคอมก่อนเชื่อม (อย่าใช้ 100.2.2 — ที่ถูกคือ 10.0.2.2 สำหรับ Emulator หรือ IP LAN สำหรับมือถือจริง)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (type != "ollama") {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(strings.apiKeyLabel) },
                        supportingText = { Text(strings.keyStoredLocally) },
                        singleLine = true,
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showKey) strings.hideKey else strings.showKey
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_api_key_input")
                    )
                }

                // Auto-fetched AI Model Picker (no manual typing needed!)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.selectModelLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { scope.launch { loadModels() } },
                            enabled = !isFetchingModels && (type == "ollama" || apiKey.trim().isNotBlank()),
                            modifier = Modifier.testTag("provider_fetch_models_button")
                        ) {
                            if (isFetchingModels) {
                                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(strings.fetchModelsBtn, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showModelDropdown = true }
                                .testTag("provider_model_dropdown")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = selectedModel.ifBlank { strings.selectModel },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SkyCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = strings.selectModel,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        var modelSearch by remember { mutableStateOf("") }
                        var freeOnly by remember { mutableStateOf(false) }
                        val filteredModels = remember(availableModels, modelSearch, freeOnly, type, baseUrl) {
                            availableModels.filter { m ->
                                val isFree = AiClient.isFreeModel(type, baseUrl, m)
                                val okFree = !freeOnly || isFree
                                val okQuery = modelSearch.isBlank() || m.contains(modelSearch.trim(), ignoreCase = true)
                                okFree && okQuery
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = modelSearch,
                                onValueChange = { modelSearch = it },
                                placeholder = { Text("ค้นหาโมเดล (${availableModels.size})...", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = freeOnly,
                                onClick = { freeOnly = !freeOnly },
                                label = { Text("FREE", maxLines = 1) }
                            )
                        }

                        DropdownMenu(
                            expanded = showModelDropdown,
                            onDismissRequest = { showModelDropdown = false },
                            modifier = Modifier.widthIn(min = 240.dp, max = 340.dp)
                        ) {
                            if (filteredModels.isEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("ไม่พบโมเดลที่ตรงกับตัวกรอง", style = MaterialTheme.typography.labelMedium) },
                                    onClick = { showModelDropdown = false }
                                )
                            } else {
                                filteredModels.take(500).forEach { m ->
                                    val isFreeBadge = AiClient.isFreeModel(type, baseUrl, m)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = (if (m == selectedModel) "✓ " else "") + m + (if (isFreeBadge) "  [FREE]" else ""),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (m == selectedModel) SkyCyan else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            selectedModel = m
                                            showModelDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (fetchStatusText != null) {
                        Text(
                            text = fetchStatusText.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fetchIsError) RoseError else TerminalEmerald
                        )
                    } else {
                        Text(
                            text = strings.modelsAutoHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeList = (listOf(selectedModel) + availableModels).filter { it.isNotBlank() }.distinct()
                    onSave(
                        name.ifBlank { type.replaceFirstChar { it.uppercase() } },
                        type,
                        baseUrl,
                        selectedModel.ifBlank { safeList.firstOrNull().orEmpty() },
                        safeList.joinToString(","),
                        type != "ollama",
                        if (type == "ollama") null else apiKey
                    )
                },
                enabled = baseUrl.isNotBlank() && selectedModel.isNotBlank(),
                modifier = Modifier.testTag("provider_save_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
