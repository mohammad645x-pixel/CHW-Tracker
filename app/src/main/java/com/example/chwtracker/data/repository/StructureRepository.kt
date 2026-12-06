package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*

/** All structure writes are project-scoped and validate every parent before insertion. */
class StructureRepository(private val database: ChwAppDatabase) {
    private val dao get() = database.structureDao()

    fun observeServiceLevels(projectId: Long) = dao.observeServiceLevels(projectId)
    fun observeServiceZones(projectId: Long) = dao.observeServiceZones(projectId)
    fun observeTowers(projectId: Long) = dao.observeTowers(projectId)
    fun observeFloors(projectId: Long) = dao.observeFloors(projectId)
    fun observeUnits(projectId: Long) = dao.observeUnits(projectId)
    fun observeRooms(projectId: Long) = dao.observeRooms(projectId)
    fun observeUnitFcus(projectId: Long) = dao.observeUnitFcus(projectId)
    fun observeServiceEquipment(projectId: Long) = dao.observeServiceEquipment(projectId)

    private suspend fun requireProject(projectId: Long) {
        require(projectId > 0L && database.projectDao().projectExists(projectId)) { "Project not found" }
    }

    suspend fun addServiceLevel(projectId: Long, item: ServiceLevelEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        dao.insertServiceLevel(item)
    }
    suspend fun addServiceZone(projectId: Long, item: ServiceZoneEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        require(dao.ownsServiceLevel(projectId, item.serviceLevelId)) { "Service level belongs to another project or does not exist" }
        dao.insertServiceZone(item)
    }
    suspend fun addTower(projectId: Long, item: TowerEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        dao.insertTower(item)
    }
    suspend fun addFloor(projectId: Long, item: FloorEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        require(dao.ownsTower(projectId, item.towerId)) { "Tower belongs to another project or does not exist" }
        dao.insertFloor(item)
    }
    suspend fun addUnit(projectId: Long, item: UnitEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        require(dao.ownsFloor(projectId, item.floorId)) { "Floor belongs to another project or does not exist" }
        dao.insertUnit(item)
    }
    suspend fun addRoom(projectId: Long, item: RoomEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        require(dao.ownsUnit(projectId, item.unitId)) { "Unit belongs to another project or does not exist" }
        dao.insertRoom(item)
    }
    suspend fun addUnitFcu(projectId: Long, item: UnitFcuEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        require(dao.ownsUnit(projectId, item.unitId)) { "Unit belongs to another project or does not exist" }
        item.roomId?.let { require(dao.ownsRoom(projectId, it)) { "Room belongs to another project or does not exist" } }
        dao.insertUnitFcu(item)
    }
    suspend fun addServiceEquipment(projectId: Long, item: ServiceEquipmentEntity): Long = database.withTransaction {
        requireProject(projectId); require(item.projectId == projectId)
        require(dao.ownsServiceZone(projectId, item.serviceZoneId)) { "Service zone belongs to another project or does not exist" }
        dao.insertServiceEquipment(item)
    }
}
