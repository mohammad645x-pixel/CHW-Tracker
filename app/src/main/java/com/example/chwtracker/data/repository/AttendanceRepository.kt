package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.WorkerAttendanceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Project-scoped daily attendance. Missing rows are treated as PRESENT for legacy compatibility. */
class AttendanceRepository(private val database: ChwAppDatabase) {
    private val attendance get() = database.attendanceDao()
    private val people get() = database.peopleDao()
    private val logs get() = database.activityLogDao()

    fun observe(projectId: Long, dateCode: String): Flow<List<WorkerAttendanceEntity>> = attendance.observeForDate(projectId, dateCode)
    fun observePresentCount(projectId: Long, dateCode: String) = attendance.observeCount(projectId, dateCode, STATUS_PRESENT)
    fun observeAbsentCount(projectId: Long, dateCode: String) = attendance.observeCount(projectId, dateCode, STATUS_ABSENT)
    fun observeLeaveCount(projectId: Long, dateCode: String) = attendance.observeCount(projectId, dateCode, STATUS_LEAVE)

    suspend fun setStatus(projectId: Long, workerId: Long, dateCode: String, status: String, nowMillis: Long = System.currentTimeMillis()) {
        require(status in VALID_STATUSES) { "Invalid attendance status" }
        database.withTransaction {
            require(projectId > 0 && database.projectDao().projectExists(projectId)) { "Project not found" }
            require(people.ownsWorker(projectId, workerId)) { "Worker belongs to another project" }
            attendance.upsert(WorkerAttendanceEntity(projectId = projectId, workerId = workerId, dateCode = dateCode, status = status, updatedAtMillis = nowMillis))
            logs.insertLog(ActivityLogEntity(projectId = projectId, actionType = "ATTENDANCE_" + status, affectedEntityType = "WORKER", affectedEntityId = workerId, affectedCode = workerId.toString(), details = "Attendance set to " + status + " for " + dateCode, timestampMillis = nowMillis))
        }
    }

    suspend fun markAllPresent(projectId: Long, dateCode: String, nowMillis: Long = System.currentTimeMillis()): Int = database.withTransaction {
        require(projectId > 0 && database.projectDao().projectExists(projectId)) { "Project not found" }
        val workers = people.observeWorkers(projectId).first().filter { it.isActive }
        attendance.upsertAll(workers.map { worker -> WorkerAttendanceEntity(projectId = projectId, workerId = worker.id, dateCode = dateCode, status = STATUS_PRESENT, updatedAtMillis = nowMillis) })
        logs.insertLog(ActivityLogEntity(projectId = projectId, actionType = "ATTENDANCE_MARK_ALL_PRESENT", affectedEntityType = "PROJECT", affectedEntityId = projectId, affectedCode = dateCode, details = "Marked " + workers.size + " workers present", timestampMillis = nowMillis))
        workers.size
    }

    suspend fun status(projectId: Long, workerId: Long, dateCode: String): String = attendance.get(projectId, workerId, dateCode)?.status ?: STATUS_PRESENT

    companion object {
        const val STATUS_PRESENT = "PRESENT"
        const val STATUS_ABSENT = "ABSENT"
        const val STATUS_LEAVE = "LEAVE"
        private val VALID_STATUSES = setOf(STATUS_PRESENT, STATUS_ABSENT, STATUS_LEAVE)
    }
}
