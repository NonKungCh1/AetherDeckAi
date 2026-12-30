package com.example.data.sync

import android.content.Context
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.local.ConversationEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MessageEntity
import com.example.data.local.ModelGroup
import com.example.data.local.OmniDatabase
import com.example.data.local.ProviderConfigEntity
import com.example.data.local.SecureKeyVault
import com.example.data.local.SkillEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/**
 * Syncs user data (conversations, messages, skills, MCP metadata, settings,
 * provider configs, and client-side AES-256-GCM encrypted API keys/tokens)
 * between offline-first local storage and the named Cloud Firestore database.
 * Plaintext secrets are never uploaded or logged.
 */
class CloudSyncRepository(
    private val dbProvider: () -> FirebaseFirestore?,
    private val localDb: OmniDatabase,
    private val preferences: AppPreferences? = null,
    private val keyVault: SecureKeyVault? = null
) {
    constructor(db: FirebaseFirestore, localDb: OmniDatabase) : this({ db }, localDb)

    constructor(
        context: Context,
        localDb: OmniDatabase,
        preferences: AppPreferences? = null,
        keyVault: SecureKeyVault? = null
    ) : this(
        dbProvider = {
            runCatching {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }.getOrNull()
        },
        localDb = localDb,
        preferences = preferences,
        keyVault = keyVault
    )

    private fun getDb(): FirebaseFirestore? = runCatching { dbProvider() }.getOrNull()
    private fun getAuth() = runCatching { Firebase.auth }.getOrNull()

    private fun requireUserId(): String {
        val uid = getAuth()?.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Google Sign-In required for Cloud Sync.")
        }
        return uid
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }

    suspend fun syncAll(): Result<Int> {
        val db = getDb()
            ?: return Result.failure(IllegalStateException("Cloud Sync is unavailable on this device."))
        var currentPath = "users/${getAuth()?.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            var syncedCount = 0

            // 1. Push local conversations & messages
            val localConversations = localDb.conversationDao().getAllOnce()
            for (conv in localConversations) {
                val convId = sanitizeDocId(conv.id)
                val convRef = db.collection("users").document(uid)
                    .collection("conversations").document(convId)
                currentPath = convRef.path
                val existingSnap = convRef.get().await()
                val convPayload = mapOf(
                    "userId" to uid,
                    "title" to conv.title.ifBlank { "New Chat" }.take(200),
                    "providerId" to conv.providerId.ifBlank { "openai" }.take(64),
                    "modelId" to conv.modelId.ifBlank { "gpt-4o-mini" }.take(128),
                    "pinned" to conv.isPinned,
                    "messageCount" to conv.messageCount.coerceIn(0, 10000),
                    "lastPreview" to conv.lastPreview.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).let { base ->
                    if (existingSnap.exists()) base else base + ("createdAt" to FieldValue.serverTimestamp())
                }
                if (existingSnap.exists()) {
                    convRef.update(convPayload).await()
                } else {
                    convRef.set(convPayload).await()
                }

                val localMsgs = localDb.messageDao().getForConversationOnce(conv.id)
                for (msg in localMsgs) {
                    val msgId = sanitizeDocId(msg.id)
                    val msgRef = convRef.collection("messages").document(msgId)
                    currentPath = msgRef.path
                    val msgExist = msgRef.get().await()
                    val safeRole = when (msg.role) {
                        "user", "assistant", "tool", "system" -> msg.role
                        else -> "assistant"
                    }
                    if (msgExist.exists()) {
                        val updateMap = mutableMapOf<String, Any>(
                            "content" to msg.content.take(20000)
                        )
                        msg.toolName?.takeIf { it.isNotBlank() }?.let { updateMap["toolName"] = it.take(100) }
                        msg.codeLanguage?.takeIf { it.isNotBlank() }?.let { updateMap["codeLanguage"] = it.take(40) }
                        msg.workedSeconds?.let { updateMap["workedSeconds"] = it.coerceIn(0, 86400).toLong() }
                        msg.statusSummary?.takeIf { it.isNotBlank() }?.let { updateMap["statusSummary"] = it.take(300) }
                        msgRef.update(updateMap).await()
                    } else {
                        val createMap = mutableMapOf<String, Any?>(
                            "userId" to uid,
                            "conversationId" to convId,
                            "role" to safeRole,
                            "content" to msg.content.take(20000),
                            "toolName" to msg.toolName?.take(100),
                            "codeLanguage" to msg.codeLanguage?.take(40),
                            "workedSeconds" to msg.workedSeconds?.coerceIn(0, 86400)?.toLong(),
                            "statusSummary" to msg.statusSummary?.take(300),
                            "createdAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                        msgRef.set(createMap).await()
                    }
                }
                localDb.conversationDao().markSynced(conv.id)
                syncedCount++
            }

            // 2. Push local skills
            val localSkills = localDb.skillDao().getAllOnce()
            for (skill in localSkills) {
                val skillId = sanitizeDocId(skill.id)
                val skillRef = db.collection("users").document(uid)
                    .collection("skills").document(skillId)
                currentPath = skillRef.path
                val existingSnap = skillRef.get().await()
                val baseMap = mapOf(
                    "userId" to uid,
                    "name" to skill.name.ifBlank { "Skill" }.take(100),
                    "description" to skill.description.take(500),
                    "category" to skill.category.ifBlank { "Custom" }.take(50),
                    "systemInstructions" to skill.systemInstructions.ifBlank { "Assist the user." }.take(8000),
                    "tags" to skill.tags.take(10),
                    "installed" to skill.isInstalled,
                    "enabled" to skill.isEnabled,
                    "builtIn" to skill.isBuiltIn,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingSnap.exists()) {
                    skillRef.update(baseMap).await()
                } else {
                    skillRef.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
                }
                syncedCount++
            }

            // 3. Push non-secret MCP metadata ONLY (never authToken!)
            val localMcps = localDb.mcpDao().getAllOnce()
            for (mcp in localMcps) {
                val mcpId = sanitizeDocId(mcp.id)
                val mcpRef = db.collection("users").document(uid)
                    .collection("mcpConfigs").document(mcpId)
                currentPath = mcpRef.path
                val existingSnap = mcpRef.get().await()
                val safePreset = when (mcp.presetType) {
                    "github", "supabase", "vercel", "custom" -> mcp.presetType
                    else -> "custom"
                }
                val baseMap = mapOf(
                    "userId" to uid,
                    "name" to mcp.name.ifBlank { "MCP" }.take(100),
                    "presetType" to safePreset,
                    "endpointUrl" to mcp.endpointUrl.ifBlank { "https://localhost" }.take(500),
                    "enabled" to mcp.isEnabled,
                    "description" to mcp.description.take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingSnap.exists()) {
                    mcpRef.update(baseMap).await()
                } else {
                    mcpRef.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
                }
                syncedCount++
            }

            // 4. Pull remote conversations, skills, and MCP metadata into Room
            val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            currentPath = "users/$uid/conversations"
            val remoteConvs = db.collection("users").document(uid)
                .collection("conversations").get().await()
                .toObjects(SyncedConversation::class.java, est)
            for (rc in remoteConvs) {
                val existingLocal = localDb.conversationDao().getById(rc.id)
                val remoteUpdated = rc.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                if (existingLocal == null || remoteUpdated > existingLocal.updatedAt) {
                    localDb.conversationDao().upsert(
                        ConversationEntity(
                            id = rc.id,
                            title = rc.title,
                            providerId = rc.providerId,
                            modelId = rc.modelId,
                            isPinned = rc.pinned,
                            lastPreview = rc.lastPreview,
                            messageCount = rc.messageCount.toInt(),
                            syncPending = false,
                            createdAt = rc.createdAt?.toDate()?.time ?: remoteUpdated,
                            updatedAt = remoteUpdated
                        )
                    )
                    val remoteMsgs = db.collection("users").document(uid)
                        .collection("conversations").document(rc.id)
                        .collection("messages").get().await()
                        .toObjects(SyncedMessage::class.java, est)
                    localDb.messageDao().upsertAll(
                        remoteMsgs.map { rm ->
                            MessageEntity(
                                id = rm.id,
                                conversationId = rc.id,
                                role = rm.role,
                                content = rm.content,
                                toolName = rm.toolName,
                                codeLanguage = rm.codeLanguage,
                                workedSeconds = rm.workedSeconds?.toInt(),
                                statusSummary = rm.statusSummary,
                                createdAt = rm.createdAt?.toDate()?.time ?: remoteUpdated
                            )
                        }
                    )
                }
            }

            currentPath = "users/$uid/skills"
            val remoteSkills = db.collection("users").document(uid)
                .collection("skills").get().await()
                .toObjects(SyncedSkill::class.java, est)
            for (rs in remoteSkills) {
                val existing = localDb.skillDao().getAllOnce().firstOrNull { it.id == rs.id }
                val remoteUpdated = rs.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                if (existing == null || remoteUpdated > existing.updatedAt) {
                    localDb.skillDao().upsert(
                        SkillEntity(
                            id = rs.id,
                            name = rs.name,
                            description = rs.description,
                            category = rs.category,
                            systemInstructions = rs.systemInstructions,
                            tagsCsv = rs.tags.joinToString(","),
                            isInstalled = rs.installed,
                            isEnabled = rs.enabled,
                            isBuiltIn = rs.builtIn,
                            createdAt = rs.createdAt?.toDate()?.time ?: remoteUpdated,
                            updatedAt = remoteUpdated
                        )
                    )
                }
            }

            currentPath = "users/$uid/mcpConfigs"
            val remoteMcps = db.collection("users").document(uid)
                .collection("mcpConfigs").get().await()
                .toObjects(SyncedMcpConfig::class.java, est)
            for (rm in remoteMcps) {
                val existing = localDb.mcpDao().getAllOnce().firstOrNull { it.id == rm.id }
                val remoteUpdated = rm.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                if (existing == null || remoteUpdated > existing.updatedAt) {
                    localDb.mcpDao().upsert(
                        McpServerEntity(
                            id = rm.id,
                            name = rm.name,
                            presetType = rm.presetType,
                            endpointUrl = rm.endpointUrl,
                            description = rm.description,
                            isEnabled = rm.enabled,
                            status = existing?.status ?: "disconnected",
                            discoveredToolsJson = existing?.discoveredToolsJson ?: "[]",
                            lastTestedAt = existing?.lastTestedAt ?: 0L,
                            createdAt = rm.createdAt?.toDate()?.time ?: remoteUpdated,
                            updatedAt = remoteUpdated
                        )
                    )
                }
            }

            // 5. Push/Pull AI provider configs (non-secret metadata)
            val localProviders = localDb.providerDao().getAllOnce()
            for (p in localProviders) {
                val pId = sanitizeDocId(p.id)
                val pRef = db.collection("users").document(uid)
                    .collection("providers").document(pId)
                currentPath = pRef.path
                val existingSnap = pRef.get().await()
                val pMap = mapOf(
                    "userId" to uid,
                    "name" to p.name.ifBlank { p.id }.take(100),
                    "providerType" to p.providerType.ifBlank { "openai" }.take(40),
                    "baseUrl" to p.baseUrl.take(500),
                    "defaultModel" to p.defaultModel.take(160),
                    "availableModelsCsv" to p.availableModelsCsv.take(50000),
                    "isEnabled" to p.isEnabled,
                    "requiresApiKey" to p.requiresApiKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (existingSnap.exists()) {
                    pRef.update(pMap).await()
                } else {
                    pRef.set(pMap).await()
                }
                syncedCount++
            }
            currentPath = "users/$uid/providers"
            val remoteProviders = db.collection("users").document(uid)
                .collection("providers").get().await()
                .toObjects(SyncedProviderConfig::class.java, est)
            val localProviderIds = localProviders.map { it.id }.toSet()
            for (rp in remoteProviders) {
                if (rp.id.isNotBlank() && rp.id !in localProviderIds) {
                    localDb.providerDao().upsert(
                        ProviderConfigEntity(
                            id = rp.id,
                            name = rp.name.ifBlank { rp.id },
                            providerType = rp.providerType.ifBlank { "openai" },
                            baseUrl = rp.baseUrl,
                            defaultModel = rp.defaultModel,
                            availableModelsCsv = rp.availableModelsCsv,
                            isEnabled = rp.isEnabled,
                            requiresApiKey = rp.requiresApiKey
                        )
                    )
                }
            }

            // 6. Push/Pull App Settings & AI Model Groups
            if (preferences != null) {
                val localPrefs = preferences.prefsFlow.first()
                val settingsRef = db.collection("users").document(uid)
                    .collection("settings").document("app")
                currentPath = settingsRef.path
                val remoteSettingsSnap = settingsRef.get().await()
                val remoteSettings = if (remoteSettingsSnap.exists()) {
                    remoteSettingsSnap.toObject(SyncedAppSettings::class.java, est)
                } else null
                val remoteSettingsTime = remoteSettings?.updatedAt?.toDate()?.time ?: 0L

                if (remoteSettings != null && (localPrefs.lastSyncAt == 0L || remoteSettingsTime > localPrefs.lastSyncAt)) {
                    preferences.applySyncedSettings(
                        languageCode = remoteSettings.language,
                        themeModeName = remoteSettings.themeMode,
                        selectedProviderId = remoteSettings.selectedProviderId,
                        selectedModelId = remoteSettings.selectedModelId,
                        linuxMode = remoteSettings.linuxMode,
                        remoteLinuxUrl = remoteSettings.remoteLinuxUrl,
                        modelGroupsJson = remoteSettings.modelGroupsJson,
                        desktopInstalled = remoteSettings.desktopInstalled
                    )
                } else {
                    val settingsMap = mapOf(
                        "userId" to uid,
                        "language" to localPrefs.language.code,
                        "themeMode" to localPrefs.themeMode.name,
                        "selectedProviderId" to localPrefs.selectedProviderId.take(64),
                        "selectedModelId" to localPrefs.selectedModelId.take(160),
                        "linuxMode" to if (localPrefs.linuxMode == "remote") "remote" else "local",
                        "remoteLinuxUrl" to localPrefs.remoteLinuxUrl.take(500),
                        "modelGroupsJson" to ModelGroup.encodeList(localPrefs.modelGroups).take(20000),
                        "desktopInstalled" to localPrefs.desktopInstalled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (remoteSettingsSnap.exists()) {
                        settingsRef.update(settingsMap).await()
                    } else {
                        settingsRef.set(settingsMap).await()
                    }
                }
                syncedCount++
            }

            // 7. Push/Pull client-side AES-256-GCM encrypted API keys & tokens
            if (keyVault != null) {
                val localSecrets = keyVault.allSecrets()
                for ((slot, plainSecret) in localSecrets) {
                    val encrypted = CloudVaultCrypto.encrypt(uid, plainSecret) ?: continue
                    val slotId = sanitizeDocId(slot)
                    val vaultRef = db.collection("users").document(uid)
                        .collection("encryptedVault").document(slotId)
                    currentPath = vaultRef.path
                    val existingSnap = vaultRef.get().await()
                    val vaultMap = mapOf(
                        "userId" to uid,
                        "cipherText" to encrypted.cipherText.take(8000),
                        "iv" to encrypted.iv.take(128),
                        "version" to encrypted.version,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (existingSnap.exists()) {
                        vaultRef.update(vaultMap).await()
                    } else {
                        vaultRef.set(vaultMap).await()
                    }
                    syncedCount++
                }

                currentPath = "users/$uid/encryptedVault"
                val remoteVault = db.collection("users").document(uid)
                    .collection("encryptedVault").get().await()
                    .toObjects(SyncedVaultEntry::class.java, est)
                for (entry in remoteVault) {
                    if (entry.id.isBlank()) continue
                    if (!keyVault.hasSecret(entry.id)) {
                        val decrypted = CloudVaultCrypto.decrypt(uid, entry.cipherText, entry.iv)
                        if (!decrypted.isNullOrBlank()) {
                            keyVault.setSecret(entry.id, decrypted)
                        }
                    }
                }
            }

            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun fetchLinkedDesktops(): Result<List<SyncedDevice>> {
        val db = getDb()
            ?: return Result.failure(IllegalStateException("Cloud discovery is unavailable on this device."))
        val uid = getAuth()?.currentUser?.uid
            ?: return Result.failure(IllegalStateException("กรุณาเข้าสู่ระบบบัญชี Google ก่อนเพื่อค้นหาคอม"))
        val path = "users/$uid/devices"
        return try {
            val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val devices = db.collection("users").document(uid)
                .collection("devices").get().await()
                .toObjects(SyncedDevice::class.java, est)
                .filter { it.platform.equals("windows", true) || it.platform.equals("macos", true) || it.platform.equals("linux", true) || it.platform.isBlank() }
                .sortedByDescending { it.lastSeenAt?.toDate()?.time ?: 0L }
            Result.success(devices)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversationRemote(conversationId: String): Result<Unit> {
        val db = getDb() ?: return Result.success(Unit)
        val uid = getAuth()?.currentUser?.uid ?: return Result.success(Unit)
        val docId = sanitizeDocId(conversationId)
        val path = "users/$uid/conversations/$docId"
        return try {
            val msgs = db.collection("users").document(uid)
                .collection("conversations").document(docId)
                .collection("messages").get().await()
            for (m in msgs.documents) {
                m.reference.delete().await()
            }
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
