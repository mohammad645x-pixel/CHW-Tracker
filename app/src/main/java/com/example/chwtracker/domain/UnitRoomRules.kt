package com.example.chwtracker.domain

import com.example.chwtracker.data.UnitType
import java.util.Locale

/** A validated room definition ready to be persisted with its FCU. */
data class UnitRoomDraft(
    val roomKey: String,
    val displayName: String,
    val isCustomName: Boolean
)

/**
 * Enforces the agreed room-catalog rules independently of the UI:
 * apartments may select only from the fixed catalog; townhouses may use
 * user-entered room names. This class performs no database writes.
 */
object UnitRoomRules {
    private data class CatalogRoom(val key: String, val label: String)

    private val apartmentCatalog = listOf(
        CatalogRoom("LIVING", "Living"),
        CatalogRoom("MBR", "MBR"),
        CatalogRoom("BR02", "BR02"),
        CatalogRoom("BR03", "BR03"),
        CatalogRoom("MR", "MR")
    )

    fun apartmentRoomOptions(): List<String> = apartmentCatalog.map(CatalogRoom::label)

    /** Flexible room catalog independent of the project-defined unit type. */
    fun buildCustomRooms(roomNames: List<String>): List<UnitRoomDraft> {
        val cleaned = roomNames.map(String::trim)
        require(cleaned.none(String::isBlank)) { "Room names cannot be blank" }
        require(cleaned.size == cleaned.distinctBy { it.lowercase(Locale.ROOT) }.size) { "Room names must be unique" }
        return cleaned.map { name -> UnitRoomDraft("CUSTOM:${name.lowercase(Locale.ROOT)}", name, true) }
    }

    fun buildRooms(
        unitType: UnitType,
        selectedApartmentRooms: List<String> = emptyList(),
        townhouseRoomNames: List<String> = emptyList()
    ): List<UnitRoomDraft> = when (unitType) {
        UnitType.APARTMENT -> {
            require(townhouseRoomNames.isEmpty()) {
                "Custom room names are only allowed for townhouses"
            }
            val allowed = apartmentCatalog.associateBy(CatalogRoom::label)
            require(selectedApartmentRooms.all(allowed::containsKey)) {
                "Apartment rooms must come from the fixed room catalog"
            }
            require(selectedApartmentRooms.distinct().size == selectedApartmentRooms.size) {
                "An apartment room can only be selected once"
            }
            selectedApartmentRooms.map { label ->
                val room = checkNotNull(allowed[label])
                UnitRoomDraft(room.key, room.label, isCustomName = false)
            }
        }

        UnitType.TOWNHOUSE -> {
            require(selectedApartmentRooms.isEmpty()) {
                "Apartment catalog selections cannot be used for townhouses"
            }
            val cleaned = townhouseRoomNames.map(String::trim)
            require(cleaned.none(String::isBlank)) { "Townhouse room names cannot be blank" }
            val normalized = cleaned.map { it.lowercase(Locale.ROOT) }
            require(normalized.distinct().size == normalized.size) {
                "Townhouse room names must be unique"
            }
            cleaned.map { name ->
                val key = "CUSTOM:${name.lowercase(Locale.ROOT)}"
                UnitRoomDraft(key, name, isCustomName = true)
            }
        }
    }
}
