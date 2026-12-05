package com.example.chwtracker.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises MIGRATION_3_4 against Android's SQLite engine using the v3 table
 * shapes and representative pre-existing rows. Room schema validation remains
 * covered by the normal assemble task; this test focuses on data preservation,
 * nullable backfill, indexes, and the new work-item foreign keys.
 */
@RunWith(AndroidJUnit4::class)
class ChwDatabaseMigration34Test {

    @Test
    fun migrationPreservesExistingRowsAndAddsScopedReferencesSafely() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "migration_3_4_instrumentation_test.db"
        context.deleteDatabase(databaseName)

        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE work_items (id INTEGER PRIMARY KEY NOT NULL)")
                    db.execSQL(
                        """
                        CREATE TABLE planned_assignments (
                            id INTEGER PRIMARY KEY NOT NULL,
                            planId INTEGER NOT NULL,
                            locationId INTEGER NOT NULL,
                            workGroupId INTEGER,
                            workType TEXT NOT NULL,
                            stageKey TEXT NOT NULL,
                            createdAt INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        CREATE TABLE worker_assignments (
                            id INTEGER PRIMARY KEY NOT NULL,
                            workerId INTEGER NOT NULL,
                            workGroupId INTEGER,
                            locationId INTEGER NOT NULL,
                            workType TEXT NOT NULL,
                            stageKey TEXT NOT NULL,
                            startedAt INTEGER NOT NULL,
                            endedAt INTEGER
                        )
                        """.trimIndent()
                    )
                    db.execSQL("INSERT INTO work_items(id) VALUES (10)")
                    db.execSQL(
                        "INSERT INTO planned_assignments(id, planId, locationId, workGroupId, workType, stageKey, createdAt) " +
                            "VALUES (20, 3, 4, NULL, 'FCU', 'INSTALLATION', 1000)"
                    )
                    db.execSQL(
                        "INSERT INTO worker_assignments(id, workerId, workGroupId, locationId, workType, stageKey, startedAt, endedAt) " +
                            "VALUES (30, 7, NULL, 4, 'FCU', 'INSTALLATION', 1100, NULL)"
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    error("Test fixture must start at database version 3")
                }

                override fun onConfigure(db: SupportSQLiteDatabase) {
                    db.setForeignKeyConstraintsEnabled(true)
                }
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase

            MIGRATION_3_4.migrate(db)

            db.query("SELECT planId, locationId, stageKey, workItemId FROM planned_assignments WHERE id = 20").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(3L, cursor.getLong(0))
                assertEquals(4L, cursor.getLong(1))
                assertEquals("INSTALLATION", cursor.getString(2))
                assertTrue(cursor.isNull(3))
            }
            db.query("SELECT workerId, locationId, stageKey, workItemId FROM worker_assignments WHERE id = 30").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(7L, cursor.getLong(0))
                assertEquals(4L, cursor.getLong(1))
                assertEquals("INSTALLATION", cursor.getString(2))
                assertTrue(cursor.isNull(3))
            }

            assertTrue(hasIndex(db, "planned_assignments", "index_planned_assignments_workItemId"))
            assertTrue(hasIndex(db, "worker_assignments", "index_worker_assignments_workItemId"))
            assertTrue(hasForeignKeyToWorkItems(db, "planned_assignments"))
            assertTrue(hasForeignKeyToWorkItems(db, "worker_assignments"))

            db.execSQL(
                "INSERT INTO planned_assignments(id, planId, locationId, workType, stageKey, createdAt, workItemId) " +
                    "VALUES (21, 3, 4, 'FCU', 'INSTALLATION', 1200, 10)"
            )
            db.execSQL(
                "INSERT INTO worker_assignments(id, workerId, locationId, workType, stageKey, startedAt, workItemId) " +
                    "VALUES (31, 7, 4, 'FCU', 'INSTALLATION', 1200, 10)"
            )

            var plannedForeignKeyRejected = false
            try {
                db.execSQL(
                    "INSERT INTO planned_assignments(id, planId, locationId, workType, stageKey, createdAt, workItemId) " +
                        "VALUES (22, 3, 4, 'FCU', 'INSTALLATION', 1300, 999)"
                )
            } catch (_: SQLiteConstraintException) {
                plannedForeignKeyRejected = true
            }
            assertTrue("planned_assignments must reject an unknown workItemId", plannedForeignKeyRejected)

            var workerForeignKeyRejected = false
            try {
                db.execSQL(
                    "INSERT INTO worker_assignments(id, workerId, locationId, workType, stageKey, startedAt, workItemId) " +
                        "VALUES (32, 7, 4, 'FCU', 'INSTALLATION', 1300, 999)"
                )
            } catch (_: SQLiteConstraintException) {
                workerForeignKeyRejected = true
            }
            assertTrue("worker_assignments must reject an unknown workItemId", workerForeignKeyRejected)

            db.query("SELECT COUNT(*) FROM planned_assignments WHERE id IN (20, 21)").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
            db.query("SELECT COUNT(*) FROM worker_assignments WHERE id IN (30, 31)").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(databaseName)
        }
    }

    private fun hasIndex(db: SupportSQLiteDatabase, table: String, expectedName: String): Boolean =
        db.query("PRAGMA index_list('$table')").use { cursor ->
            val nameColumn = cursor.getColumnIndex("name")
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(nameColumn) == expectedName) found = true
            }
            found
        }

    private fun hasForeignKeyToWorkItems(db: SupportSQLiteDatabase, table: String): Boolean =
        db.query("PRAGMA foreign_key_list('$table')").use { cursor ->
            val tableColumn = cursor.getColumnIndex("table")
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(tableColumn) == "work_items") found = true
            }
            found
        }
}
