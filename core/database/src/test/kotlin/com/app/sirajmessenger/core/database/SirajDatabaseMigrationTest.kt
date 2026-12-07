package com.app.sirajmessenger.core.database

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * M-02 fix: Executes SirajDatabase migrations against a recording SupportSQLiteDatabase proxy
 * and verifies that emitted ALTER TABLE statements match declared Room @Entity fields with
 * zero destructive DDL.
 */
class SirajDatabaseMigrationTest {

    private fun recordMigrationSql(block: (SupportSQLiteDatabase) -> Unit): List<String> {
        val executed = mutableListOf<String>()
        val proxy = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executed.add(args[0].toString().trim())
            }
            when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        } as SupportSQLiteDatabase
        block(proxy)
        return executed
    }

    @Test
    fun databaseMigrationsEmitExpectedAdditiveDdlMatchingRoomEntities() {
        assertEquals(1, SirajDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, SirajDatabase.MIGRATION_1_2.endVersion)
        assertEquals(2, SirajDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, SirajDatabase.MIGRATION_2_3.endVersion)

        val sql12 = recordMigrationSql { SirajDatabase.MIGRATION_1_2.migrate(it) }
        val sql23 = recordMigrationSql { SirajDatabase.MIGRATION_2_3.migrate(it) }
        val allSql = sql12 + sql23

        assertEquals(1, sql12.size)
        assertEquals(4, sql23.size)

        // Verify zero destructive SQL in any migration
        allSql.forEach { stmt ->
            val upper = stmt.uppercase()
            assertFalse("Destructive DROP detected: $stmt", upper.contains("DROP TABLE"))
            assertFalse("Destructive DELETE detected: $stmt", upper.contains("DELETE FROM"))
        }

        // Verify migrated columns actually exist on the Room @Entity classes
        val msgFields = MessageEntity::class.java.declaredFields.map { it.name }.toSet()
        val convFields = ConversationEntity::class.java.declaredFields.map { it.name }.toSet()
        val postFields = CommunityPostEntity::class.java.declaredFields.map { it.name }.toSet()

        assertTrue(sql12.any { it.contains("ALTER TABLE messages ADD COLUMN attachmentJson") })
        assertTrue("attachmentJson missing from MessageEntity", "attachmentJson" in msgFields)

        assertTrue(sql23.any { it.contains("ALTER TABLE conversations ADD COLUMN isGroup") })
        assertTrue(sql23.any { it.contains("ALTER TABLE conversations ADD COLUMN groupInfoJson") })
        assertTrue("isGroup missing from ConversationEntity", "isGroup" in convFields)
        assertTrue("groupInfoJson missing from ConversationEntity", "groupInfoJson" in convFields)

        assertTrue(sql23.any { it.contains("ALTER TABLE community_posts ADD COLUMN audience") })
        assertTrue(sql23.any { it.contains("ALTER TABLE community_posts ADD COLUMN commentsJson") })
        assertTrue("audience missing from CommunityPostEntity", "audience" in postFields)
        assertTrue("commentsJson missing from CommunityPostEntity", "commentsJson" in postFields)
    }
}
