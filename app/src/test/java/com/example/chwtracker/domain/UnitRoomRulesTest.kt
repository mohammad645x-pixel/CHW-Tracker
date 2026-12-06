package com.example.chwtracker.domain

import com.example.chwtracker.data.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class UnitRoomRulesTest {
    @Test
    fun projectDefinedRoomListsDoNotDependOnUnitType() {
        val rooms = UnitRoomRules.buildCustomRooms(listOf("Kitchen", "Plant Room", "Roof Terrace"))
        assertEquals(listOf("Kitchen", "Plant Room", "Roof Terrace"), rooms.map(UnitRoomDraft::displayName))
        assertTrue(rooms.all(UnitRoomDraft::isCustomName))
    }

    @Test
    fun projectDefinedRoomListsRejectBlankAndDuplicateNames() {
        assertFails { UnitRoomRules.buildCustomRooms(listOf("Room A", " room a ")) }
        assertFails { UnitRoomRules.buildCustomRooms(listOf("  ")) }
    }

    @Test
    fun apartmentOptionsAreTheAgreedFixedCatalog() {
        assertEquals(listOf("Living", "MBR", "BR02", "BR03", "MR"), UnitRoomRules.apartmentRoomOptions())
    }

    @Test
    fun apartmentCanSelectOnlyTheRoomsThatExist() {
        val rooms = UnitRoomRules.buildRooms(
            UnitType.APARTMENT,
            selectedApartmentRooms = listOf("Living", "BR03")
        )

        assertEquals(listOf("LIVING", "BR03"), rooms.map(UnitRoomDraft::roomKey))
        assertTrue(rooms.none(UnitRoomDraft::isCustomName))
    }

    @Test
    fun apartmentRejectsCustomOrDuplicateRoomNames() {
        assertFails { UnitRoomRules.buildRooms(UnitType.APARTMENT, selectedApartmentRooms = listOf("Bedroom 4")) }
        assertFails { UnitRoomRules.buildRooms(UnitType.APARTMENT, selectedApartmentRooms = listOf("MBR", "MBR")) }
    }

    @Test
    fun townhouseAcceptsFlexibleTrimmedRoomNames() {
        val rooms = UnitRoomRules.buildRooms(
            UnitType.TOWNHOUSE,
            townhouseRoomNames = listOf("  Ground Living ", "Maid Room")
        )

        assertEquals(listOf("Ground Living", "Maid Room"), rooms.map(UnitRoomDraft::displayName))
        assertTrue(rooms.all(UnitRoomDraft::isCustomName))
    }

    @Test
    fun townhouseRejectsBlankAndCaseInsensitiveDuplicates() {
        assertFails { UnitRoomRules.buildRooms(UnitType.TOWNHOUSE, townhouseRoomNames = listOf("Living", " living ")) }
        assertFails { UnitRoomRules.buildRooms(UnitType.TOWNHOUSE, townhouseRoomNames = listOf("   ")) }
    }

    @Test
    fun roomRulesRejectMixedUnitInputs() {
        assertFails {
            UnitRoomRules.buildRooms(
                UnitType.TOWNHOUSE,
                selectedApartmentRooms = listOf("Living")
            )
        }
        assertFails {
            UnitRoomRules.buildRooms(
                UnitType.APARTMENT,
                townhouseRoomNames = listOf("Maid Room")
            )
        }
    }

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure.
        }
    }
}
