package com.example.chwtracker.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectCategoryMigrationTest {
    private val databaseName = "project-category-historical-v4-test.db"
    private var helper: androidx.sqlite.db.SupportSQLiteOpenHelper? = null

    @After
    fun cleanUp() {
        helper?.close()
        HistoricalMigrationFixture.delete(databaseName)
    }

    @Test
    fun migration4To5AddsCategoryAndPreservesCompleteHistoricalProjectData() {
        helper = HistoricalMigrationFixture.open(4, "historical-schema-v4.sql", databaseName)
        val db: SupportSQLiteDatabase = helper!!.writableDatabase

        db.execSQL(
            """INSERT INTO projects
                (id, projectCode, projectName, clientName, consultantName, contractorName, location, isActive, createdAtMillis, updatedAtMillis)
               VALUES (101, 'RES-101', 'Residential legacy', 'Client R', 'Consultant R', 'Contractor R', 'Abu Dhabi', 1, 10, 20)"""
        )
        db.execSQL(
            """INSERT INTO projects
                (id, projectCode, projectName, clientName, consultantName, contractorName, location, isActive, createdAtMillis, updatedAtMillis)
               VALUES (202, 'SRV-202', 'Service legacy', 'Client S', 'Consultant S', 'Contractor S', 'Reem Island', 1, 30, 40)"""
        )
        db.execSQL("INSERT INTO service_levels (id, projectId, levelCode, levelName, sortOrder) VALUES (12, 202, 'GF', 'Ground Floor', 0)")
        db.execSQL("INSERT INTO service_zones (id, projectId, serviceLevelId, zoneCode, zoneName, description) VALUES (22, 202, 12, 'GF-01', 'Plant room', 'Legacy zone')")

        db.query("PRAGMA foreign_key_list(activity_logs)").use {
            assertEquals("v4 ActivityLog must already be project-independent", 0, it.count)
        }
        ChwAppDatabase.MIGRATION_4_5.migrate(db)

        db.query("SELECT projectCode, projectName, clientName, location, projectCategory, createdAtMillis FROM projects ORDER BY id").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("RES-101", cursor.getString(0))
            assertEquals("Residential legacy", cursor.getString(1))
            assertEquals("Client R", cursor.getString(2))
            assertEquals("Abu Dhabi", cursor.getString(3))
            assertEquals("RESIDENTIAL", cursor.getString(4))
            assertEquals(10L, cursor.getLong(5))
            assertTrue(cursor.moveToNext())
            assertEquals("SRV-202", cursor.getString(0))
            assertEquals("Service legacy", cursor.getString(1))
            assertEquals("Client S", cursor.getString(2))
            assertEquals("Reem Island", cursor.getString(3))
            assertEquals("SERVICE", cursor.getString(4))
            assertEquals(30L, cursor.getLong(5))
        }
        db.query("SELECT zoneCode, zoneName, description FROM service_zones WHERE id = 22").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("GF-01", cursor.getString(0))
            assertEquals("Plant room", cursor.getString(1))
            assertEquals("Legacy zone", cursor.getString(2))
        }
        db.query("PRAGMA foreign_key_check").use {
            assertEquals("Historical FK relationships must remain valid", 0, it.count)
        }
    }
}
