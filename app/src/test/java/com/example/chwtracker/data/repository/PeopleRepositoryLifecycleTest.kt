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
class PeopleRepositoryLifecycleTest {
    private lateinit var db: ChwAppDatabase
    private lateinit var repository: PeopleRepository
    private var projectA = 0L
    private var projectB = 0L

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChwAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PeopleRepository(db)
        val projects = ProjectRepository(db)
        projectA = projects.create(ProjectEntity(
            projectCode = "PEOPLE-A", projectName = "People A",
            createdAtMillis = 1L, updatedAtMillis = 1L
        ))
        projectB = projects.create(ProjectEntity(
            projectCode = "PEOPLE-B", projectName = "People B",
            createdAtMillis = 1L, updatedAtMillis = 1L
        ))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun teamsWorkersAndAssignmentsSupportAuditedCreateUpdateAndDelete() = runBlocking {
        val teamId = repository.addTeam(projectA,
            TeamEntity(projectId = projectA, teamName = "Piping", foremanName = "Ali", specialty = "CHW"), 10L)
        repository.updateTeam(projectA,
            TeamEntity(id = teamId, projectId = projectA, teamName = "Piping North",
                foremanName = "Omar", specialty = "CHW"), 11L)

        val workerId = repository.addWorker(projectA,
            WorkerEntity(projectId = projectA, teamId = teamId, workerCode = "W-01",
                fullName = "Worker One", tradeRole = "Pipe Fitter", phone = "0500000000",
                createdAtMillis = 12L), 12L)
        repository.updateWorker(projectA,
            WorkerEntity(id = workerId, projectId = projectA, teamId = teamId, workerCode = "W-01",
                fullName = "Worker One Updated", tradeRole = "Senior Pipe Fitter",
                phone = "0501111111", createdAtMillis = 12L), 13L)

        val assignmentId = repository.assignWorker(projectA,
            WorkerAssignmentEntity(projectId = projectA, workerId = workerId, teamId = teamId,
                workCategory = "SERVICE", locationCode = "GF-ZONE-01",
                assignedDateCode = "2026-12-06", status = "ACTIVE",
                notes = "Initial", createdAtMillis = 14L), 14L)
        repository.updateAssignment(projectA,
            WorkerAssignmentEntity(id = assignmentId, projectId = projectA, workerId = workerId,
                teamId = teamId, workCategory = "RESIDENTIAL", locationCode = "P01-UNIT-12",
                assignedDateCode = "2026-12-07", status = "COMPLETED",
                notes = "Updated scope", createdAtMillis = 14L), 15L)

        val savedTeam = repository.observeTeams(projectA).first().single()
        val savedWorker = repository.observeWorkers(projectA).first().single()
        val savedAssignment = repository.observeAssignments(projectA).first().single()
        assertEquals("Piping North", savedTeam.teamName)
        assertEquals("Worker One Updated", savedWorker.fullName)
        assertEquals("RESIDENTIAL", savedAssignment.workCategory)
        assertEquals("P01-UNIT-12", savedAssignment.locationCode)
        assertEquals("COMPLETED", savedAssignment.status)

        repository.deleteAssignment(projectA, assignmentId, 16L)
        assertTrue(repository.observeAssignments(projectA).first().isEmpty())

        val detachedAssignment = repository.assignWorker(projectA,
            WorkerAssignmentEntity(projectId = projectA, workerId = workerId, teamId = teamId,
                workCategory = "SERVICE", locationCode = "GF-ZONE-02",
                assignedDateCode = "2026-12-08", createdAtMillis = 17L), 17L)
        repository.deleteTeam(projectA, teamId, 18L)

        assertTrue(repository.observeTeams(projectA).first().isEmpty())
        assertNull(repository.observeWorkers(projectA).first().single().teamId)
        assertNull(repository.observeAssignments(projectA).first().single().teamId)
        assertTrue(repository.observeAssignments(projectA).first().any { it.id == detachedAssignment })

        val actions = db.activityLogDao().observeAllLogs(projectA).first().map { it.actionType }
        assertTrue(actions.containsAll(listOf(
            "TEAM_ADD", "TEAM_EDIT", "WORKER_ADD", "WORKER_EDIT",
            "WORKER_ASSIGN", "WORKER_ASSIGNMENT_EDIT", "WORKER_ASSIGNMENT_DELETE", "TEAM_DELETE"
        )))
        val teamDelete = db.activityLogDao().observeAllLogs(projectA).first()
            .single { it.actionType == "TEAM_DELETE" }
        assertTrue(teamDelete.details.contains("detached 1 workers and 1 assignments"))
    }

