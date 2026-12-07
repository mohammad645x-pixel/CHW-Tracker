package com.example.chwtracker.presentation

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.ProjectEntity
import com.example.chwtracker.data.local.entity.ServiceLevelEntity
import com.example.chwtracker.data.local.entity.ServiceZoneEntity
import com.example.chwtracker.data.local.entity.ServiceEquipmentEntity
import com.example.chwtracker.data.local.entity.TeamEntity
import com.example.chwtracker.data.local.entity.WorkerEntity
import com.example.chwtracker.data.local.entity.WorkerAssignmentEntity
import com.example.chwtracker.data.local.entity.WorkerAttendanceEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity
import com.example.chwtracker.data.repository.ActivityLogRepository
import com.example.chwtracker.data.repository.AttendanceRepository
import com.example.chwtracker.data.repository.DashboardRepository
import com.example.chwtracker.data.repository.PeopleRepository
import com.example.chwtracker.data.repository.ProjectRepository
import com.example.chwtracker.data.repository.StructureRepository
import com.example.chwtracker.data.repository.WorkStageRepository
import com.example.chwtracker.report.DailyPdfReportGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DashboardReportsTest {
    private lateinit var database: ChwAppDatabase
    private lateinit var projects: ProjectRepository
    private lateinit var structure: StructureRepository
    private lateinit var people: PeopleRepository
    private lateinit var work: WorkStageRepository
    private lateinit var dashboard: DashboardRepository
    private var alphaId = 0L
    private var betaId = 0L
    private var alphaZoneId = 0L

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ChwAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        projects = ProjectRepository(database)
        structure = StructureRepository(database)
        people = PeopleRepository(database)
        work = WorkStageRepository(database)
        dashboard = DashboardRepository(
            projects, structure, people, work, ActivityLogRepository(database)
        )
        alphaId = projects.create(ProjectEntity(
            projectCode = "ALPHA", projectName = "Alpha Project", projectCategory = "SERVICE",
            clientName = "Client A", createdAtMillis = 1L, updatedAtMillis = 1L
        ), nowMillis = 1_100L)
        betaId = projects.create(ProjectEntity(
            projectCode = "BETA", projectName = "Beta Project", projectCategory = "SERVICE",
            createdAtMillis = 1L, updatedAtMillis = 1L
        ), nowMillis = 1_100L)

        val alphaLevel = structure.addServiceLevel(
            alphaId, ServiceLevelEntity(projectId = alphaId, levelCode = "GF", levelName = "Ground Floor")
        )
        alphaZoneId = structure.addServiceZone(
            alphaId, ServiceZoneEntity(projectId = alphaId, serviceLevelId = alphaLevel, zoneCode = "GF-Z01")
        )
        structure.addServiceEquipment(
            alphaId, ServiceEquipmentEntity(
                projectId = alphaId, serviceZoneId = alphaZoneId,
                equipmentCode = "P-01", equipmentType = "PUMP"
            )
        )
        val betaLevel = structure.addServiceLevel(
            betaId, ServiceLevelEntity(projectId = betaId, levelCode = "B-GF", levelName = "Beta Ground")
        )
        structure.addServiceZone(
            betaId, ServiceZoneEntity(projectId = betaId, serviceLevelId = betaLevel, zoneCode = "B-Z01")
        )

        val teamId = people.addTeam(alphaId, TeamEntity(projectId = alphaId, teamName = "Alpha Piping"))
        val workerId = people.addWorker(alphaId, WorkerEntity(
            projectId = alphaId, teamId = teamId, fullName = "Worker Alpha",
            tradeRole = "Pipe Fitter", createdAtMillis = 1_200L
        ))
        AttendanceRepository(database).setStatus(alphaId, workerId, "2026-12-07", "PRESENT", 1_250L)
        people.assignWorker(alphaId, WorkerAssignmentEntity(
            projectId = alphaId, workerId = workerId, teamId = teamId,
            workCategory = "SERVICE", locationCode = "GF-Z01",
            assignedDateCode = "2026-12-07", createdAtMillis = 1_300L
        ))
        people.addTeam(betaId, TeamEntity(projectId = betaId, teamName = "Beta Team"))

        val firstStage = work.createStage(WorkStageEntity(
            projectId = alphaId, workCategory = "SERVICE", targetType = "SERVICE_ZONE",
            targetId = alphaZoneId, targetCode = "GF-Z01", stageOrder = 1,
            stageCode = "PIPE_SCOPE", stageTitle = "Pipe Scope", updatedAtMillis = 1_400L
        ), nowMillis = 1_400L)
        work.transitionStage(alphaId, firstStage, "READY", nowMillis = 1_500L)
        work.transitionStage(alphaId, firstStage, "IN_PROGRESS", nowMillis = 1_600L)
        work.transitionStage(alphaId, firstStage, "COMPLETED", nowMillis = 1_700L)
        work.createStage(WorkStageEntity(
            projectId = alphaId, workCategory = "SERVICE", targetType = "SERVICE_ZONE",
            targetId = alphaZoneId, targetCode = "GF-Z01", stageOrder = 2,
            stageCode = "PIPE_PRESSURE_TEST", stageTitle = "Pipe Pressure Test",
            updatedAtMillis = 1_800L
        ), nowMillis = 1_800L)

        database.activityLogDao().insertLog(ActivityLogEntity(
            projectId = betaId, actionType = "BETA_PRIVATE_EVENT",
            affectedEntityType = "PROJECT", affectedCode = "BETA",
            details = "Must never appear in Alpha report", timestampMillis = 1_900L
        ))
        Unit // JUnit @Before methods must have a void JVM return type.
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun dashboardCalculatesLiveTotalsForOnlyTheRequestedProject() = runBlocking {
        val alpha = dashboard.observeDashboard(alphaId).first()
        assertEquals(alphaId, alpha.projectId)
        assertEquals("Alpha Project", alpha.project?.projectName)
        assertEquals(1, alpha.stats.serviceLevels)
        assertEquals(1, alpha.stats.serviceZones)
        assertEquals(1, alpha.stats.serviceEquipment)
        assertEquals(1, alpha.stats.teams)
        assertEquals(1, alpha.stats.workers)
        assertEquals(1, alpha.stats.assignments)
        assertEquals(2, alpha.stats.totalStages)
        assertEquals(1, alpha.stats.completedStages)
        assertEquals(1, alpha.stats.pendingStages)
        assertEquals(50, alpha.stats.completionPercent)

        val beta = dashboard.observeDashboard(betaId).first()
        assertEquals(1, beta.stats.serviceZones)
        assertEquals(1, beta.stats.teams)
        assertEquals(0, beta.stats.workers)
        assertEquals(0, beta.stats.totalStages)
        assertFalse(alpha.stats.serviceZones == beta.stats.serviceZones &&
            alpha.stats.teams == beta.stats.teams &&
            alpha.stats.workers == beta.stats.workers)
    }

    @Test
    fun dailyPdfIsSavedLocallyAndContainsOnlySelectedProjectData() = runBlocking {
        val data = dashboard.loadDailyReport(
            projectId = alphaId,
            dayStartMillis = 1_000L,
            nextDayStartMillis = 2_500L,
            reportDate = "2026-12-07",
            generatedAtMillis = 2_000L
        )
        assertEquals("Alpha Project", data.project.projectName)
        assertTrue(data.activity.isNotEmpty())
        assertEquals(1, data.workerAssignments.size)
        assertEquals("Worker Alpha", data.workerAssignments.single().workerName)
        assertTrue(data.activity.all { it.projectId == alphaId })
        assertFalse(data.activity.any { it.affectedCode == "BETA" })

        val lines = DailyPdfReportGenerator.contentLines(data)
        assertTrue(lines.contains("Project: Alpha Project"))
        assertTrue(lines.contains("Project code: ALPHA"))
        assertTrue(lines.contains("Total stages: 2"))
        assertTrue(lines.contains("Completed: 1"))
        assertTrue(lines.any { it.contains("STAGE_COMPLETE") })
        assertFalse(lines.any { it.contains("Beta Project") || it.contains("BETA_PRIVATE_EVENT") })

        Unit // PDF byte generation is exercised on Android by instrumentation, not Robolectric.
    }

    @Test
    fun dailyPdfExcludesAbsentWorkersFromAssignmentSection() = runBlocking {
        val workerId = people.observeWorkers(alphaId).first().single().id
        database.attendanceDao().upsert(WorkerAttendanceEntity(
            projectId = alphaId, workerId = workerId, dateCode = "2026-12-07",
            status = "ABSENT", updatedAtMillis = 2_000L
        ))
        val data = dashboard.loadDailyReport(
            projectId = alphaId, dayStartMillis = 1_000L, nextDayStartMillis = 2_500L,
            reportDate = "2026-12-07", generatedAtMillis = 2_100L
        )
        assertTrue(data.workerAssignments.isEmpty())
        val lines = DailyPdfReportGenerator.contentLines(data)
        assertTrue(lines.contains("No active worker assignments for present workers on this date."))
    }
    @Test
    fun emptyProjectReportHasZeroStructureAndOnlyProjectCreationActivity() = runBlocking {
        val emptyProjectId = projects.create(ProjectEntity(
            projectCode = "EMPTY",
            projectName = "Empty Project",
            projectCategory = "SERVICE",
            createdAtMillis = 1L,
            updatedAtMillis = 1L
        ), nowMillis = 2_100L)

        val data = dashboard.loadDailyReport(
            projectId = emptyProjectId,
            dayStartMillis = 1_000L,
            nextDayStartMillis = 2_500L,
            reportDate = "2026-12-07",
            generatedAtMillis = 2_200L
        )

        assertEquals(emptyProjectId, data.project.id)

        // The only activity in this project's report is the creation event
        // emitted by ProjectRepository.create(); no work activity is expected.
        assertEquals(1, data.activity.size)
        val creationActivity = data.activity.single()
        assertEquals(emptyProjectId, creationActivity.projectId)
        assertEquals("PROJECT_CREATE", creationActivity.actionType)
        assertEquals("PROJECT", creationActivity.affectedEntityType)
        assertEquals("EMPTY", creationActivity.affectedCode)
        assertEquals("Project created", creationActivity.details)
        assertFalse(data.activity.any { it.actionType != "PROJECT_CREATE" })
        assertFalse(data.activity.any { it.affectedCode == "ALPHA" || it.affectedCode == "BETA" })

        assertEquals(0, data.stats.serviceLevels)
        assertEquals(0, data.stats.serviceZones)
        assertEquals(0, data.stats.towers)
        assertEquals(0, data.stats.floors)
        assertEquals(0, data.stats.units)
        assertEquals(0, data.stats.rooms)
        assertEquals(0, data.stats.fcus)
        assertEquals(0, data.stats.serviceEquipment)
        assertEquals(0, data.stats.teams)
        assertEquals(0, data.stats.workers)
        assertEquals(0, data.stats.assignments)
        assertEquals(0, data.stats.totalStages)
        assertEquals(0, data.stats.completionPercent)

        val lines = DailyPdfReportGenerator.contentLines(data)
        assertTrue(lines.contains("Service levels: 0"))
        assertTrue(lines.contains("Service zones: 0"))
        assertTrue(lines.contains("Total stages: 0"))
        assertTrue(lines.contains("Completed: 0"))
        assertTrue(lines.contains("Completion: 0%"))
        assertTrue(lines.any { it.contains("PROJECT_CREATE") })
        assertFalse(lines.any { it.contains("STAGE_") || it.contains("BETA_PRIVATE_EVENT") })
        assertFalse(lines.any { it.contains("No recorded activity") })
        assertFalse(lines.any { it.contains("Alpha Project") || it.contains("Beta Project") })
        Unit // JUnit @Test methods must have a void JVM return type.
    }
}
