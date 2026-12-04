package com.example.chwtracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.chwtracker.data.local.entity.ChwUnitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChwUnitDao {
    @Query("SELECT * FROM chw_units ORDER BY createdAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<ChwUnitEntity>>

    @Query("SELECT COUNT(*) FROM chw_units")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(unit: ChwUnitEntity): Long

    @Update
    suspend fun update(unit: ChwUnitEntity)

    @Delete
    suspend fun delete(unit: ChwUnitEntity)
}
