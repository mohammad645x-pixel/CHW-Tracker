package com.example.chwtracker.data.repository

import com.example.chwtracker.data.local.entity.*
import com.example.chwtracker.presentation.DailyReportData
import com.example.chwtracker.presentation.DailyReportAssignment
import com.example.chwtracker.presentation.DashboardSnapshot
import com.example.chwtracker.presentation.DashboardStats
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Aggregates only project-scoped repository streams. The presentation layer never
 * accesses Room DAOs and cannot accidentally mix records from another project.
 */
class DashboardRepository(
    private val projects: ProjectRepository,
    private val structure: StructureRepository,
    private val people: PeopleRepository,
    private val work: WorkStageRepository,
    private val activityLogs: ActivityLogRepository
) {
    private data class StructureCounts(
        val levels: Int, val zones: Int, val towers: Int, val floors: Int, val units: Int
    )
    private data class EquipmentCounts(val rooms: Int, val fcus: Int, val equipment: Int)
    private data class PeopleCounts(val teams: Int, val workers: Int, val assignments: Int)
    private data class StageCounts(
        val total: Int, val completed: Int, val inProgress: Int, val ready: Int,
        val onHold: Int, val pending: Int, val submitted: Int, val approved: Int
    )

    fun observeDashboard(projectId: Long) = run {
        require(projectId > 0L) { "A valid project is required" }
        val structureCounts = combine(
            structure.observeServiceLevels(projectId),
            structure.observeServiceZones(projectId),
            structure.observeTowers(projectId),
            structure.observeFloors(projectId),
            structure.observeUnits(projectId)
        ) { levels, zones, towers, floors, units ->
            StructureCounts(levels.size, zones.size, towers.size, floors.size, units.size)
        }
        val equipmentCounts = combine(
            structure.observeRooms(projectId),
            structure.observeUnitFcus(projectId),
            structure.observeServiceEquipment(projectId)
        ) { rooms, fcus, equipment ->
            EquipmentCounts(rooms.size, fcus.size, equipment.size)
        }
        val peopleCounts = combine(
            people.observeTeams(projectId),
            people.observeWorkers(projectId),
            people.observeAssignments(projectId)
        ) { teams, workers, assignments ->
            PeopleCounts(teams.size, workers.size, assignments.size)
        }
        val stageCounts = work.observeStages(projectId).map { stages ->
            StageCounts(
                total = stages.size,
                completed = stages.count { it.workStatus == "COMPLETED" },
                inProgress = stages.count { it.workStatus == "IN_PROGRESS" },
                ready = stages.count { it.workStatus == "READY" },
                onHold = stages.count { it.workStatus == "ON_HOLD" },
                pending = stages.count { it.workStatus == "NOT_READY" },
                submitted = stages.count { it.consultantStatus == "SUBMITTED" },
                approved = stages.count { it.consultantStatus == "APPROVED" }
            )
        }
        combine(
            projects.observeProject(projectId),
            structureCounts,
            equipmentCounts,
            peopleCounts,
            stageCounts
        ) { project, s, e, p, w ->
            DashboardSnapshot(
                projectId = projectId,
                project = project,
                stats = DashboardStats(
                    serviceLevels = s.levels, serviceZones = s.zones,
                    towers = s.towers, floors = s.floors, units = s.units,
                    rooms = e.rooms, fcus = e.fcus, serviceEquipment = e.equipment,
                    teams = p.teams, workers = p.workers, assignments = p.assignments,
                    totalStages = w.total, completedStages = w.completed,
                    inProgressStages = w.inProgress, readyStages = w.ready,
                    onHoldStages = w.onHold, pendingStages = w.pending,
                    submittedStages = w.submitted, approvedStages = w.approved
                )
            )
        }
    }

    suspend fun loadDailyReport(
        projectId: Long,
        dayStartMillis: Long,
        nextDayStartMillis: Long,
        reportDate: String,
        generatedAtMillis: Long
    ): DailyReportData {
        require(projectId > 0L) { "A valid project is required" }
        require(nextDayStartMillis > dayStartMillis) { "Invalid report date range" }
        val project = projects.observeProject(projectId).first()
            ?: throw IllegalStateException("The selected project no longer exists")
        val snapshot = observeDashboard(projectId).first()
        require(snapshot.project?.id == projectId) { "Project context changed while preparing the report" }
        val logs = activityLogs.observeAll(projectId).first().filter {
            it.timestampMillis >= dayStartMillis && it.timestampMillis < nextDayStartMillis
        }
        val workers = people.observeWorkers(projectId).first().associateBy { it.id }
        val attendanceByWorker = people.observeAttendance(projectId, reportDate).first().associate { it.workerId to it.status }
        val dailyAssignments = people.observeAssignments(projectId).first()
            .filter { it.assignedDateCode == reportDate && it.status == "ACTIVE" }
            .filter { assignment ->
                workers[assignment.workerId]?.isActive == true &&
                    attendanceByWorker[assignment.workerId] !in setOf("ABSENT", "LEAVE")
            }
            .mapNotNull { assignment ->
                workers[assignment.workerId]?.let { worker ->
                    DailyReportAssignment(worker.fullName, worker.tradeRole, assignment.locationCode, assignment.stageTitle)
                }
            }
        return DailyReportData(
            project = project,
            stats = snapshot.stats,
            activity = logs,
            reportDate = reportDate,
            generatedAtMillis = generatedAtMillis,
            workerAssignments = dailyAssignments
        )
    }
}
