package com.app.sirajmessenger.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Milestone 15: Verifies SirajDatabase schema version progression and migration chain integrity.
 */
class SirajDatabaseMigrationTest {

    @Test
    fun databaseMigrationsCoverSchemaV1ThroughV3Continuously() {
        assertEquals(1, SirajDatabase.MIGRATION_1_2.startVersion)
        assertEquals(2, SirajDatabase.MIGRATION_1_2.endVersion)
        assertEquals(2, SirajDatabase.MIGRATION_2_3.startVersion)
        assertEquals(3, SirajDatabase.MIGRATION_2_3.endVersion)
        assertNotNull(SirajDatabase.MIGRATION_1_2)
        assertNotNull(SirajDatabase.MIGRATION_2_3)
    }
}
