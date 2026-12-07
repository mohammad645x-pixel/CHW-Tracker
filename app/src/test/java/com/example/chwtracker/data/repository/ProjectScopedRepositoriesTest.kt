package com.example.chwtracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectScopedRepositoriesTest {
    private lateinit var db: ChwAppDatabase
    private lateinit var structure: StructureRepository
    private lateinit var people: PeopleRepository
    private var a = 0L
    private var b = 0L

    @Before fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChwAppDatabase::class.java).allowMainThreadQueries().build()
        structure = StructureRepository(db)
        people = PeopleRepository(db)
        val projects = ProjectRepository(db)
        a = projects.create(ProjectEntity(projectCode = "A", projectName = "A", projectCategory = "SERVICE", createdAtMillis = 1, updatedAtMillis = 1))
        b = projects.create(ProjectEntity(projectCode = "B", projectName = "B", projectCategory = "SERVICE", createdAtMillis = 1, updatedAtMillis = 1))
    }

    @After fun tearDown() { db.close() }

    private suspend fun mustReject(block: suspend () -> Unit) {
        var rejected = false
        try { block() } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue("Cross-project relationship must be rejected", rejected)
    }

    @Test fun serviceZoneCannotReferenceAnotherProjectsLevel() = runBlocking {
        val levelB = structure.addServiceLevel(b, ServiceLevelEntity(projectId = b, levelCode = "GF", levelName = "Ground"))
        mustReject {
            structure.addServiceZone(a, ServiceZoneEntity(projectId = a, serviceLevelId = levelB, zoneCode = "PART-X"))
        }
    }

    @Test fun floorAndUnitCannotReferenceAnotherProjectsParents() = runBlocking {
        val towerB = structure.addTower(b, TowerEntity(projectId = b, towerCode = "T-B"))
        mustReject {
            structure.addFloor(a, FloorEntity(projectId = a, towerId = towerB, floorCode = "01"))
        }
        val towerA = structure.addTower(a, TowerEntity(projectId = a, towerCode = "T-A"))
        val floorA = structure.addFloor(a, FloorEntity(projectId = a, towerId = towerA, floorCode = "01"))
        val floorB = structure.addFloor(b, FloorEntity(projectId = b, towerId = towerB, floorCode = "01"))
        mustReject {
            structure.addUnit(a, UnitEntity(projectId = a, floorId = floorB, unitCode = "TH-B2", unitType = "TOWNHOUSE"))
        }
        // Unit code and type remain separate, open text values.
        structure.addUnit(a, UnitEntity(projectId = a, floorId = floorA, unitCode = "TH-B2", unitType = "CUSTOM_TYPE"))
        Unit // Keep this JUnit @Test method's JVM return type void.
    }

    @Test fun workerTeamAndAssignmentCannotCrossProjects() = runBlocking {
        val teamB = people.addTeam(b, TeamEntity(projectId = b, teamName = "Team B"))
        mustReject {
            people.addWorker(a, WorkerEntity(projectId = a, teamId = teamB, fullName = "Worker A", tradeRole = "Fitter", createdAtMillis = 1))
        }
        val workerA = people.addWorker(a, WorkerEntity(projectId = a, fullName = "Worker A", tradeRole = "Fitter", createdAtMillis = 1))
        mustReject {
            people.assignWorker(a, WorkerAssignmentEntity(
                projectId = a, workerId = workerA, teamId = teamB, workCategory = "SERVICE",
                locationCode = "GF-PART-01", assignedDateCode = "2026-12-06", createdAtMillis = 2
            ))
        }
    }


    @Test fun roomsFcusAndServiceEquipmentCannotCrossProjects() = runBlocking {
        val levelA = structure.addServiceLevel(a, ServiceLevelEntity(projectId = a, levelCode = "GF", levelName = "Ground"))
        val levelB = structure.addServiceLevel(b, ServiceLevelEntity(projectId = b, levelCode = "GF", levelName = "Ground"))
        val zoneB = structure.addServiceZone(b, ServiceZoneEntity(projectId = b, serviceLevelId = levelB, zoneCode = "B-ZONE"))
        mustReject {
            structure.addServiceEquipment(a, ServiceEquipmentEntity(
                projectId = a, serviceZoneId = zoneB, equipmentCode = "P-01", equipmentType = "PUMP"
            ))
        }

        val towerA = structure.addTower(a, TowerEntity(projectId = a, towerCode = "A-T"))
        val towerB = structure.addTower(b, TowerEntity(projectId = b, towerCode = "B-T"))
        val floorA = structure.addFloor(a, FloorEntity(projectId = a, towerId = towerA, floorCode = "01"))
        val floorB = structure.addFloor(b, FloorEntity(projectId = b, towerId = towerB, floorCode = "01"))
        val unitA = structure.addUnit(a, UnitEntity(projectId = a, floorId = floorA, unitCode = "A-101", unitType = "APARTMENT"))
        val unitB = structure.addUnit(b, UnitEntity(projectId = b, floorId = floorB, unitCode = "B-101", unitType = "VILLA"))
        val roomB = structure.addRoom(b, RoomEntity(projectId = b, unitId = unitB, roomName = "Living"))

        mustReject {
            structure.addRoom(a, RoomEntity(projectId = a, unitId = unitB, roomName = "Wrong parent"))
        }
        mustReject {
            structure.addUnitFcu(a, UnitFcuEntity(projectId = a, unitId = unitB, fcuCode = "FCU-B"))
        }
        mustReject {
            structure.addUnitFcu(a, UnitFcuEntity(projectId = a, unitId = unitA, roomId = roomB, fcuCode = "FCU-X"))
        }
        // A room in the same project is still invalid when it belongs to a different unit.
        val otherUnitA = structure.addUnit(a, UnitEntity(
            projectId = a, floorId = floorA, unitCode = "A-102", unitType = "APARTMENT"
        ))
        val otherRoomA = structure.addRoom(a, RoomEntity(
            projectId = a, unitId = otherUnitA, roomName = "Bedroom"
        ))
        mustReject {
            structure.addUnitFcu(a, UnitFcuEntity(
                projectId = a, unitId = unitA, roomId = otherRoomA, fcuCode = "FCU-WRONG-UNIT"
            ))
        }
        mustReject {
            structure.updateUnit(a, UnitEntity(
                id = unitB, projectId = a, floorId = floorA, unitCode = "B-101", unitType = "VILLA"
            ))
        }
    }

    @Test fun peopleUpdatesAndAssignmentsValidateEveryReferencedProject() = runBlocking {
        val teamA = people.addTeam(a, TeamEntity(projectId = a, teamName = "Team A"))
        val teamB = people.addTeam(b, TeamEntity(projectId = b, teamName = "Team B"))
        val workerA = people.addWorker(a, WorkerEntity(
            projectId = a, teamId = teamA, fullName = "Worker A", tradeRole = "Fitter", createdAtMillis = 1
        ))
        val workerB = people.addWorker(b, WorkerEntity(
            projectId = b, teamId = teamB, fullName = "Worker B", tradeRole = "Fitter", createdAtMillis = 1
        ))

        // addTeam/addWorker return generated Long IDs, so construct forged update
        // payloads explicitly while preserving the foreign project's entity IDs.
        mustReject {
            people.updateTeam(a, TeamEntity(
                id = teamB, projectId = a, teamName = "Forged Team B"
            ))
        }
        mustReject {
            people.updateWorker(a, WorkerEntity(
                id = workerB, projectId = a, teamId = teamB,
                fullName = "Forged Worker B", tradeRole = "Fitter", createdAtMillis = 1
            ))
        }

        val levelB = structure.addServiceLevel(b, ServiceLevelEntity(projectId = b, levelCode = "GF", levelName = "Ground"))
        val zoneB = structure.addServiceZone(b, ServiceZoneEntity(projectId = b, serviceLevelId = levelB, zoneCode = "B-ZONE"))
        val stageB = WorkStageEntity(
            projectId = b, workCategory = "SERVICE", targetType = "SERVICE_ZONE",
            targetId = zoneB, targetCode = "B-ZONE", stageOrder = 1,
            stageCode = "PIPE_SCOPE", stageTitle = "Pipe Scope", updatedAtMillis = 1
        )
        db.workStageDao().insertStages(listOf(stageB))
        val storedStage = db.workStageDao().observeStagesByProject(b)
        // Resolve the generated stage ID through the DAO's scoped read query.
        val stageId = db.query("SELECT id FROM work_stages WHERE projectId = $b LIMIT 1", null)
            .use { cursor -> cursor.moveToFirst(); cursor.getLong(0) }

        mustReject {
            people.assignWorker(a, WorkerAssignmentEntity(
                projectId = a, workerId = workerA, workCategory = "SERVICE",
                locationCode = "A-ZONE", workStageId = stageId,
                assignedDateCode = "2026-12-06", createdAtMillis = 2
            ))
        }
    }


    @Test fun projectDeletionKeepsOldHistoryAndWritesDeleteEvent() = runBlocking {
        val repository = ProjectRepository(db)
        val before = db.activityLogDao().observeAllLogs(a).first()
        assertEquals(1, before.size)

        repository.delete(a, nowMillis = 500L)

        assertFalse(db.projectDao().projectExists(a))
        val after = db.activityLogDao().observeAllLogs(a).first()
        assertEquals(2, after.size)
        assertTrue(after.any { it.actionType == "PROJECT_CREATE" })
        val deletion = after.single { it.actionType == "PROJECT_DELETE" }
        assertEquals(a, deletion.projectId)
        assertEquals(a, deletion.affectedEntityId)
        assertEquals("A", deletion.affectedCode)
    }

    @Test fun projectDeleteRollsBackWhenAuditInsertFails() = runBlocking {
        val repository = ProjectRepository(db)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_project_delete_log BEFORE INSERT ON activity_logs " +
                "WHEN NEW.actionType = 'PROJECT_DELETE' BEGIN SELECT RAISE(ABORT, 'forced audit failure'); END"
        )

        var failed = false
        try {
            repository.delete(a, nowMillis = 600L)
        } catch (_: Exception) {
            failed = true
        }

        assertTrue(failed)
        assertTrue(db.projectDao().projectExists(a))
        assertEquals(1, db.activityLogDao().observeAllLogs(a).first().size)
    }

    @Test fun structureDeleteWritesAuditEventAtomically() = runBlocking {
        val level = structure.addServiceLevel(a, ServiceLevelEntity(projectId = a, levelCode = "GF", levelName = "Ground"))
        val zone = structure.addServiceZone(a, ServiceZoneEntity(projectId = a, serviceLevelId = level, zoneCode = "GF-01"))
        structure.deleteServiceZone(a, zone, nowMillis = 700L)
        val log = db.activityLogDao().observeAllLogs(a).first().single { it.actionType == "STRUCTURE_DELETE" }
        assertEquals("SERVICE_ZONE", log.affectedEntityType)
        assertEquals(zone, log.affectedEntityId)
        assertFalse(db.structureDao().ownsServiceZone(a, zone))
    }

    @Test fun deletingWorkerLogsAssignmentsBeforeCascade() = runBlocking {
        val team = people.addTeam(a, TeamEntity(projectId = a, teamName = "Piping"))
        val worker = people.addWorker(a, WorkerEntity(
            projectId = a, teamId = team, workerCode = "W-01", fullName = "Worker One",
            tradeRole = "Pipe Fitter", createdAtMillis = 10L
        ))
        val assignment = people.assignWorker(a, WorkerAssignmentEntity(
            projectId = a, workerId = worker, teamId = team, workCategory = "SERVICE",
            locationCode = "GF-ZONE-01", assignedDateCode = "2026-12-06", createdAtMillis = 20L
        ))
        people.deleteWorker(a, worker, nowMillis = 800L)
        val logs = db.activityLogDao().observeAllLogs(a).first()
        assertTrue(logs.any { it.actionType == "WORKER_ASSIGNMENT_DELETE" && it.affectedEntityId == assignment })
        assertTrue(logs.any { it.actionType == "WORKER_DELETE" && it.affectedEntityId == worker })
        assertFalse(db.peopleDao().ownsWorker(a, worker))
    }

    @Test fun deletingTeamDetachesWorkersAndAssignmentsAndWritesAudit() = runBlocking {
        val team = people.addTeam(a, TeamEntity(projectId = a, teamName = "Piping"))
        val worker = people.addWorker(a, WorkerEntity(projectId = a, teamId = team, fullName = "Worker One", tradeRole = "Pipe Fitter", createdAtMillis = 10L))
        val assignment = people.assignWorker(a, WorkerAssignmentEntity(projectId = a, workerId = worker, teamId = team, workCategory = "SERVICE", locationCode = "GF-ZONE-01", assignedDateCode = "2026-12-06", createdAtMillis = 20L))
        people.deleteTeam(a, team, nowMillis = 900L)
        assertFalse(db.peopleDao().ownsTeam(a, team))
        assertTrue(db.peopleDao().ownsWorker(a, worker))
        assertEquals(null, db.peopleDao().getWorker(a, worker)?.teamId)
        assertEquals(null, db.peopleDao().getAssignment(a, assignment)?.teamId)
        val log = db.activityLogDao().observeAllLogs(a).first().single { it.actionType == "TEAM_DELETE" }
        assertEquals(team, log.affectedEntityId)
        assertTrue(log.details.contains("detached 1 workers and 1 assignments"))
    }

    @Test fun deletingTeamRollsBackDetachmentWhenAuditInsertFails() = runBlocking {
        val team = people.addTeam(a, TeamEntity(projectId = a, teamName = "Piping"))
        val worker = people.addWorker(a, WorkerEntity(projectId = a, teamId = team, fullName = "Worker One", tradeRole = "Pipe Fitter", createdAtMillis = 10L))
        val assignment = people.assignWorker(a, WorkerAssignmentEntity(projectId = a, workerId = worker, teamId = team, workCategory = "SERVICE", locationCode = "GF-ZONE-01", assignedDateCode = "2026-12-06", createdAtMillis = 20L))
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_team_delete_log BEFORE INSERT ON activity_logs WHEN NEW.actionType = 'TEAM_DELETE' BEGIN SELECT RAISE(ABORT, 'forced team audit failure'); END")
        var failed = false
        try { people.deleteTeam(a, team, nowMillis = 950L) } catch (_: Exception) { failed = true }
        assertTrue(failed)
        assertTrue(db.peopleDao().ownsTeam(a, team))
        assertEquals(team, db.peopleDao().getWorker(a, worker)?.teamId)
        assertEquals(team, db.peopleDao().getAssignment(a, assignment)?.teamId)
        assertFalse(db.activityLogDao().observeAllLogs(a).first().any { it.actionType == "TEAM_DELETE" })
    }

    @Test fun stageTransitionsRejectMissingOrCrossProjectTargets() = runBlocking {
        val levelB = structure.addServiceLevel(b, ServiceLevelEntity(projectId = b, levelCode = "GF", levelName = "Ground"))
        val zoneB = structure.addServiceZone(b, ServiceZoneEntity(projectId = b, serviceLevelId = levelB, zoneCode = "B-ZONE"))
        val invalid = WorkStageEntity(projectId = a, workCategory = "SERVICE", targetType = "SERVICE_ZONE", targetId = 404L, targetCode = "MISSING", stageOrder = 1, stageCode = "PIPE_SCOPE", stageTitle = "Pipe Scope", updatedAtMillis = 1L)
        val foreign = invalid.copy(targetId = zoneB, targetCode = "B-ZONE")
        db.workStageDao().insertStages(listOf(invalid, foreign))
        val stages = db.workStageDao().observeStagesByProject(a).first()
        val repository = WorkStageRepository(db)
        stages.forEach { stage ->
            var rejected = false
            try { repository.transitionStage(a, stage.id, "READY", 980L) } catch (_: IllegalArgumentException) { rejected = true }
            assertTrue("Invalid target must be rejected", rejected)
            assertEquals("NOT_READY", db.workStageDao().getStage(a, stage.id)?.workStatus)
        }
    }
    @Test fun ordinaryStageTransitionsAreValidatedAndAudited() = runBlocking {
        val level = structure.addServiceLevel(a, ServiceLevelEntity(projectId = a, levelCode = "GF", levelName = "Ground"))
        val zone = structure.addServiceZone(a, ServiceZoneEntity(projectId = a, serviceLevelId = level, zoneCode = "GF-ZONE-01"))
        val stage = WorkStageEntity(
            projectId = a, workCategory = "SERVICE", targetType = "SERVICE_ZONE",
            targetId = zone, targetCode = "GF-ZONE-01", stageOrder = 1,
            stageCode = "PIPE_SCOPE", stageTitle = "Pipe Scope", updatedAtMillis = 1L
        )
        db.workStageDao().insertStages(listOf(stage))
        val stageId = db.workStageDao().observeStagesByProject(a).first().single().id
        val repository = WorkStageRepository(db)

        repository.transitionStage(a, stageId, "READY", 900L)
        repository.transitionStage(a, stageId, "IN_PROGRESS", 1_000L)
        repository.transitionStage(a, stageId, "ON_HOLD", 1_100L)
        repository.transitionStage(a, stageId, "IN_PROGRESS", 1_200L)
        repository.transitionStage(a, stageId, "COMPLETED", 1_300L)

        val saved = db.workStageDao().getStage(a, stageId)
        assertEquals("COMPLETED", saved?.workStatus)
        assertEquals(1_000L, saved?.startedAtMillis)
        assertEquals(1_300L, saved?.completedAtMillis)
        val actions = db.activityLogDao().observeAllLogs(a).first().map { it.actionType }
        assertTrue(actions.containsAll(listOf("STAGE_READY", "STAGE_START", "STAGE_HOLD", "STAGE_RESUME", "STAGE_COMPLETE")))

        var rejected = false
        try {
            repository.transitionStage(a, stageId, "READY", 1_400L)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue(rejected)
    }


}
