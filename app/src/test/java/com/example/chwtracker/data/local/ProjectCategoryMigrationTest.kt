package com.example.chwtracker.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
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
class ProjectCategoryMigrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val databaseName = "project-category-migration-v4-test.db"
    private var helper: SupportSQLiteOpenHelper? = null

    @After
    fun cleanUp() {
        helper?.close()
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrationAddsCategoryAndPreservesExistingProjectAndServiceRecords() {
        context.deleteDatabase(databaseName)
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE projects (id INTEGER PRIMARY KEY NOT NULL, projectCode TEXT NOT NULL, projectName TEXT NOT NULL, clientName TEXT NOT NULL, consultantName TEXT NOT NULL, contractorName TEXT NOT NULL, location TEXT NOT NULL, isActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE service_zones (id INTEGER PRIMARY KEY NOT NULL, projectId INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE service_equipment (id INTEGER PRIMARY KEY NOT NULL, projectId INTEGER NOT NULL)")
                    db.execSQL("INSERT INTO projects VALUES (101, 'RES-101', 'Residential legacy', '', '', '', '', 1, 10, 20)")
                    db.execSQL("INSERT INTO projects VALUES (202, 'SRV-202', 'Service legacy', '', '', '', '', 1, 30, 40)")
                    db.execSQL("INSERT INTO service_zones VALUES (1, 202)")
                    db.execSQL("INSERT INTO service_equipment VALUES (2, 202)")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }).build()
        helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        val db = helper!!.writableDatabase

        ChwAppDatabase.MIGRATION_4_5.migrate(db)

        db.query("SELECT projectCode, projectName, projectCategory, createdAtMillis FROM projects ORDER BY id").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("RES-101", cursor.getString(0))
            assertEquals("Residential legacy", cursor.getString(1))
            assertEquals("RESIDENTIAL", cursor.getString(2))
            assertEquals(10L, cursor.getLong(3))
            assertTrue(cursor.moveToNext())
            assertEquals("SRV-202", cursor.getString(0))
            assertEquals("Service legacy", cursor.getString(1))
            assertEquals("SERVICE", cursor.getString(2))
            assertEquals(30L, cursor.getLong(3))
        }
        db.query("SELECT COUNT(*) FROM service_zones WHERE projectId = 202").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM service_equipment WHERE projectId = 202").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
    }
}
