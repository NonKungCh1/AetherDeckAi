package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.local.OmniPrefs
import com.example.data.remote.AppReleaseInfo
import com.example.data.remote.AppUpdateManager
import com.example.i18n.LocalAppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.RoseError
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.TerminalEmerald
import com.example.ui.viewmodel.UpdateUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppUpdateSettingsCard(
    prefs: OmniPrefs,
    updateState: UpdateUiState,
    isOnline: Boolean,
    onSaveRepo: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstall: (AppReleaseInfo, () -> Unit) -> Unit,
    onInstallApk: (File, () -> Unit) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var repoDraft by remember(prefs.updateRepoUrl) { mutableStateOf(prefs.updateRepoUrl) }
    var showAdvancedSource by remember { mutableStateOf(prefs.updateRepoUrl.isNotBlank()) }
    var canInstallUnknown by remember(context) {
        mutableStateOf(AppUpdateManager.canInstallUnknownApps(context))
    }
    var showInstallPermDialog by remember { mutableStateOf(false) }

    // Re-check unknown app install permission when user returns from Android Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstallUnknown = AppUpdateManager.canInstallUnknownApps(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(prefs.updateRepoUrl) {
        if (repoDraft != prefs.updateRepoUrl) {
            repoDraft = prefs.updateRepoUrl
        }
    }

    val lastCheckedLabel = remember(prefs.lastUpdateCheckAt, strings) {
        if (prefs.lastUpdateCheckAt == 0L) strings.updateNeverCheckedLabel
        else SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(prefs.lastUpdateCheckAt))
    }

    val hasUpdate = updateState is UpdateUiState.Available ||
        updateState is UpdateUiState.Downloading ||
        updateState is UpdateUiState.ReadyToInstall

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (hasUpdate) SkyCyan.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_update_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = (if (hasUpdate) SkyCyan else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = strings.updateCardTitle,
                        tint = if (hasUpdate) SkyCyan else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(9.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.updateCardTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${strings.updateCurrentVersionLabel}: ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasUpdate) {
                    StatusPill(
                        text = strings.updateAvailableBadge,
                        dotColor = SkyCyan
                    )
                }
            }

            Text(
                text = "ระบบเชื่อมต่อแหล่งอัปเดต AetherDeckAi อัตโนมัติ ไม่ต้องกรอกลิงก์เอง กดตรวจหาเวอร์ชันใหม่และอัปเดตได้ทันที",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Check Updates Action Row (zero-URL one-click!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${strings.updateLastCheckedLabel}: $lastCheckedLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onCheckUpdates,
                    enabled = isOnline &&
                        updateState !is UpdateUiState.Checking &&
                        updateState !is UpdateUiState.Downloading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("update_check_button")
                ) {
                    if (updateState is UpdateUiState.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (updateState is UpdateUiState.Checking) strings.updateCheckingLabel else strings.updateCheckBtn,
                        maxLines = 1
                    )
                }
            }

            // Optional Advanced Source Override (collapsed by default)
            TextButton(
                onClick = { showAdvancedSource = !showAdvancedSource },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                modifier = Modifier.testTag("update_advanced_toggle")
            ) {
                Text(
                    text = if (showAdvancedSource) "ซ่อนตั้งค่าขั้นสูง (แหล่งอัปเดต)" else "ตั้งค่าขั้นสูง (กำหนดแหล่งอัปเดตเอง)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (showAdvancedSource) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = repoDraft,
                        onValueChange = { repoDraft = it },
                        label = { Text(strings.updateRepoLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        placeholder = { Text(strings.updateRepoHint, style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("update_repo_input")
                    )
                    OutlinedButton(
                        onClick = { onSaveRepo(repoDraft) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("update_save_repo_button")
                    ) {
                        Text(strings.updateSaveRepoBtn, maxLines = 1)
                    }
                }
            }

            // Dynamic Update State Panel
            when (updateState) {
                is UpdateUiState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = TerminalEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.updateUpToDateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = TerminalEmerald
                        )
                    }
                }

                is UpdateUiState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = RoseError
                    )
                }

                is UpdateUiState.Available -> {
                    ReleaseActionBox(
                        release = updateState.release,
                        progress = null,
                        readyFile = null,
                        onDownloadAndInstall = {
                            onDownloadAndInstall(updateState.release) { showInstallPermDialog = true }
                        },
                        onInstallApk = { },
                        onOpenRelease = {
                            if (updateState.release.htmlUrl.isNotBlank()) onOpenUrl(updateState.release.htmlUrl)
                        }
                    )
                }

                is UpdateUiState.Downloading -> {
                    ReleaseActionBox(
                        release = updateState.release,
                        progress = updateState.progress,
                        readyFile = null,
                        onDownloadAndInstall = { },
                        onInstallApk = { },
                        onOpenRelease = { }
                    )
                }

                is UpdateUiState.ReadyToInstall -> {
                    ReleaseActionBox(
                        release = updateState.release,
                        progress = null,
                        readyFile = updateState.apkFile,
                        onDownloadAndInstall = { },
                        onInstallApk = {
                            onInstallApk(updateState.apkFile) { showInstallPermDialog = true }
                        },
                        onOpenRelease = {
                            if (updateState.release.htmlUrl.isNotBlank()) onOpenUrl(updateState.release.htmlUrl)
                        }
                    )
                }

                else -> Unit
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // Install Unknown Apps Permission Section
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Outlined.Security,
                    contentDescription = strings.updateInstallPermTitle,
                    tint = if (canInstallUnknown) TerminalEmerald else AmberWarning,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.updateInstallPermTitle,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = if (canInstallUnknown) strings.updateInstallPermGranted else strings.updateInstallPermDenied,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (canInstallUnknown) TerminalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = { AppUpdateManager.openInstallUnknownAppsSettings(context) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("update_install_permission_button")
                ) {
                    Text(strings.updateInstallPermBtn, maxLines = 1)
                }
            }

            Text(
                text = strings.updatePolicyNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showInstallPermDialog) {
        AlertDialog(
            onDismissRequest = { showInstallPermDialog = false },
            icon = {
                Icon(
                    Icons.Outlined.Security,
                    contentDescription = null,
                    tint = AmberWarning
                )
            },
            title = { Text(strings.updateInstallDialogTitle) },
            text = { Text(strings.updateInstallDialogBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showInstallPermDialog = false
                        AppUpdateManager.openInstallUnknownAppsSettings(context)
                    },
                    modifier = Modifier.testTag("update_permission_dialog_confirm")
                ) {
                    Text(strings.updateInstallDialogConfirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInstallPermDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun ReleaseActionBox(
    release: AppReleaseInfo,
    progress: Float?,
    readyFile: File?,
    onDownloadAndInstall: () -> Unit,
    onInstallApk: () -> Unit,
    onOpenRelease: () -> Unit
) {
    val strings = LocalAppStrings.current
    val sizeLabel = remember(release.sizeBytes) {
        if (release.sizeBytes <= 0L) ""
        else String.format(Locale.US, "%.1f MB", release.sizeBytes / (1024f * 1024f))
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SkyCyan.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, SkyCyan.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${strings.updateNewVersionTitle}: ${release.versionName}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = SkyCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (sizeLabel.isNotBlank()) {
                    Text(
                        text = sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (release.notes.isNotBlank()) {
                Text(
                    text = release.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (progress != null) {
                Text(
                    text = "${strings.updateDownloadingLabel} ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyCyan
                )
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (readyFile != null) {
                Button(
                    onClick = onInstallApk,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_install_now_button")
                ) {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.updateInstallNowBtn)
                }
            } else if (!release.apkDownloadUrl.isNullOrBlank()) {
                Button(
                    onClick = onDownloadAndInstall,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_download_install_button")
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.updateDownloadInstallBtn)
                }
            } else {
                Text(
                    text = strings.updateNoApkAssetHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberWarning
                )
            }

            if (release.htmlUrl.isNotBlank() && progress == null) {
                TextButton(
                    onClick = onOpenRelease,
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("update_open_release_button")
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.updateOpenReleaseBtn)
                }
            }
        }
    }
}