    @Test
    fun deletingWorkerDeletesAndAuditsEveryAssignment() = runBlocking {
        val teamId = repository.addTeam(projectA,
            TeamEntity(projectId = projectA, teamName = "Mechanical"), 20L)
        val workerId = repository.addWorker(projectA,
            WorkerEntity(projectId = projectA, teamId = teamId, fullName = "Worker Two",
                tradeRole = "Fitter", createdAtMillis = 21L), 21L)
        val first = repository.assignWorker(projectA,
            WorkerAssignmentEntity(projectId = projectA, workerId = workerId, teamId = teamId,
                workCategory = "SERVICE", locationCode = "GF-A",
                assignedDateCode = "2026-12-06", createdAtMillis = 22L), 22L)
        val second = repository.assignWorker(projectA,
            WorkerAssignmentEntity(projectId = projectA, workerId = workerId, teamId = teamId,
                workCategory = "RESIDENTIAL", locationCode = "P01-101",
                assignedDateCode = "2026-12-07", createdAtMillis = 23L), 23L)

        repository.deleteWorker(projectA, workerId, 24L)

        assertTrue(repository.observeWorkers(projectA).first().isEmpty())
        assertTrue(repository.observeAssignments(projectA).first().isEmpty())
        val logs = db.activityLogDao().observeAllLogs(projectA).first()
        assertEquals(2, logs.count { it.actionType == "WORKER_ASSIGNMENT_DELETE" })
        assertTrue(logs.any { it.actionType == "WORKER_ASSIGNMENT_DELETE" && it.affectedEntityId == first })
        assertTrue(logs.any { it.actionType == "WORKER_ASSIGNMENT_DELETE" && it.affectedEntityId == second })
        val deletion = logs.single { it.actionType == "WORKER_DELETE" }
        assertTrue(deletion.details.contains("2 assignments removed"))
    }

    @Test
    fun bulkAddCreatesWorkersAtomicallyWithOneAuditEventAndProjectIsolation() = runBlocking {
        val added = repository.addWorkersBulk(
            projectId = projectA,
            names = listOf(" Ahmed Ali ", "Sara Hassan", "Omar Khaled"),
            tradeRole = "Pipe Fitter",
            nowMillis = 35L
        )

        assertEquals(3, added)
        val workersA = repository.observeWorkers(projectA).first()
        assertEquals(3, workersA.size)
        assertEquals(setOf("Ahmed Ali", "Sara Hassan", "Omar Khaled"), workersA.map { it.fullName }.toSet())
        assertTrue(workersA.all { it.tradeRole == "Pipe Fitter" })
        assertTrue(repository.observeWorkers(projectB).first().isEmpty())

        val logs = db.activityLogDao().observeAllLogs(projectA).first()
        val bulkLog = logs.single { it.actionType == "WORKERS_BULK_ADD" }
        assertEquals("WORKER", bulkLog.affectedEntityType)
        assertEquals("3 workers", bulkLog.affectedCode)
        assertEquals("Bulk added 3 workers; role: Pipe Fitter", bulkLog.details)
        assertEquals(35L, bulkLog.timestampMillis)
        assertFalse(db.activityLogDao().observeAllLogs(projectB).first().any {
            it.actionType == "WORKERS_BULK_ADD"
        })
    }

    @Test
    fun bulkAddRejectsDuplicateNamesBeforeWritingAnyWorker() = runBlocking {
        repository.addWorker(
            projectA,
            WorkerEntity(projectId = projectA, fullName = "Existing Worker",
                tradeRole = "Welder", createdAtMillis = 36L),
            36L
        )

        val attempts = listOf<suspend () -> Unit>(
            { repository.addWorkersBulk(projectA, listOf("New Worker", "new worker"), "Welder", nowMillis = 37L) },
            { repository.addWorkersBulk(projectA, listOf("Another Worker", " existing worker "), "Welder", nowMillis = 38L) },
            { repository.addWorkersBulk(projectA, listOf("Valid Name"), " ", nowMillis = 39L) }
        )
        attempts.forEachIndexed { index, attempt ->
            var rejected = false
            try { attempt() } catch (_: IllegalArgumentException) { rejected = true }
            assertTrue("Bulk validation $index must reject invalid input", rejected)
        }

        val saved = repository.observeWorkers(projectA).first()
        assertEquals(1, saved.size)
        assertEquals("Existing Worker", saved.single().fullName)
        assertFalse(db.activityLogDao().observeAllLogs(projectA).first().any {
            it.actionType == "WORKERS_BULK_ADD"
        })
    }

