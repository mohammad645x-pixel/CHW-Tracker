package com.example.chwtracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.chwtracker.data.local.dao.AttendanceDao
import com.example.chwtracker.data.local.dao.ActivityLogDao
import com.example.chwtracker.data.local.dao.PeopleDao
import com.example.chwtracker.data.local.dao.ProjectDao
import com.example.chwtracker.data.local.dao.StructureDao
import com.example.chwtracker.data.local.dao.WorkStageDao
import com.example.chwtracker.data.local.entity.WorkerAttendanceEntity
import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.FloorEntity
import com.example.chwtracker.data.local.entity.ProjectEntity
import com.example.chwtracker.data.local.entity.RoomEntity
import com.example.chwtracker.data.local.entity.ServiceEquipmentEntity
import com.example.chwtracker.data.local.entity.ServiceLevelEntity
import com.example.chwtracker.data.local.entity.ServiceZoneEntity
import com.example.chwtracker.data.local.entity.TeamEntity
import com.example.chwtracker.data.local.entity.TowerEntity
import com.example.chwtracker.data.local.entity.UnitEntity
import com.example.chwtracker.data.local.entity.UnitFcuEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity
import com.example.chwtracker.data.local.entity.WorkerAssignmentEntity
import com.example.chwtracker.data.local.entity.WorkerEntity

@Database(
    entities = [
        ProjectEntity::class,
        ServiceLevelEntity::class,
        ServiceZoneEntity::class,
        TowerEntity::class,
        FloorEntity::class,
        UnitEntity::class,
        RoomEntity::class,
        UnitFcuEntity::class,
        ServiceEquipmentEntity::class,
        WorkStageEntity::class,
        TeamEntity::class,
        WorkerEntity::class,
        WorkerAssignmentEntity::class,
        ActivityLogEntity::class,
        WorkerAttendanceEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class ChwAppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun structureDao(): StructureDao
    abstract fun workStageDao(): WorkStageDao
    abstract fun peopleDao(): PeopleDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("""CREATE TABLE IF NOT EXISTS worker_attendance (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    projectId INTEGER NOT NULL,
                    workerId INTEGER NOT NULL,
                    dateCode TEXT NOT NULL,
                    status TEXT NOT NULL,
                    updatedAtMillis INTEGER NOT NULL,
                    FOREIGN KEY(projectId) REFERENCES projects(id) ON DELETE CASCADE,
                    FOREIGN KEY(workerId) REFERENCES workers(id) ON DELETE CASCADE
                )""")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_worker_attendance_projectId_workerId_dateCode ON worker_attendance(projectId, workerId, dateCode)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_worker_attendance_workerId ON worker_attendance(workerId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_worker_attendance_projectId_dateCode_status ON worker_attendance(projectId, dateCode, status)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                val columns = mutableSetOf<String>()
                database.query("PRAGMA table_info(projects)").use { cursor ->
                    val nameColumn = cursor.getColumnIndexOrThrow("name")
                    while (cursor.moveToNext()) columns += cursor.getString(nameColumn)
                }
                if ("projectCategory" !in columns) {
                    database.execSQL("ALTER TABLE projects ADD COLUMN projectCategory TEXT NOT NULL DEFAULT 'RESIDENTIAL'")
                }
                database.execSQL("UPDATE projects SET projectCategory = 'SERVICE' WHERE EXISTS (SELECT 1 FROM service_zones z WHERE z.projectId = projects.id) OR EXISTS (SELECT 1 FROM service_equipment e WHERE e.projectId = projects.id)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """CREATE TABLE IF NOT EXISTS activity_logs_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER NOT NULL,
                        actionType TEXT NOT NULL,
                        affectedEntityType TEXT NOT NULL,
                        affectedEntityId INTEGER,
                        affectedCode TEXT NOT NULL,
                        details TEXT NOT NULL,
                        timestampMillis INTEGER NOT NULL
                    )"""
                )
                database.execSQL(
                    """INSERT INTO activity_logs_new
                        (id, projectId, actionType, affectedEntityType, affectedEntityId,
                         affectedCode, details, timestampMillis)
                       SELECT id, projectId, actionType, affectedEntityType, affectedEntityId,
                              affectedCode, details, timestampMillis
                       FROM activity_logs"""
                )
                database.execSQL("DROP TABLE activity_logs")
                database.execSQL("ALTER TABLE activity_logs_new RENAME TO activity_logs")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_activity_logs_projectId_timestampMillis ON activity_logs(projectId, timestampMillis)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_activity_logs_projectId_actionType ON activity_logs(projectId, actionType)")
            }
        }

        // Keep the previous database file intact while the new project-scoped
        // schema is introduced. A dedicated migration can later import legacy
        // records without risking destructive fallback on existing user data.
        const val DATABASE_NAME = "chw_tracker_v3.db"

        @Volatile
        private var INSTANCE: ChwAppDatabase? = null

        fun getInstance(context: Context): ChwAppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChwAppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
