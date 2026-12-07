package com.example.chwtracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.chwtracker.data.local.entity.WorkerAttendanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM worker_attendance WHERE projectId = :projectId AND dateCode = :dateCode ORDER BY workerId")
    fun observeForDate(projectId: Long, dateCode: String): Flow<List<WorkerAttendanceEntity>>

    @Query("SELECT * FROM worker_attendance WHERE projectId = :projectId AND workerId = :workerId AND dateCode = :dateCode LIMIT 1")
    suspend fun get(projectId: Long, workerId: Long, dateCode: String): WorkerAttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WorkerAttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<WorkerAttendanceEntity>)

    @Query("SELECT COUNT(*) FROM workers WHERE projectId = :projectId AND isActive = 1")
    suspend fun countActiveWorkers(projectId: Long): Int

    @Query("SELECT COUNT(*) FROM worker_attendance WHERE projectId = :projectId AND dateCode = :dateCode AND status = :status")
    fun observeCount(projectId: Long, dateCode: String, status: String): Flow<Int>
}
