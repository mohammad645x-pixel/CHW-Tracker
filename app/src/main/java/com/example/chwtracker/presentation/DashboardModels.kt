package com.example.chwtracker.presentation

import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.ProjectEntity

data class DashboardStats(
    val serviceLevels: Int = 0,
    val serviceZones: Int = 0,
    val towers: Int = 0,
    val floors: Int = 0,
    val units: Int = 0,
    val rooms: Int = 0,
    val fcus: Int = 0,
    val serviceEquipment: Int = 0,
    val teams: Int = 0,
    val workers: Int = 0,
    val assignments: Int = 0,
    val totalStages: Int = 0,
    val completedStages: Int = 0,
    val inProgressStages: Int = 0,
    val readyStages: Int = 0,
    val onHoldStages: Int = 0,
    val pendingStages: Int = 0,
    val submittedStages: Int = 0,
    val approvedStages: Int = 0
) {
    val completionPercent: Int
        get() = if (totalStages == 0) 0 else (completedStages * 100 / totalStages).coerceIn(0, 100)
}

data class DashboardSnapshot(
    val projectId: Long,
    val project: ProjectEntity?,
    val stats: DashboardStats
) {
    companion object {
        fun empty(projectId: Long) = DashboardSnapshot(projectId, null, DashboardStats())
    }
}

data class DailyReportAssignment(
    val workerName: String,
    val tradeRole: String,
    val locationCode: String,
    val stageTitle: String
)

data class DailyReportData(
    val project: ProjectEntity,
    val stats: DashboardStats,
    val activity: List<ActivityLogEntity>,
    val reportDate: String,
    val generatedAtMillis: Long,
    val workerAssignments: List<DailyReportAssignment> = emptyList()
)