    @Test
    fun peopleMutationsRejectForeignProjectRecords() = runBlocking {
        val teamB = repository.addTeam(projectB,
            TeamEntity(projectId = projectB, teamName = "Foreign Team"), 30L)
        val workerB = repository.addWorker(projectB,
            WorkerEntity(projectId = projectB, teamId = teamB, fullName = "Foreign Worker",
                tradeRole = "Welder", createdAtMillis = 31L), 31L)
        val assignmentB = repository.assignWorker(projectB,
            WorkerAssignmentEntity(projectId = projectB, workerId = workerB, teamId = teamB,
                workCategory = "SERVICE", locationCode = "B-ZONE",
                assignedDateCode = "2026-12-06", createdAtMillis = 32L), 32L)

        val attempts = listOf<suspend () -> Unit>(
            { repository.updateTeam(projectA, TeamEntity(id = teamB, projectId = projectA, teamName = "Forged")) },
            { repository.updateWorker(projectA, WorkerEntity(id = workerB, projectId = projectA,
                fullName = "Forged", tradeRole = "Welder", createdAtMillis = 31L)) },
            { repository.updateAssignment(projectA, WorkerAssignmentEntity(id = assignmentB,
                projectId = projectA, workerId = workerB, workCategory = "SERVICE",
                locationCode = "FORGED", assignedDateCode = "2026-12-06", createdAtMillis = 32L)) },
            { repository.deleteTeam(projectA, teamB) },
            { repository.deleteWorker(projectA, workerB) },
            { repository.deleteAssignment(projectA, assignmentB) }
        )
        attempts.forEachIndexed { index, attempt ->
            var rejected = false
            try { attempt() } catch (_: IllegalArgumentException) { rejected = true }
            assertTrue("Cross-project People operation $index must be rejected", rejected)
        }

        assertEquals(1, repository.observeTeams(projectB).first().size)
        assertEquals(1, repository.observeWorkers(projectB).first().size)
        assertEquals(1, repository.observeAssignments(projectB).first().size)
        assertTrue(db.activityLogDao().observeAllLogs(projectA).first().none {
            it.affectedEntityType in setOf("TEAM", "WORKER", "WORKER_ASSIGNMENT")
        })
    }

    @Test
    fun assignmentEditRollsBackWhenActivityLogInsertFails() = runBlocking {
        val workerId = repository.addWorker(projectA,
            WorkerEntity(projectId = projectA, fullName = "Worker Three",
                tradeRole = "Fitter", createdAtMillis = 40L), 40L)
        val assignmentId = repository.assignWorker(projectA,
            WorkerAssignmentEntity(projectId = projectA, workerId = workerId,
                workCategory = "SERVICE", locationCode = "GF-OLD",
                assignedDateCode = "2026-12-06", createdAtMillis = 41L), 41L)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_assignment_edit_log BEFORE INSERT ON activity_logs " +
                "WHEN NEW.actionType = 'WORKER_ASSIGNMENT_EDIT' " +
                "BEGIN SELECT RAISE(ABORT, 'forced assignment audit failure'); END"
        )

        var failed = false
        try {
            repository.updateAssignment(projectA, WorkerAssignmentEntity(
                id = assignmentId, projectId = projectA, workerId = workerId,
                workCategory = "SERVICE", locationCode = "GF-CHANGED",
                assignedDateCode = "2026-12-07", createdAtMillis = 41L
            ), 42L)
        } catch (_: Exception) {
            failed = true
        }

        assertTrue(failed)
        assertEquals("GF-OLD", repository.observeAssignments(projectA).first().single().locationCode)
        assertFalse(db.activityLogDao().observeAllLogs(projectA).first().any {
            it.actionType == "WORKER_ASSIGNMENT_EDIT"
        })
    }
}
