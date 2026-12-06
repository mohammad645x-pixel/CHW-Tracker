package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*

/** Project-scoped structure writes. Parent ownership is checked in the same transaction. */
class StructureRepository(private val database: ChwAppDatabase) {
    private val dao get() = database.structureDao()
    private val logs get() = database.activityLogDao()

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

    private suspend fun record(
        projectId: Long, type: String, id: Long, code: String, action: String, now: Long
    ) {
        logs.insertLog(
            ActivityLogEntity(
                projectId = projectId, actionType = action, affectedEntityType = type,
                affectedEntityId = id, affectedCode = code, details = "Structure record $action",
                timestampMillis = now
            )
        )
    }

    suspend fun addServiceLevel(projectId: Long, item: ServiceLevelEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            val id = dao.insertServiceLevel(item)
            record(projectId, "SERVICE_LEVEL", id, item.levelCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateServiceLevel(projectId: Long, item: ServiceLevelEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsServiceLevel(projectId, item.id))
            dao.updateServiceLevel(item)
            record(projectId, "SERVICE_LEVEL", item.id, item.levelCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addServiceZone(projectId: Long, item: ServiceZoneEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            require(dao.ownsServiceLevel(projectId, item.serviceLevelId)) { "Service level belongs to another project or does not exist" }
            val id = dao.insertServiceZone(item)
            record(projectId, "SERVICE_ZONE", id, item.zoneCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateServiceZone(projectId: Long, item: ServiceZoneEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsServiceZone(projectId, item.id))
            require(dao.ownsServiceLevel(projectId, item.serviceLevelId)) { "Service level belongs to another project or does not exist" }
            dao.updateServiceZone(item)
            record(projectId, "SERVICE_ZONE", item.id, item.zoneCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addTower(projectId: Long, item: TowerEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            val id = dao.insertTower(item)
            record(projectId, "TOWER", id, item.towerCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateTower(projectId: Long, item: TowerEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsTower(projectId, item.id))
            dao.updateTower(item)
            record(projectId, "TOWER", item.id, item.towerCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addFloor(projectId: Long, item: FloorEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            require(dao.ownsTower(projectId, item.towerId)) { "Tower belongs to another project or does not exist" }
            val id = dao.insertFloor(item)
            record(projectId, "FLOOR", id, item.floorCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateFloor(projectId: Long, item: FloorEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsFloor(projectId, item.id))
            require(dao.ownsTower(projectId, item.towerId)) { "Tower belongs to another project or does not exist" }
            dao.updateFloor(item)
            record(projectId, "FLOOR", item.id, item.floorCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addUnit(projectId: Long, item: UnitEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            require(dao.ownsFloor(projectId, item.floorId)) { "Floor belongs to another project or does not exist" }
            val id = dao.insertUnit(item)
            record(projectId, "UNIT", id, item.unitCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateUnit(projectId: Long, item: UnitEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsUnit(projectId, item.id))
            require(dao.ownsFloor(projectId, item.floorId)) { "Floor belongs to another project or does not exist" }
            dao.updateUnit(item)
            record(projectId, "UNIT", item.id, item.unitCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addRoom(projectId: Long, item: RoomEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            require(dao.ownsUnit(projectId, item.unitId)) { "Unit belongs to another project or does not exist" }
            val id = dao.insertRoom(item)
            record(projectId, "ROOM", id, item.roomCode.ifBlank { item.roomName }, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateRoom(projectId: Long, item: RoomEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsRoomForUnit(projectId, item.id, item.unitId))
            require(dao.ownsUnit(projectId, item.unitId)) { "Unit belongs to another project or does not exist" }
            dao.updateRoom(item)
            record(projectId, "ROOM", item.id, item.roomCode.ifBlank { item.roomName }, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addUnitFcu(projectId: Long, item: UnitFcuEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            require(dao.ownsUnit(projectId, item.unitId)) { "Unit belongs to another project or does not exist" }
            item.roomId?.let {
                require(dao.ownsRoomForUnit(projectId, it, item.unitId)) {
                    "Room must belong to the selected unit in this project"
                }
            }
            val id = dao.insertUnitFcu(item)
            record(projectId, "UNIT_FCU", id, item.fcuCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateUnitFcu(projectId: Long, item: UnitFcuEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsUnitFcu(projectId, item.id))
            require(dao.ownsUnit(projectId, item.unitId)) { "Unit belongs to another project or does not exist" }
            item.roomId?.let {
                require(dao.ownsRoomForUnit(projectId, it, item.unitId)) {
                    "Room must belong to the selected unit in this project"
                }
            }
            dao.updateUnitFcu(item)
            record(projectId, "UNIT_FCU", item.id, item.fcuCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun addServiceEquipment(projectId: Long, item: ServiceEquipmentEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId); require(item.id == 0L && item.projectId == projectId)
            require(dao.ownsServiceZone(projectId, item.serviceZoneId)) { "Service zone belongs to another project or does not exist" }
            val id = dao.insertServiceEquipment(item)
            record(projectId, "SERVICE_EQUIPMENT", id, item.equipmentCode, "STRUCTURE_ADD", nowMillis)
            id
        }

    suspend fun updateServiceEquipment(projectId: Long, item: ServiceEquipmentEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(item.projectId == projectId && dao.ownsServiceEquipment(projectId, item.id))
            require(dao.ownsServiceZone(projectId, item.serviceZoneId)) { "Service zone belongs to another project or does not exist" }
            dao.updateServiceEquipment(item)
            record(projectId, "SERVICE_EQUIPMENT", item.id, item.equipmentCode, "STRUCTURE_EDIT", nowMillis)
        }

    suspend fun deleteServiceLevel(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getServiceLevel(projectId, id) ?: throw IllegalArgumentException("Service level not found")
        check(dao.deleteServiceLevel(projectId, id) == 1); record(projectId, "SERVICE_LEVEL", id, item.levelCode, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteServiceZone(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getServiceZone(projectId, id) ?: throw IllegalArgumentException("Service zone not found")
        check(dao.deleteServiceZone(projectId, id) == 1); record(projectId, "SERVICE_ZONE", id, item.zoneCode, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteTower(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getTower(projectId, id) ?: throw IllegalArgumentException("Tower not found")
        check(dao.deleteTower(projectId, id) == 1); record(projectId, "TOWER", id, item.towerCode, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteFloor(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getFloor(projectId, id) ?: throw IllegalArgumentException("Floor not found")
        check(dao.deleteFloor(projectId, id) == 1); record(projectId, "FLOOR", id, item.floorCode, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteUnit(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getUnit(projectId, id) ?: throw IllegalArgumentException("Unit not found")
        check(dao.deleteUnit(projectId, id) == 1); record(projectId, "UNIT", id, item.unitCode, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteRoom(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getRoom(projectId, id) ?: throw IllegalArgumentException("Room not found")
        check(dao.deleteRoom(projectId, id) == 1); record(projectId, "ROOM", id, item.roomCode.ifBlank { item.roomName }, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteUnitFcu(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getUnitFcu(projectId, id) ?: throw IllegalArgumentException("FCU not found")
        check(dao.deleteUnitFcu(projectId, id) == 1); record(projectId, "UNIT_FCU", id, item.fcuCode, "STRUCTURE_DELETE", nowMillis)
    }
    suspend fun deleteServiceEquipment(projectId: Long, id: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val item = dao.getServiceEquipment(projectId, id) ?: throw IllegalArgumentException("Equipment not found")
        check(dao.deleteServiceEquipment(projectId, id) == 1); record(projectId, "SERVICE_EQUIPMENT", id, item.equipmentCode, "STRUCTURE_DELETE", nowMillis)
    }

}

