package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ProviderConfigEntity::class,
        McpServerEntity::class,
        SkillEntity::class,
        LinuxLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class OmniDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun providerDao(): ProviderDao
    abstract fun mcpDao(): McpDao
    abstract fun skillDao(): SkillDao
    abstract fun linuxLogDao(): LinuxLogDao

    suspend fun ensureSeeded() {
        val existingProviders = providerDao().getAllOnce()
        val defaults = OmniSeeds.defaultProviders()
        if (existingProviders.isEmpty()) {
            providerDao().upsertAll(defaults)
        } else {
            val existingIds = existingProviders.map { it.id }.toSet()
            val missing = defaults.filter { it.id !in existingIds }
            if (missing.isNotEmpty()) {
                providerDao().upsertAll(missing)
            }
            existingProviders.firstOrNull { it.id == "gemini" }?.let { gemini ->
                val deprecated = setOf("gemini-2.0-flash", "gemini-1.5-pro", "gemini-1.5-flash")
                val needsUpgrade = gemini.defaultModel in deprecated ||
                    gemini.availableModelsCsv.contains("gemini-2.0-flash") ||
                    gemini.availableModelsCsv.contains("gemini-1.5-")
                if (needsUpgrade) {
                    val fresh = defaults.first { it.id == "gemini" }
                    providerDao().upsert(
                        gemini.copy(
                            baseUrl = fresh.baseUrl,
                            defaultModel = if (gemini.defaultModel in deprecated) fresh.defaultModel else gemini.defaultModel,
                            availableModelsCsv = fresh.availableModelsCsv
                        )
                    )
                }
            }
        }
        if (mcpDao().getAllOnce().isEmpty()) {
            mcpDao().upsertAll(OmniSeeds.defaultMcpServers())
        }
        // Remove pre-bundled built-in skills so users manage their own skills cleanly
        skillDao().deleteBuiltIn()
    }

    companion object {
        @Volatile
        private var INSTANCE: OmniDatabase? = null

        fun getInstance(context: Context): OmniDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniDatabase::class.java,
                    "omniai_local.db"
                ).build().also { db ->
                    INSTANCE = db
                    CoroutineScope(Dispatchers.IO).launch { db.ensureSeeded() }
                }
            }
        }
    }
}
