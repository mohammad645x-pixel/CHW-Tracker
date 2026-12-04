package com.example.chwtracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.chwtracker.data.local.entity.ChwChecklistEntity
import com.example.chwtracker.data.local.entity.ChwUnitEntity
import com.example.chwtracker.data.local.entity.DailyAttendanceEntity
import com.example.chwtracker.data.local.entity.FloorAptCountEntity
import com.example.chwtracker.data.local.entity.FloorConfigEntity
import com.example.chwtracker.data.local.entity.UnitRoomConfigEntity
import com.example.chwtracker.data.local.entity.WorkerEntity
import com.example.chwtracker.data.local.dao.ChwUnitDao

/**
 * Database version 2 is inferred from the compiled MIGRATION_1_2 symbol.
 * The migration itself is intentionally not registered until its exact SQL
 * has been recovered. No destructive fallback is enabled.
 */
@Database(
    entities = [
        ChwUnitEntity::class,
        ChwChecklistEntity::class,
        DailyAttendanceEntity::class,
        FloorAptCountEntity::class,
        FloorConfigEntity::class,
        UnitRoomConfigEntity::class,
        WorkerEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class ChwAppDatabase : RoomDatabase() {\n    abstract fun chwUnitDao(): ChwUnitDao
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
                ).build().also { INSTANCE = it }
            }
    }
}
