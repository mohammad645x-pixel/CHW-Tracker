package com.example.chwtracker.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActivityLogMigrationTest {
    @Test
    fun migrationPreservesAllRowsAndRemovesProjectCascadeForeignKey() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE projects (id INTEGER PRIMARY KEY NOT NULL)")
                    db.execSQL(
                        """CREATE TABLE activity_logs (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            projectId INTEGER NOT NULL,
                            actionType TEXT NOT NULL,
                            affectedEntityType TEXT NOT NULL,
                            affectedEntityId INTEGER,
                            affectedCode TEXT NOT NULL,
                            details TEXT NOT NULL,
                            timestampMillis INTEGER NOT NULL,
                            FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE CASCADE
                        )"""
                    )
                    db.execSQL("CREATE INDEX index_activity_logs_projectId_timestampMillis ON activity_logs(projectId, timestampMillis)")
                    db.execSQL("CREATE INDEX index_activity_logs_projectId_actionType ON activity_logs(projectId, actionType)")
                    db.execSQL("INSERT INTO projects(id) VALUES (77)")
                    db.execSQL(
                        """INSERT INTO activity_logs
                            (id, projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
                           VALUES (1, 77, 'PROJECT_CREATE', 'PROJECT', 77, 'P-77', 'old history', 100)"""
                    )
                    db.execSQL(
                        """INSERT INTO activity_logs
                            (id, projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
                           VALUES (2, 77, 'STRUCTURE_ADD', 'UNIT', 9, 'UNIT-9', 'another old event', 200)"""
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        try {
            val db = helper.writableDatabase
            ChwAppDatabase.MIGRATION_3_4.migrate(db)

            db.query("PRAGMA foreign_key_list(activity_logs)").use { cursor ->
                assertEquals("activity_logs must not retain a project FK", 0, cursor.count)
            }
            db.query("SELECT COUNT(*) FROM activity_logs WHERE projectId = 77").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
            db.execSQL("INSERT INTO activity_logs (projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis) VALUES (77, 'PROJECT_DELETE', 'PROJECT', 77, 'P-77', 'deleted', 300)")
            db.delete("projects", "id = ?", arrayOf(77))
            db.query("SELECT actionType FROM activity_logs WHERE projectId = 77 ORDER BY id").use { cursor ->
                assertEquals(3, cursor.count)
                assertTrue(cursor.moveToFirst())
                assertEquals("PROJECT_CREATE", cursor.getString(0))
                assertTrue(cursor.moveToNext())
                assertEquals("STRUCTURE_ADD", cursor.getString(0))
                assertTrue(cursor.moveToNext())
                assertEquals("PROJECT_DELETE", cursor.getString(0))
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_activity_logs_%'").use { cursor ->
                assertEquals(2, cursor.count)
            }
        } finally {
            helper.close()
        }
    }
}
