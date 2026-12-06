package com.example.chwtracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.chwtracker.data.local.dao.ActivityLogDao
import com.example.chwtracker.data.local.dao.PeopleDao
import com.example.chwtracker.data.local.dao.ProjectDao
import com.example.chwtracker.data.local.dao.StructureDao
import com.example.chwtracker.data.local.dao.WorkStageDao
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
        ActivityLogEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class ChwAppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun structureDao(): StructureDao
    abstract fun workStageDao(): WorkStageDao
    abstract fun peopleDao(): PeopleDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        const val DATABASE_NAME = "chw_tracker_offline.db"

        @Volatile
        private var INSTANCE: ChwAppDatabase? = null

        fun getInstance(context: Context): ChwAppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChwAppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
