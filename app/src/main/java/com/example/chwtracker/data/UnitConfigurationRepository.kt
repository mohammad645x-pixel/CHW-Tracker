package com.example.chwtracker.data

import com.example.chwtracker.domain.UnitRoomRules

/**
 * The supported entry point for creating and copying unit configurations.
 *
 * Room validation runs before persistence, and the DAO performs each write inside
 * a database transaction so a partially configured unit cannot be left behind.
 */
class UnitConfigurationRepository(
    private val dao: ChwDao
) {
    suspend fun createUnit(
        locationId: Long,
        unitType: UnitType,
        selectedApartmentRooms: List<String> = emptyList(),
        townhouseRoomNames: List<String> = emptyList(),
        createdAt: Long
    ): Long {
        require(locationId > 0) { "A valid target location is required" }
        require(createdAt >= 0) { "Creation time cannot be negative" }

        val rooms = UnitRoomRules.buildRooms(
            unitType = unitType,
            selectedApartmentRooms = selectedApartmentRooms,
            townhouseRoomNames = townhouseRoomNames
        ).map { draft ->
            UnitRoomInput(
                roomKey = draft.roomKey,
                displayName = draft.displayName,
                isCustomName = draft.isCustomName
            )
        }

        return dao.createUnitConfiguration(
            locationId = locationId,
            unitType = unitType.name,
            rooms = rooms,
            createdAt = createdAt
        )
    }

    suspend fun createUnit(
        locationId: Long,
        unitType: String,
        roomNames: List<String>,
        createdAt: Long
    ): Long {
        require(locationId > 0) { "A valid target location is required" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        val normalizedType = unitType.trim()
        require(normalizedType.isNotEmpty()) { "Unit type cannot be blank" }
        val rooms = UnitRoomRules.buildCustomRooms(roomNames).map { draft ->
            UnitRoomInput(draft.roomKey, draft.displayName, draft.isCustomName)
        }
        return dao.createUnitConfiguration(locationId, normalizedType, rooms, createdAt)
    }

    /**
     * Copies room/FCU setup into a separate unit. The DAO deliberately does not
     * copy worker assignments, work stages, attendance or consultant handovers.
     */
    suspend fun copyUnit(
        sourceLocationId: Long,
        targetLocationId: Long,
        copiedAt: Long
    ): Long {
        require(sourceLocationId > 0 && targetLocationId > 0) {
            "Valid source and target locations are required"
        }
        require(copiedAt >= 0) { "Copy time cannot be negative" }
        return dao.copyUnitConfiguration(
            sourceLocationId = sourceLocationId,
            targetLocationId = targetLocationId,
            copiedAt = copiedAt
        )
    }
}
