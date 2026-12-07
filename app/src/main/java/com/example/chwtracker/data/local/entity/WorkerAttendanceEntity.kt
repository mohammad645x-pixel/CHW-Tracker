package com.example.chwtracker.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "worker_attendance",
    foreignKeys = [
        ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index(value = ["projectId", "workerId", "dateCode"], unique = true), Index(value = ["workerId"]), Index(value = ["projectId", "dateCode", "status"])]
)
data class WorkerAttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val workerId: Long,
    val dateCode: String,
    val status: String, // PRESENT, ABSENT, LEAVE
    val updatedAtMillis: Long
)
