package com.example.chwtracker.data

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChwDatabaseMigration56Test {
    @Test
    fun migrationPreservesLegacyWorkforceRowsAndCreatesProjectScopedIndexes() {
        val context = RuntimeEnvironment.getApplication()
        val name = "migration_5_6_test.db"
        context.deleteDatabase(name)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE teams (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, archivedAt INTEGER)")
                    db.execSQL("CREATE TABLE work_groups (id INTEGER PRIMARY KEY NOT NULL, name TEXT NOT NULL, createdAt INTEGER NOT NULL, endedAt INTEGER)")
                    db.execSQL("CREATE TABLE attendance (id INTEGER PRIMARY KEY NOT NULL, workerId INTEGER NOT NULL, workDate TEXT NOT NULL, status TEXT NOT NULL, recordedAt INTEGER NOT NULL, note TEXT)")
                    db.execSQL("CREATE TABLE daily_plans (id INTEGER PRIMARY KEY NOT NULL, planDate TEXT NOT NULL, kind TEXT NOT NULL, createdAt INTEGER NOT NULL, finalizedAt INTEGER)")
                    db.execSQL("CREATE UNIQUE INDEX index_attendance_workerId_workDate ON attendance(workerId, workDate)")
                    db.execSQL("CREATE INDEX index_attendance_workDate ON attendance(workDate)")
                    db.execSQL("CREATE UNIQUE INDEX index_daily_plans_planDate_kind ON daily_plans(planDate, kind)")
                    db.execSQL("INSERT INTO teams(id,name,createdAt) VALUES (1,'Legacy team',100)")
                    db.execSQL("INSERT INTO work_groups(id,name,createdAt) VALUES (2,'Legacy group',200)")
                    db.execSQL("INSERT INTO attendance(id,workerId,workDate,status,recordedAt) VALUES (3,7,'2026-01-01','PRESENT',300)")
                    db.execSQL("INSERT INTO daily_plans(id,planDate,kind,createdAt) VALUES (4,'2026-01-01','ORIGINAL',400)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    error("Fixture must start at schema version 5")
                }
            }).build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val db = helper.writableDatabase
            MIGRATION_5_6.migrate(db)
            assertColumnExists(db, "teams", "projectId")
            assertColumnExists(db, "work_groups", "projectId")
            assertColumnExists(db, "attendance", "projectId")
            assertColumnExists(db, "daily_plans", "projectId")
            assertEquals(1, count(db, "teams"))
            assertEquals(1, count(db, "work_groups"))
            assertEquals(1, count(db, "attendance"))
            assertEquals(1, count(db, "daily_plans"))
            assertTrue(hasIndex(db, "attendance", "index_attendance_projectId_workerId_workDate"))
            assertTrue(hasIndex(db, "daily_plans", "index_daily_plans_projectId_planDate_kind"))
            assertTrue(hasIndex(db, "teams", "index_teams_projectId"))
            assertTrue(hasIndex(db, "work_groups", "index_work_groups_projectId"))
            db.query("SELECT projectId FROM attendance WHERE id=3").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertTrue(cursor.isNull(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }

    private fun count(db: SupportSQLiteDatabase, table: String): Int =
        db.query("SELECT COUNT(*) FROM $table").use { cursor ->
            check(cursor.moveToFirst())
            cursor.getInt(0)
        }

    private fun assertColumnExists(db: SupportSQLiteDatabase, table: String, column: String) {
        val found = db.query("PRAGMA table_info('$table')").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            var exists = false
            while (cursor.moveToNext()) if (cursor.getString(nameIndex) == column) exists = true
            exists
        }
        assertTrue("$table.$column must exist after migration", found)
    }

    private fun hasIndex(db: SupportSQLiteDatabase, table: String, expected: String): Boolean =
        db.query("PRAGMA index_list('$table')").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            var found = false
            while (cursor.moveToNext()) if (cursor.getString(nameIndex) == expected) found = true
            found
        }
}
