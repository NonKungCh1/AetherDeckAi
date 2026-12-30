package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        ProviderConfigEntity::class,
        McpServerEntity::class,
        SkillEntity::class,
        LinuxLogEntity::class
    ],
    version = 2,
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
        seedMutex.withLock {
            runCatching {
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
                    existingProviders.forEach { existing ->
                        val catalog = ModelCatalog.catalogForProvider(existing.id)
                        if (catalog.isNotEmpty()) {
                            val merged = ModelCatalog.mergeCsv(existing.availableModelsCsv, catalog)
                            if (merged != existing.availableModelsCsv) {
                                providerDao().upsert(existing.copy(availableModelsCsv = merged))
                            }
                        }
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
                                    availableModelsCsv = ModelCatalog.mergeCsv(fresh.availableModelsCsv, ModelCatalog.GEMINI_MODELS)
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
            }.onFailure { e ->
                Log.e("OmniDatabase", "ensureSeeded failed safely", e)
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: OmniDatabase? = null
        private val seedMutex = Mutex()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN workedSeconds INTEGER")
                db.execSQL("ALTER TABLE messages ADD COLUMN statusSummary TEXT")
            }
        }

        fun getInstance(context: Context): OmniDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniDatabase::class.java,
                    "omniai_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { db -> INSTANCE = db }
            }
        }
    }
}
