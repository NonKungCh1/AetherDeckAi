package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.ui.components.OmniLogoAvatar
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald

@Composable
fun PermissionOnboardingScreen(
    authorizedFolderName: String,
    onGrantFolderAccess: (Uri) -> Unit,
    onImageTested: (Uri) -> Unit,
    onComplete: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var notifGranted by remember {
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
    var imagesAllowed by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onGrantFolderAccess(uri)
    }

    var allFilesGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                true
            }
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                allFilesGranted = Environment.isExternalStorageManager()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val bgBrush = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    SkyCyan.copy(alpha = 0.25f),
                                    TerminalEmerald.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                OmniLogoAvatar(R.drawable.ic_omniai_fg, sizeDp = 64)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.permOnboardingTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = strings.permOnboardingSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // 1. Notification permission card (Android 13+ POST_NOTIFICATIONS)
            PermissionOnboardingCard(
                icon = Icons.Outlined.NotificationsActive,
                accentColor = SkyCyan,
                title = strings.permNotifTitle,
                description = strings.permNotifDesc,
                statusText = if (notifGranted) strings.permGrantedBadge else null,
                statusColor = TerminalEmerald,
                actionLabel = if (notifGranted) strings.permGrantedBadge else strings.permAllowBtn,
                actionEnabled = !notifGranted,
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    }
                },
                testTag = "perm_request_notifications_button"
            )

            // 2. Whole-device All Files Access (Android 11+) avoiding blocked SAF root folder picker
            val hasFolder = allFilesGranted || authorizedFolderName.isNotBlank()
            PermissionOnboardingCard(
                icon = Icons.Outlined.FolderOpen,
                accentColor = AmberWarning,
                title = strings.permFolderTitle,
                description = when {
                    allFilesGranted -> "อนุญาตเข้าถึงไฟล์ทั้งเครื่องเรียบร้อยแล้ว (ไม่ต้องเลือกโฟลเดอร์ทีละอัน)"
                    authorizedFolderName.isNotBlank() -> "${strings.folderAccessActive} $authorizedFolderName\n${strings.permFolderDesc}"
                    else -> "แตะเพื่อเปิดสิทธิ์เข้าถึงไฟล์ทั้งเครื่อง (แก้ปัญหา Android บล็อกโฟลเดอร์หลัก \"Can't use this folder\")"
                },
                statusText = if (hasFolder) strings.permGrantedBadge else null,
                statusColor = TerminalEmerald,
                actionLabel = if (hasFolder) strings.permGrantedBadge else "อนุญาตทั้งเครื่อง",
                actionEnabled = !hasFolder,
                onAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val launched = runCatching {
                            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }.isSuccess
                        if (!launched) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        }
                    } else {
                        runCatching { folderLauncher.launch(null) }
                    }
                },
                testTag = "perm_request_folder_button"
            )

            // 3. Images card (1-tap enable — zero-permission Android Photo Picker supports all & multiple photos)
            PermissionOnboardingCard(
                icon = Icons.Outlined.Image,
                accentColor = TerminalEmerald,
                title = strings.permImagesTitle,
                description = strings.permImagesDesc,
                statusText = if (imagesAllowed) strings.permGrantedBadge else strings.permReadyBadge,
                statusColor = if (imagesAllowed) TerminalEmerald else SkyCyan,
                actionLabel = if (imagesAllowed) strings.permGrantedBadge else strings.permVerifyImagesBtn,
                actionEnabled = !imagesAllowed,
                onAction = {
                    imagesAllowed = true
                },
                testTag = "perm_allow_images_button"
            )

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onComplete,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("perm_continue_button")
            ) {
                Text(
                    text = strings.permContinueBtn,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            TextButton(
                onClick = onComplete,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("perm_skip_button")
            ) {
                Text(
                    text = strings.permSkipBtn,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PermissionOnboardingCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    statusText: String?,
    statusColor: Color,
    actionLabel: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (statusText != null && statusColor == TerminalEmerald) {
                TerminalEmerald.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (statusText != null) {
                        Spacer(Modifier.height(4.dp))
                        StatusPill(text = statusText, dotColor = statusColor)
                    }
                }
                if (statusText != null && statusColor == TerminalEmerald && !actionEnabled) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = statusText,
                        tint = TerminalEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = onAction,
                enabled = actionEnabled,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(text = actionLabel)
            }
        }
    }
}
