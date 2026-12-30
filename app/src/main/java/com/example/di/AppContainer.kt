package com.example.di

import android.content.Context
import com.example.data.local.AppNotificationHelper
import com.example.data.local.AppPreferences
import com.example.data.local.AttachmentManager
import com.example.data.local.OmniDatabase
import com.example.data.local.SecureKeyVault
import com.example.data.local.ZipFileTool
import com.example.data.remote.AiClient
import com.example.data.remote.AppUpdateManager
import com.example.data.remote.LinuxWorkspaceEngine
import com.example.data.remote.McpClient
import com.example.data.remote.NetworkMonitor
import com.example.data.remote.SkillImporter
import com.example.data.sync.CloudSyncRepository

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: OmniDatabase = OmniDatabase.getInstance(appContext)
    val keyVault: SecureKeyVault = SecureKeyVault(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val networkMonitor: NetworkMonitor = NetworkMonitor(appContext)
    val notificationHelper: AppNotificationHelper = AppNotificationHelper(appContext)
    val aiClient: AiClient = AiClient()
    val mcpClient: McpClient = McpClient()
    val linuxEngine: LinuxWorkspaceEngine = LinuxWorkspaceEngine(appContext)
    val attachmentManager: AttachmentManager = AttachmentManager(appContext)
    val zipFileTool: ZipFileTool = ZipFileTool(appContext)
    val skillImporter: SkillImporter = SkillImporter(appContext)
    val appUpdateManager: AppUpdateManager = AppUpdateManager(appContext)
    val cloudSync: CloudSyncRepository = CloudSyncRepository(appContext, database, preferences, keyVault)
}
