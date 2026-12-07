package com.app.sirajmessenger.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        OutboxMessageEntity::class,
        CommunityPostEntity::class,
        BlockedHandleEntity::class,
        SafetyReportEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class SirajDatabase : RoomDatabase() {
    abstract fun conversationDao(): SirajConversationDao
    abstract fun messageDao(): SirajMessageDao
    abstract fun outboxDao(): SirajOutboxDao
    abstract fun communityDao(): SirajCommunityDao
    abstract fun safetyDao(): SirajSafetyDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN attachmentJson TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE conversations ADD COLUMN isGroup INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE conversations ADD COLUMN groupInfoJson TEXT")
                db.execSQL("ALTER TABLE community_posts ADD COLUMN audience TEXT NOT NULL DEFAULT 'PUBLIC'")
                db.execSQL("ALTER TABLE community_posts ADD COLUMN commentsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        @Volatile
        private var instance: SirajDatabase? = null

        fun getInstance(context: Context): SirajDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SirajDatabase::class.java,
                    "siraj_v5.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
        }
    }
}
