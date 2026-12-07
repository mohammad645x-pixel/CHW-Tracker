package com.example.chwtracker.data.repository

import com.example.chwtracker.data.local.ChwAppDatabase

/** Read-only project-scoped activity history boundary for dashboards and reports. */
class ActivityLogRepository(private val database: ChwAppDatabase) {
    fun observeAll(projectId: Long) = database.activityLogDao().observeAllLogs(projectId)
}
