package com.example.chwtracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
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
}
