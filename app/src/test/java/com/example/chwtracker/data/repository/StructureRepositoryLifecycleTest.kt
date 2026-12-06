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
class StructureRepositoryLifecycleTest {
    private lateinit var db: ChwAppDatabase
    private lateinit var repository: StructureRepository
    private var projectA = 0L
    private var projectB = 0L

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ChwAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = StructureRepository(db)
        val projects = ProjectRepository(db)
        projectA = projects.create(ProjectEntity(
            projectCode = "A", projectName = "Project A",
            createdAtMillis = 1L, updatedAtMillis = 1L
        ))
        projectB = projects.create(ProjectEntity(
            projectCode = "B", projectName = "Project B",
            createdAtMillis = 1L, updatedAtMillis = 1L
        ))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun everyStructureEntitySupportsAuditedCreateUpdateAndDelete() = runBlocking {
        val level = repository.addServiceLevel(projectA,
            ServiceLevelEntity(projectId = projectA, levelCode = "GF", levelName = "Ground"), 10L)
        val zone = repository.addServiceZone(projectA,
            ServiceZoneEntity(projectId = projectA, serviceLevelId = level, zoneCode = "GF-Z01"), 11L)
        val tower = repository.addTower(projectA,
            TowerEntity(projectId = projectA, towerCode = "T1", towerName = "Tower 1"), 12L)
        val floor = repository.addFloor(projectA,
            FloorEntity(projectId = projectA, towerId = tower, floorCode = "01"), 13L)
        val unit = repository.addUnit(projectA,
            UnitEntity(projectId = projectA, floorId = floor, unitCode = "TH-B2", unitType = "TOWNHOUSE"), 14L)
        val room = repository.addRoom(projectA,
            RoomEntity(projectId = projectA, unitId = unit, roomCode = "LIV", roomName = "Living"), 15L)
        val fcu = repository.addUnitFcu(projectA,
            UnitFcuEntity(projectId = projectA, unitId = unit, roomId = room, fcuCode = "FCU-01"), 16L)
        val equipment = repository.addServiceEquipment(projectA,
            ServiceEquipmentEntity(projectId = projectA, serviceZoneId = zone,
                equipmentCode = "P-01", equipmentType = "PUMP"), 17L)

        repository.updateServiceLevel(projectA,
            ServiceLevelEntity(id = level, projectId = projectA, levelCode = "GF", levelName = "Ground Floor"), 20L)
        repository.updateServiceZone(projectA,
            ServiceZoneEntity(id = zone, projectId = projectA, serviceLevelId = level,
                zoneCode = "GF-Z01", zoneName = "North"), 21L)
        repository.updateTower(projectA,
            TowerEntity(id = tower, projectId = projectA, towerCode = "T1", towerName = "Tower One"), 22L)
        repository.updateFloor(projectA,
            FloorEntity(id = floor, projectId = projectA, towerId = tower,
                floorCode = "01", floorName = "First Floor"), 23L)
        repository.updateUnit(projectA,
            UnitEntity(id = unit, projectId = projectA, floorId = floor,
                unitCode = "TH-B2", unitType = "CUSTOM_TOWNHOUSE"), 24L)
        repository.updateRoom(projectA,
            RoomEntity(id = room, projectId = projectA, unitId = unit,
                roomCode = "LIV", roomName = "Living Room"), 25L)
        repository.updateUnitFcu(projectA,
            UnitFcuEntity(id = fcu, projectId = projectA, unitId = unit,
                roomId = room, fcuCode = "FCU-01", fcuModel = "Updated Model"), 26L)
        repository.updateServiceEquipment(projectA,
            ServiceEquipmentEntity(id = equipment, projectId = projectA, serviceZoneId = zone,
                equipmentCode = "P-01", equipmentType = "PUMP", description = "Updated"), 27L)

        val beforeDelete = db.activityLogDao().observeAllLogs(projectA).first()
        assertEquals(17, beforeDelete.size)
        assertEquals(8, beforeDelete.count { it.actionType == "STRUCTURE_ADD" })
        assertEquals(8, beforeDelete.count { it.actionType == "STRUCTURE_EDIT" })

        repository.deleteServiceEquipment(projectA, equipment, 30L)
        repository.deleteUnitFcu(projectA, fcu, 31L)
        repository.deleteRoom(projectA, room, 32L)
        repository.deleteUnit(projectA, unit, 33L)
        repository.deleteFloor(projectA, floor, 34L)
        repository.deleteTower(projectA, tower, 35L)
        repository.deleteServiceZone(projectA, zone, 36L)
        repository.deleteServiceLevel(projectA, level, 37L)

        val allLogs = db.activityLogDao().observeAllLogs(projectA).first()
        assertEquals(25, allLogs.size)
        assertEquals(8, allLogs.count { it.actionType == "STRUCTURE_DELETE" })
        assertTrue(allLogs.all { it.projectId == projectA })
        assertTrue(repository.observeServiceLevels(projectA).first().isEmpty())
        assertTrue(repository.observeServiceZones(projectA).first().isEmpty())
        assertTrue(repository.observeTowers(projectA).first().isEmpty())
        assertTrue(repository.observeFloors(projectA).first().isEmpty())
        assertTrue(repository.observeUnits(projectA).first().isEmpty())
        assertTrue(repository.observeRooms(projectA).first().isEmpty())
        assertTrue(repository.observeUnitFcus(projectA).first().isEmpty())
        assertTrue(repository.observeServiceEquipment(projectA).first().isEmpty())
        Unit
    }

