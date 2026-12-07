package com.example.chwtracker.presentation

import android.content.Context
import android.graphics.pdf.PdfRenderer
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
import com.example.chwtracker.data.local.entity.WorkStageEntity
import com.example.chwtracker.data.repository.ActivityLogRepository
import com.example.chwtracker.data.repository.DashboardRepository
import com.example.chwtracker.data.repository.PeopleRepository
import com.example.chwtracker.data.repository.ProjectRepository
import com.example.chwtracker.data.repository.StructureRepository
import com.example.chwtracker.data.repository.WorkStageRepository
import com.example.chwtracker.report.DailyPdfReportGenerator
import java.io.File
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
        assertTrue(data.activity.all { it.projectId == alphaId })
        assertFalse(data.activity.any { it.affectedCode == "BETA" })

        val lines = DailyPdfReportGenerator.contentLines(data)
        assertTrue(lines.contains("Project: Alpha Project"))
        assertTrue(lines.contains("Project code: ALPHA"))
        assertTrue(lines.contains("Total stages: 2"))
        assertTrue(lines.contains("Completed: 1"))
        assertTrue(lines.any { it.contains("STAGE_COMPLETE") })
        assertFalse(lines.any { it.contains("Beta Project") || it.contains("BETA_PRIVATE_EVENT") })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val outputDirectory = File(context.cacheDir, "dashboard-report-test").apply {
            deleteRecursively()
            mkdirs()
        }
        val pdf = DailyPdfReportGenerator.generate(data, outputDirectory)
        assertTrue(pdf.isFile)
        assertTrue(pdf.length() > 500L)
        assertEquals("%PDF-", pdf.inputStream().bufferedReader().use { it.readText().take(5) })

        val descriptor = android.os.ParcelFileDescriptor.open(
            pdf, android.os.ParcelFileDescriptor.MODE_READ_ONLY
        )
        PdfRenderer(descriptor).use { renderer ->
            assertTrue(renderer.pageCount >= 1)
            renderer.openPage(0).use { page ->
                assertTrue(page.width > 0)
                assertTrue(page.height > 0)
            }
        }
        descriptor.close()
        outputDirectory.deleteRecursively()
    }
}
