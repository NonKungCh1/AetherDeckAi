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
        if (existingProviders.isEmpty()) {
            providerDao().upsertAll(OmniSeeds.defaultProviders())
        } else {
            existingProviders.firstOrNull { it.id == "gemini" }?.let { gemini ->
                val deprecated = setOf("gemini-2.0-flash", "gemini-1.5-pro", "gemini-1.5-flash")
                val needsUpgrade = gemini.defaultModel in deprecated ||
                    gemini.availableModelsCsv.contains("gemini-2.0-flash") ||
                    gemini.availableModelsCsv.contains("gemini-1.5-")
                if (needsUpgrade) {
                    val fresh = OmniSeeds.defaultProviders().first { it.id == "gemini" }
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
        if (skillDao().getAllOnce().isEmpty()) {
            skillDao().upsertAll(OmniSeeds.defaultSkills())
        }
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
