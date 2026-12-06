package com.example.chwtracker.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Adds service-area equipment without rebuilding or deleting existing work history.
 * The new nullable work-item reference keeps all existing residential FCU records valid.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS service_equipment (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                projectId INTEGER NOT NULL,
                equipmentName TEXT NOT NULL,
                normalizedName TEXT NOT NULL,
                equipmentType TEXT NOT NULL,
                zoneLocationId INTEGER NOT NULL,
                description TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                archivedAt INTEGER,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(zoneLocationId) REFERENCES locations(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_service_equipment_projectId ON service_equipment(projectId)"
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_service_equipment_zoneLocationId ON service_equipment(zoneLocationId)"
        )
        database.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_service_equipment_projectId_normalizedName ON service_equipment(projectId, normalizedName)"
        )
        database.execSQL(
            "ALTER TABLE work_items ADD COLUMN serviceEquipmentId INTEGER REFERENCES service_equipment(id) ON UPDATE NO ACTION ON DELETE RESTRICT"
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_work_items_serviceEquipmentId ON work_items(serviceEquipmentId)"
        )
    }
}


/** Adds stable workbook project identity without changing existing project rows. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL(
            """
            CREATE TABLE IF NOT EXISTS project_import_identities (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                projectId INTEGER NOT NULL,
                projectCode TEXT NOT NULL,
                normalizedProjectCode TEXT NOT NULL,
                description TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                FOREIGN KEY(projectId) REFERENCES projects(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent()
        )
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_project_import_identities_projectId ON project_import_identities(projectId)")
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_project_import_identities_normalizedProjectCode ON project_import_identities(normalizedProjectCode)")
    }
}


/** Links planned tasks and worker assignments to an exact Pipe/FCU work scope. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE planned_assignments ADD COLUMN workItemId INTEGER REFERENCES work_items(id) ON UPDATE NO ACTION ON DELETE RESTRICT")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_planned_assignments_workItemId ON planned_assignments(workItemId)")
        database.execSQL("ALTER TABLE worker_assignments ADD COLUMN workItemId INTEGER REFERENCES work_items(id) ON UPDATE NO ACTION ON DELETE RESTRICT")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_worker_assignments_workItemId ON worker_assignments(workItemId)")
    }
}


/** Converts residential location classification to a generic unit node without deleting history. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("UPDATE locations SET type = 'UNIT' WHERE type IN ('APARTMENT', 'TOWNHOUSE')")
    }
}

/**
 * Adds explicit project ownership to workforce records. Existing records are
 * retained with a NULL projectId because their original project cannot always
 * be inferred safely from historical data.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE teams ADD COLUMN projectId INTEGER")
        database.execSQL("ALTER TABLE work_groups ADD COLUMN projectId INTEGER")
        database.execSQL("ALTER TABLE attendance ADD COLUMN projectId INTEGER")
        database.execSQL("ALTER TABLE daily_plans ADD COLUMN projectId INTEGER")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_teams_projectId ON teams(projectId)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_work_groups_projectId ON work_groups(projectId)")
        database.execSQL("DROP INDEX IF EXISTS index_attendance_workerId_workDate")
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_attendance_projectId_workerId_workDate ON attendance(projectId, workerId, workDate)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_attendance_projectId_workDate ON attendance(projectId, workDate)")
        database.execSQL("DROP INDEX IF EXISTS index_daily_plans_planDate_kind")
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_daily_plans_projectId_planDate_kind ON daily_plans(projectId, planDate, kind)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_daily_plans_projectId_planDate_kind ON daily_plans(projectId, planDate, kind)")
    }
}
