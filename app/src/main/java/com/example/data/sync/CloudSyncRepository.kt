package com.example.data.sync

import android.content.Context
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.data.local.McpServerEntity
import com.example.data.local.MessageEntity
import com.example.data.local.OmniDatabase
import com.example.data.local.SkillEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Syncs non-secret user data (conversations, messages, skills, and MCP metadata)
 * between offline-first Room storage and the named Cloud Firestore database.
 * API keys, MCP tokens, and Linux tokens are NEVER uploaded.
 */
class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val localDb: OmniDatabase
) {
    constructor(context: Context, localDb: OmniDatabase) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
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
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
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
                        msgRef.update(updateMap).await()
                    } else {
                        val createMap = mutableMapOf<String, Any?>(
                            "userId" to uid,
                            "conversationId" to convId,
                            "role" to safeRole,
                            "content" to msg.content.take(20000),
                            "toolName" to msg.toolName?.take(100),
                            "codeLanguage" to msg.codeLanguage?.take(40),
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

            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteConversationRemote(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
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
