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
        if (providerDao().getAllOnce().isEmpty()) {
            providerDao().upsertAll(OmniSeeds.defaultProviders())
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
