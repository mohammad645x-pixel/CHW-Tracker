package com.example.chwtracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PeopleAssignmentAttendanceTest {
    private lateinit var db: ChwAppDatabase
    private lateinit var people: PeopleRepository
    private lateinit var attendance: AttendanceRepository
    private lateinit var stages: WorkStageRepository
    private var projectA = 0L
    private var projectB = 0L
    private var workerA = 0L
    private var workerB = 0L
    private var readyStageA = 0L
    private var readyStageB = 0L
    private val today = "2026-12-07"

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChwAppDatabase::class.java)
            .allowMainThreadQueries().build()
        people = PeopleRepository(db)
        attendance = AttendanceRepository(db)
        stages = WorkStageRepository(db)
        val projects = ProjectRepository(db)
        projectA = projects.create(ProjectEntity(projectCode = "ATT-A", projectName = "Attendance A",
            projectCategory = "SERVICE", createdAtMillis = 1L, updatedAtMillis = 1L))
        projectB = projects.create(ProjectEntity(projectCode = "ATT-B", projectName = "Attendance B",
            projectCategory = "SERVICE", createdAtMillis = 1L, updatedAtMillis = 1L))
        workerA = people.addWorker(projectA, WorkerEntity(projectId = projectA, fullName = "Worker A",
            tradeRole = "Fitter", createdAtMillis = 2L), 2L)
        workerB = people.addWorker(projectB, WorkerEntity(projectId = projectB, fullName = "Worker B",
            tradeRole = "Fitter", createdAtMillis = 2L), 2L)
        val levelA = db.structureDao().insertServiceLevel(ServiceLevelEntity(projectId = projectA,
            levelCode = "GF", levelName = "Ground Floor"))
        val zoneA = db.structureDao().insertServiceZone(ServiceZoneEntity(projectId = projectA,
            serviceLevelId = levelA, zoneCode = "GF-Z01"))
        val zoneB = db.structureDao().insertServiceZone(ServiceZoneEntity(projectId = projectA,
            serviceLevelId = levelA, zoneCode = "GF-Z02"))
        readyStageA = createReadyStage(zoneA, "GF-Z01")
        readyStageB = createReadyStage(zoneB, "GF-Z02")
    }

    private suspend fun createReadyStage(zoneId: Long, code: String): Long {
        val id = stages.createStage(WorkStageEntity(projectId = projectA, workCategory = "SERVICE",
            targetType = "SERVICE_ZONE", targetId = zoneId, targetCode = code, stageOrder = 1,
            stageCode = "VALVE_PACKAGE_INSTALLATION", stageTitle = "Valve Package", updatedAtMillis = 3L), 3L)
        stages.transitionStage(projectA, id, "READY", 4L)
        return id
    }

    @After fun tearDown() { db.close() }

    @Test fun attendanceStatusAndMarkAllPresentAreProjectScoped() = runBlocking {
        attendance.markAllPresent(projectA, today, 10L)
        assertEquals("PRESENT", attendance.status(projectA, workerA, today))
        attendance.setStatus(projectA, workerA, today, "ABSENT", 11L)
        assertEquals("ABSENT", attendance.status(projectA, workerA, today))
        assertEquals("PRESENT", attendance.status(projectB, workerB, today))
        assertEquals("ABSENT", attendance.observe(projectA, today).first().single().status)
        assertTrue(db.activityLogDao().observeAllLogs(projectB).first().none { it.actionType in setOf("WORKER_ASSIGN", "WORKER_REASSIGN", "ATTENDANCE_MARK_ALL_PRESENT") })
    }

    @Test fun absentWorkerCannotBeAssignedOrCopiedFromYesterday() = runBlocking {
        attendance.markAllPresent(projectA, today, 20L)
        attendance.setStatus(projectA, workerA, today, "ABSENT", 21L)
        var blocked = false
        try {
            people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z01",
                readyStageA, "Valve Package", today, 22L)
        } catch (_: IllegalArgumentException) { blocked = true }
        assertTrue(blocked)

        people.assignWorker(projectA, WorkerAssignmentEntity(projectId = projectA, workerId = workerA,
            workCategory = "SERVICE", locationCode = "GF-Z01", assignedDateCode = "2026-12-06",
            createdAtMillis = 23L), 23L)
        assertEquals(0, people.copyYesterdayAssignments(projectA, "2026-12-06", today, 24L))
    }

    @Test fun workerWithoutPresentAttendanceCannotBeAssignedOrCopied() = runBlocking {
        var blocked = false
        try {
            people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z01",
                readyStageA, "Valve Package", today, 25L)
        } catch (_: IllegalArgumentException) { blocked = true }
        assertTrue(blocked)

        people.assignWorker(projectA, WorkerAssignmentEntity(projectId = projectA, workerId = workerA,
            workCategory = "SERVICE", locationCode = "GF-Z01", assignedDateCode = "2026-12-06",
            createdAtMillis = 26L), 26L)
        assertEquals(0, people.copyYesterdayAssignments(projectA, "2026-12-06", today, 27L))
    }

    @Test fun activeDuplicateIsBlockedAndExplicitMoveKeepsHistory() = runBlocking {
        attendance.markAllPresent(projectA, today, 30L)
        people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z01",
            readyStageA, "Valve Package", today, 31L)
        var blocked = false
        try {
            people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z02",
                readyStageB, "Valve Package", today, 32L)
        } catch (_: IllegalArgumentException) { blocked = true }
        assertTrue(blocked)

        stages.transitionStage(projectA, readyStageB, "IN_PROGRESS", 32L)
        val movedId = people.reassignWorker(projectA, workerA, WorkerAssignmentEntity(
            projectId = projectA, workerId = workerA, workCategory = "SERVICE",
            locationCode = "GF-Z02", workStageId = readyStageB, stageTitle = "Valve Package",
            assignedDateCode = today, createdAtMillis = 33L), 33L)
        val records = people.observeAssignments(projectA).first()
        assertEquals("REASSIGNED", records.single { it.locationCode == "GF-Z01" }.status)
        assertEquals("ACTIVE", records.single { it.id == movedId }.status)
        assertTrue(db.activityLogDao().observeAllLogs(projectA).first().any { it.actionType == "WORKER_REASSIGN" })
    }

    @Test fun presentWorkerCanBeAssignedDirectlyToAnInProgressStage() = runBlocking {
        attendance.markAllPresent(projectA, today, 35L)
        stages.transitionStage(projectA, readyStageA, "IN_PROGRESS", 36L)

        val count = people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z01",
            readyStageA, "Valve Package", today, 37L)

        assertEquals(1, count)
        val saved = people.observeAssignments(projectA).first().single()
        assertEquals("ACTIVE", saved.status)
        assertEquals(readyStageA, saved.workStageId)
        assertEquals("GF-Z01", saved.locationCode)
    }

    @Test fun completingStageReleasesWorkersForAnotherTask() = runBlocking {
        attendance.markAllPresent(projectA, today, 40L)
        people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z01",
            readyStageA, "Valve Package", today, 41L)
        stages.transitionStage(projectA, readyStageA, "IN_PROGRESS", 42L)
        stages.transitionStage(projectA, readyStageA, "COMPLETED", 43L)
        assertEquals("COMPLETED", people.observeAssignments(projectA).first().single().status)
        people.assignWorkersBulk(projectA, listOf(workerA), null, "SERVICE", "GF-Z02",
            readyStageB, "Valve Package", today, 44L)
        assertEquals(2, people.observeAssignments(projectA).first().size)
    }

    @Test fun assignmentAndAttendanceCannotCrossProjectBoundaries() = runBlocking {
        attendance.markAllPresent(projectA, today, 50L)
        var rejected = false
        try {
            people.assignWorkersBulk(projectA, listOf(workerB), null, "SERVICE", "GF-Z01",
                readyStageA, "Valve Package", today, 51L)
        } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue(rejected)
        assertTrue(people.observeAssignments(projectB).first().isEmpty())
        assertTrue(db.activityLogDao().observeAllLogs(projectB).first().none { it.actionType in setOf("WORKER_ASSIGN", "WORKER_REASSIGN", "ATTENDANCE_MARK_ALL_PRESENT") })
    }
}