    @Test
    fun updateAndDeleteRejectForeignProjectRecordsAndParents() = runBlocking {
        val levelA = repository.addServiceLevel(projectA,
            ServiceLevelEntity(projectId = projectA, levelCode = "GF", levelName = "Ground"))
        val levelB = repository.addServiceLevel(projectB,
            ServiceLevelEntity(projectId = projectB, levelCode = "GF", levelName = "Ground"))
        val zoneA = repository.addServiceZone(projectA,
            ServiceZoneEntity(projectId = projectA, serviceLevelId = levelA, zoneCode = "A-ZONE"))
        val zoneB = repository.addServiceZone(projectB,
            ServiceZoneEntity(projectId = projectB, serviceLevelId = levelB, zoneCode = "B-ZONE"))

        var rejected = false
        try {
            repository.updateServiceZone(projectA, ServiceZoneEntity(
                id = zoneB, projectId = projectA, serviceLevelId = levelA, zoneCode = "FORGED"
            ))
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("A foreign project's row must not be updated", rejected)

        rejected = false
        try {
            repository.updateServiceZone(projectA, ServiceZoneEntity(
                id = zoneA, projectId = projectA, serviceLevelId = levelB, zoneCode = "CROSS-PARENT"
            ))
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("A row must not be re-parented across projects", rejected)

        rejected = false
        try {
            repository.deleteServiceZone(projectA, zoneB)
        } catch (_: IllegalArgumentException) {
            rejected = true
        }
        assertTrue("A foreign project's row must not be deleted", rejected)
        assertTrue(db.structureDao().ownsServiceZone(projectB, zoneB))
        assertTrue(db.structureDao().ownsServiceZone(projectA, zoneA))
        Unit
    }

    @Test
    fun deleteRejectsForeignProjectRowsForAllEightStructureTypes() = runBlocking {
        val level = repository.addServiceLevel(projectB,
            ServiceLevelEntity(projectId = projectB, levelCode = "GF", levelName = "Ground"))
        val zone = repository.addServiceZone(projectB,
            ServiceZoneEntity(projectId = projectB, serviceLevelId = level, zoneCode = "ZONE"))
        val tower = repository.addTower(projectB,
            TowerEntity(projectId = projectB, towerCode = "T1", towerName = "Tower"))
        val floor = repository.addFloor(projectB,
            FloorEntity(projectId = projectB, towerId = tower, floorCode = "01"))
        val unit = repository.addUnit(projectB,
            UnitEntity(projectId = projectB, floorId = floor, unitCode = "U-01", unitType = "OPEN"))
        val room = repository.addRoom(projectB,
            RoomEntity(projectId = projectB, unitId = unit, roomCode = "R1", roomName = "Room"))
        val fcu = repository.addUnitFcu(projectB,
            UnitFcuEntity(projectId = projectB, unitId = unit, fcuCode = "FCU-01"))
        val equipment = repository.addServiceEquipment(projectB,
            ServiceEquipmentEntity(projectId = projectB, serviceZoneId = zone,
                equipmentCode = "P-01", equipmentType = "PUMP"))

        val rejected = listOf<suspend () -> Unit>(
            { repository.deleteServiceLevel(projectA, level) },
            { repository.deleteServiceZone(projectA, zone) },
            { repository.deleteTower(projectA, tower) },
            { repository.deleteFloor(projectA, floor) },
            { repository.deleteUnit(projectA, unit) },
            { repository.deleteRoom(projectA, room) },
            { repository.deleteUnitFcu(projectA, fcu) },
            { repository.deleteServiceEquipment(projectA, equipment) }
        )
        rejected.forEachIndexed { index, operation ->
            var didReject = false
            try {
                operation()
            } catch (_: IllegalArgumentException) {
                didReject = true
            }
            assertTrue("Foreign delete must be rejected for structure type index $index", didReject)
        }
        assertTrue(repository.observeServiceLevels(projectB).first().any { it.id == level })
        assertTrue(repository.observeServiceZones(projectB).first().any { it.id == zone })
        assertTrue(repository.observeTowers(projectB).first().any { it.id == tower })
        assertTrue(repository.observeFloors(projectB).first().any { it.id == floor })
        assertTrue(repository.observeUnits(projectB).first().any { it.id == unit })
        assertTrue(repository.observeRooms(projectB).first().any { it.id == room })
        assertTrue(repository.observeUnitFcus(projectB).first().any { it.id == fcu })
        assertTrue(repository.observeServiceEquipment(projectB).first().any { it.id == equipment })
        assertFalse(db.activityLogDao().observeAllLogs(projectA).first()
            .any { it.actionType == "STRUCTURE_DELETE" })
    }

    @Test
    fun auditFailureRollsBackStructureMutation() = runBlocking {
        val level = repository.addServiceLevel(projectA,
            ServiceLevelEntity(projectId = projectA, levelCode = "GF", levelName = "Ground"), 40L)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_structure_edit_log BEFORE INSERT ON activity_logs " +
                "WHEN NEW.actionType = 'STRUCTURE_EDIT' " +
                "BEGIN SELECT RAISE(ABORT, 'forced structure audit failure'); END"
        )

        var failed = false
        try {
            repository.updateServiceLevel(projectA, ServiceLevelEntity(
                id = level, projectId = projectA, levelCode = "GF", levelName = "Changed"
            ), 41L)
        } catch (_: Exception) {
            failed = true
        }

        assertTrue("The audit failure should abort the transaction", failed)
        assertEquals("Ground", db.structureDao().getServiceLevel(projectA, level)?.levelName)
        assertFalse(db.activityLogDao().observeAllLogs(projectA).first()
            .any { it.actionType == "STRUCTURE_EDIT" })
        Unit
    }
}
