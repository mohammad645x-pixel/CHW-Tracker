package com.example.chwtracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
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
        a = projects.create(ProjectEntity(projectCode = "A", projectName = "A", createdAtMillis = 1, updatedAtMillis = 1))
        b = projects.create(ProjectEntity(projectCode = "B", projectName = "B", createdAtMillis = 1, updatedAtMillis = 1))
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

        val stageB = WorkStageEntity(
            projectId = b, workCategory = "SERVICE", targetType = "SERVICE_ZONE",
            targetId = 1, targetCode = "B-ZONE", stageOrder = 1,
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

}
