package com.example.data.local

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Manages Android notification channels and safe POST_NOTIFICATIONS delivery for:
 * 1. AI replies finished while the app is in the background
 * 2. Skill upload / import completion
 * 3. MCP connection status changes
 * 4. App updates available
 */
class AppNotificationHelper(private val context: Context) {

    init {
        ensureChannels()
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_AI_REPLIES,
                    "AI Replies",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when an AI response finishes while the app is in the background"
                },
                NotificationChannel(
                    CHANNEL_SKILL_IMPORTS,
                    "Skill Imports",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when skill files, ZIP packs, or GitHub skills finish importing"
                },
                NotificationChannel(
                    CHANNEL_MCP_STATUS,
                    "MCP Status",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when an MCP server connection status changes"
                },
                NotificationChannel(
                    CHANNEL_APP_UPDATES,
                    "App Updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when a new version of AetherDeckAi is available"
                }
            )
            nm.createNotificationChannels(channels)
        }.onFailure { e ->
            Log.w(TAG, "Failed to create notification channels", e)
        }
    }

    fun notifyAiReplyFinished(title: String, preview: String) {
        postNotification(
            channelId = CHANNEL_AI_REPLIES,
            notificationId = NOTIF_AI_BASE + (System.currentTimeMillis() % 500).toInt(),
            title = title.ifBlank { context.getString(R.string.app_name) }.take(64),
            body = preview.replace("\n", " ").trim().take(160).ifBlank { "Response ready" }
        )
    }

    fun notifySkillImport(title: String, body: String) {
        postNotification(
            channelId = CHANNEL_SKILL_IMPORTS,
            notificationId = NOTIF_SKILL_BASE + (System.currentTimeMillis() % 500).toInt(),
            title = title.take(64),
            body = body.take(160)
        )
    }

    fun notifyMcpStatusChanged(serverName: String, statusText: String) {
        postNotification(
            channelId = CHANNEL_MCP_STATUS,
            notificationId = NOTIF_MCP_BASE + (serverName.hashCode() and 0x1FF),
            title = "MCP • ${serverName.take(48)}",
            body = statusText.take(160)
        )
    }

    fun notifyUpdateAvailable(versionName: String, notes: String) {
        val summary = notes.replace("\n", " ").trim().take(120)
            .ifBlank { "Open Settings to download and install the update." }
        postNotification(
            channelId = CHANNEL_APP_UPDATES,
            notificationId = NOTIF_UPDATE_ID,
            title = "${context.getString(R.string.app_name)} $versionName",
            body = summary
        )
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission()) return
        runCatching {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }.onFailure { e ->
            Log.w(TAG, "Notification dispatch skipped safely", e)
        }
    }

    companion object {
        private const val TAG = "AppNotificationHelper"
        const val CHANNEL_AI_REPLIES = "aether_ai_replies"
        const val CHANNEL_SKILL_IMPORTS = "aether_skill_imports"
        const val CHANNEL_MCP_STATUS = "aether_mcp_status"
        const val CHANNEL_APP_UPDATES = "aether_app_updates"
        private const val NOTIF_AI_BASE = 1000
        private const val NOTIF_SKILL_BASE = 2000
        private const val NOTIF_MCP_BASE = 3000
        private const val NOTIF_UPDATE_ID = 4001
    }
}
