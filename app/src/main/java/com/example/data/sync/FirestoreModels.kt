package com.example.data.sync

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SyncedConversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val providerId: String = "",
    val modelId: String = "",
    val pinned: Boolean = false,
    val messageCount: Long = 0L,
    val lastPreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val content: String = "",
    val toolName: String? = null,
    val codeLanguage: String? = null,
    val workedSeconds: Long? = null,
    val statusSummary: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedSkill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "Engineering",
    val systemInstructions: String = "",
    val tags: List<String> = emptyList(),
    val installed: Boolean = true,
    val enabled: Boolean = false,
    val builtIn: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedMcpConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val presetType: String = "custom",
    val endpointUrl: String = "",
    val enabled: Boolean = false,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedAppSettings(
    @DocumentId val id: String = "app",
    val userId: String = "",
    val language: String = "th",
    val themeMode: String = "DARK",
    val selectedProviderId: String = "openai",
    val selectedModelId: String = "gpt-4o-mini",
    val linuxMode: String = "local",
    val remoteLinuxUrl: String = "",
    val modelGroupsJson: String = "",
    val desktopInstalled: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedProviderConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val providerType: String = "openai",
    val baseUrl: String = "",
    val defaultModel: String = "",
    val availableModelsCsv: String = "",
    val isEnabled: Boolean = true,
    val requiresApiKey: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedVaultEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cipherText: String = "",
    val iv: String = "",
    val version: Long = 1L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "windows",
    val version: String = "",
    val accountEmail: String = "",
    val lanUrls: List<String> = emptyList(),
    val tunnelUrl: String = "",
    val pairingToken: String = "",
    val extensionConnected: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null
)

