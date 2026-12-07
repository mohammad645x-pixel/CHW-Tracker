package com.example.chwtracker.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActivityLogMigrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val databaseName = "activity-log-historical-v3-test.db"

    @After
    fun cleanUp() {
        context.deleteDatabase(databaseName)
    }

    private fun seedV3(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            """INSERT INTO projects
                (id, projectCode, projectName, clientName, consultantName, contractorName, location, isActive, createdAtMillis, updatedAtMillis)
               VALUES (77, 'P-77', 'Legacy residential', '', '', '', '', 1, 10, 20)"""
        )
        db.execSQL(
            """INSERT INTO projects
                (id, projectCode, projectName, clientName, consultantName, contractorName, location, isActive, createdAtMillis, updatedAtMillis)
               VALUES (88, 'P-88', 'Legacy service', '', '', '', '', 1, 30, 40)"""
        )
        db.execSQL("INSERT INTO service_levels (id, projectId, levelCode, levelName, sortOrder) VALUES (11, 88, 'GF', 'Ground Floor', 0)")
        db.execSQL("INSERT INTO service_zones (id, projectId, serviceLevelId, zoneCode, zoneName, description) VALUES (21, 88, 11, 'GF-01', '', '')")
        db.execSQL(
            """INSERT INTO activity_logs
                (id, projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
               VALUES (1, 77, 'PROJECT_CREATE', 'PROJECT', 77, 'P-77', 'v3 history', 100)"""
        )
        db.execSQL(
            """INSERT INTO activity_logs
                (id, projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
               VALUES (2, 88, 'PROJECT_CREATE', 'PROJECT', 88, 'P-88', 'service history', 200)"""
        )
    }

    @Test
    fun migration3To4CopiesActivityHistoryAndRemovesProjectForeignKey() {
        val helper = HistoricalMigrationFixture.open(3, "historical-schema-v3.sql", databaseName)
        try {
            val db = helper.writableDatabase
            seedV3(db)

            ChwAppDatabase.MIGRATION_3_4.migrate(db)

            db.query("PRAGMA foreign_key_list(activity_logs)").use { cursor ->
                assertEquals("v4 activity_logs must not cascade with project deletion", 0, cursor.count)
            }
            db.query("SELECT id, projectId, actionType, details, timestampMillis FROM activity_logs ORDER BY id").use { cursor ->
                assertEquals(2, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals(1L, cursor.getLong(0))
                assertEquals(77L, cursor.getLong(1))
                assertEquals("PROJECT_CREATE", cursor.getString(2))
                assertEquals("v3 history", cursor.getString(3))
                assertEquals(100L, cursor.getLong(4))
                assertTrue(cursor.moveToNext())
                assertEquals(88L, cursor.getLong(1))
                assertEquals("service history", cursor.getString(3))
            }
            db.query("SELECT name FROM sqlite_master WHERE type='index' AND name LIKE 'index_activity_logs_%'").use {
                assertEquals(2, it.count)
            }
        } finally {
            helper.close()
        }
    }

    @Test
    fun completeV3ToV6ChainValidatesRoomSchemaAndPreservesHistoryAfterProjectDeletion() {
        val legacy = HistoricalMigrationFixture.open(3, "historical-schema-v3.sql", databaseName)
        try {
            seedV3(legacy.writableDatabase)
        } finally {
            legacy.close()
        }

        val upgraded = Room.databaseBuilder(context, ChwAppDatabase::class.java, databaseName)
            .addMigrations(ChwAppDatabase.MIGRATION_3_4, ChwAppDatabase.MIGRATION_4_5, ChwAppDatabase.MIGRATION_5_6)
            .build()
        try {
            val db = upgraded.openHelper.writableDatabase

            // Opening ChwAppDatabase validates every final v6 table, column, index and FK.
            db.query("PRAGMA user_version").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(6, cursor.getInt(0))
            }
            db.query("SELECT projectCode, projectCategory FROM projects ORDER BY id").use { cursor ->
                assertEquals(2, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("P-77", cursor.getString(0))
                assertEquals("RESIDENTIAL", cursor.getString(1))
                assertTrue(cursor.moveToNext())
                assertEquals("P-88", cursor.getString(0))
                assertEquals("SERVICE", cursor.getString(1))
            }
            db.query("SELECT COUNT(*) FROM activity_logs").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }

            db.delete("projects", "id = ?", arrayOf(77))
            db.query("SELECT actionType, details FROM activity_logs WHERE projectId = 77").use { cursor ->
                assertEquals("Activity history must survive project deletion after v3→v4", 1, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("PROJECT_CREATE", cursor.getString(0))
                assertEquals("v3 history", cursor.getString(1))
            }
        } finally {
            upgraded.close()
        }
    }
}
