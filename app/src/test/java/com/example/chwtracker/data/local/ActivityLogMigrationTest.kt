package com.example.chwtracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.chwtracker.data.local.entity.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The v3 ActivityLog entity copied from the actual version-3 Room model on main. */
@Entity(
    tableName = "activity_logs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId", "timestampMillis"]),
        Index(value = ["projectId", "actionType"])
    ]
)
data class LegacyV3ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val actionType: String,
    val affectedEntityType: String,
    val affectedEntityId: Long? = null,
    val affectedCode: String,
    val details: String = "",
    val timestampMillis: Long
)

/**
 * Room itself creates this complete v3 database from the v3 entities, so opening
 * it with the v4 database exercises the real Room migration and post-migration
 * schema validation rather than a hand-written partial SQLite fixture.
 */
@Database(
    entities = [
        ProjectEntity::class, ServiceLevelEntity::class, ServiceZoneEntity::class,
        TowerEntity::class, FloorEntity::class, UnitEntity::class, RoomEntity::class,
        UnitFcuEntity::class, ServiceEquipmentEntity::class, WorkStageEntity::class,
        TeamEntity::class, WorkerEntity::class, WorkerAssignmentEntity::class,
        LegacyV3ActivityLogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LegacyV3Database : RoomDatabase()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ActivityLogMigrationTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val databaseName = "activity-log-migration-v3-test.db"

    @After
    fun cleanUp() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrationPreservesHistoryAndRoomValidatesTheCompleteV5Schema() {
        context.deleteDatabase(databaseName)

        // Create a complete v3 database through Room using the historical v3 entities.
        val legacy = Room.databaseBuilder(context, LegacyV3Database::class.java, databaseName).build()
        legacy.openHelper.writableDatabase.apply {
            execSQL(
                """INSERT INTO projects
                    (id, projectCode, projectName, clientName, consultantName, contractorName, location, isActive, createdAtMillis, updatedAtMillis)
                   VALUES (77, 'P-77', 'Legacy project', '', '', '', '', 1, 1, 1)"""
            )
            execSQL(
                """INSERT INTO activity_logs
                    (id, projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
                   VALUES (1, 77, 'PROJECT_CREATE', 'PROJECT', 77, 'P-77', 'old history', 100)"""
            )
            execSQL(
                """INSERT INTO activity_logs
                    (id, projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
                   VALUES (2, 77, 'STRUCTURE_ADD', 'UNIT', 9, 'UNIT-9', 'another old event', 200)"""
            )
        }
        legacy.close()

        // Room runs both migrations and validates every table, column, FK and index
        // against the complete current v5 @Database declaration when opening.
        val upgraded = Room.databaseBuilder(context, ChwAppDatabase::class.java, databaseName)
            .addMigrations(ChwAppDatabase.MIGRATION_3_4, ChwAppDatabase.MIGRATION_4_5)
            .build()
        try {
            val db = upgraded.openHelper.writableDatabase
            db.query("PRAGMA foreign_key_list(activity_logs)").use { cursor ->
                assertEquals("activity_logs must not retain a project FK", 0, cursor.count)
            }
            db.query("SELECT projectCategory FROM projects WHERE id = 77").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("RESIDENTIAL", cursor.getString(0))
            }
            db.query("SELECT COUNT(*) FROM activity_logs WHERE projectId = 77").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(2, cursor.getInt(0))
            }
            db.execSQL(
                """INSERT INTO activity_logs
                    (projectId, actionType, affectedEntityType, affectedEntityId, affectedCode, details, timestampMillis)
                   VALUES (77, 'PROJECT_DELETE', 'PROJECT', 77, 'P-77', 'deleted', 300)"""
            )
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
            upgraded.close()
        }
    }
}