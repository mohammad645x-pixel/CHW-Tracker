package com.example.chwtracker.data

import android.content.Context
import androidx.room.Room

/**
 * Process-wide database instance. The database is intentionally not configured with
 * destructive fallbacks: schema changes must ship with explicit Room migrations.
 */
object ChwDatabaseProvider {
    @Volatile
    private var instance: ChwAppDatabase? = null

    fun get(context: Context): ChwAppDatabase = instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
            context.applicationContext,
            ChwAppDatabase::class.java,
            DATABASE_NAME
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build().also { instance = it }
    }

    private const val DATABASE_NAME = "chw_tracker.db"
}
