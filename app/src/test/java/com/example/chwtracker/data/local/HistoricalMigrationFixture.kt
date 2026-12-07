package com.example.chwtracker.data.local

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider

internal object HistoricalMigrationFixture {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    fun open(version: Int, resource: String, databaseName: String): SupportSQLiteOpenHelper {
        context.deleteDatabase(databaseName)
        val sql = requireNotNull(javaClass.classLoader?.getResourceAsStream(resource)) {
            "Missing historical schema resource: $resource"
        }.bufferedReader().use { it.readText() }
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    sql.split(';').map(String::trim).filter(String::isNotEmpty).forEach { statement -> db.execSQL(statement) }
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    error("Historical fixture must not upgrade itself")
                }
            }).build()
        return FrameworkSQLiteOpenHelperFactory().create(configuration)
    }

    fun delete(databaseName: String) {
        context.deleteDatabase(databaseName)
    }
}
