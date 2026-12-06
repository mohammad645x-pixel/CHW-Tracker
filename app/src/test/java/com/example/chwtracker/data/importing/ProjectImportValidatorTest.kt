package com.example.chwtracker.data.importing

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectImportValidatorTest {
    private fun validDraft(
        equipmentName: String = "AHU-Podium01-Part04",
        equipmentZone: String = "Part 02"
    ): ProjectImportDraft {
        val levels = listOf(
            ServiceLevelRow("GF", "Ground Floor", 2),
            ServiceLevelRow("P01", "Podium 01", 3),
            ServiceLevelRow("P02", "Podium 02", 4),
            ServiceLevelRow("RT", "Roof", 5)
        )
        val zones = listOf(
            ServiceZoneRow("GF", "Part 01", "Part 01", 2),
            ServiceZoneRow("P01", "Part 01", "Part 01", 3),
            ServiceZoneRow("P01", "Part 02", "Part 02", 4),
            ServiceZoneRow("P02", "Part 01", "Part 01", 5),
            ServiceZoneRow("RT", "Part 01", "Part 01", 6),
            ServiceZoneRow("RT", "Part 02", "Part 02", 7),
            ServiceZoneRow("RT", "Part 03", "Part 03", 8)
        )
        val towers = (1..6).map { TowerRow("T%02d".format(it), "Tower $it", it + 1) }
        val floors = towers.flatMap { tower ->
            (1..13).map { FloorRow(tower.code, it, "Floor $it", it + 1) }
        }
        val units = listOf(
            UnitRow("T01", 3, "0301", "APARTMENT", 20),
            UnitRow("T01", 1, "TH-01", "TOWNHOUSE", 21)
        )
        val unitFcus = listOf(
            UnitFcuRow("T01", 3, "0301", "LIVING", "Living", null, 2),
            UnitFcuRow("T01", 1, "TH-01", "TH-01", "Living Room", null, 3)
        )
        return ProjectImportDraft(
            templateVersion = 1,
            projectCode = "PROJECT-01",
            projectName = "Test Project",
            serviceLevels = levels,
            serviceZones = zones,
            towers = towers,
            floors = floors,
            units = units,
            unitFcus = unitFcus,
            serviceEquipment = listOf(ServiceEquipmentRow(equipmentName, ImportedEquipmentType.AHU, "P01", equipmentZone, null, 2))
        )
    }

    @Test fun validWorkbookRowsPassValidation() {
        assertTrue(ProjectImportValidator().validate(validDraft()).isValid)
    }

    @Test fun duplicateServiceLevelNamesAreRejectedCaseInsensitively() {
        val draft = validDraft().copy(serviceLevels = listOf(
            ServiceLevelRow("GF", "Ground Floor", 2),
            ServiceLevelRow("P01", "Podium 01", 3),
            ServiceLevelRow("P02", "PODIUM 01", 4)
        ))
        assertFalse(ProjectImportValidator().validate(draft).isValid)
    }

    @Test fun nonNumericDistinctiveEquipmentNameIsAccepted() {
        assertTrue(ProjectImportValidator().validate(validDraft("Fresh-Air-East", "Part 02")).isValid)
    }

    @Test fun duplicateEquipmentNamesAreRejectedCaseInsensitively() {
        val draft = validDraft().copy(serviceEquipment = listOf(
            ServiceEquipmentRow("AHU-01", ImportedEquipmentType.AHU, "P01", "Part 04", null, 2),
            ServiceEquipmentRow(" ahu-01 ", ImportedEquipmentType.FCU, "P01", "Part 05", null, 3)
        ))
        assertFalse(ProjectImportValidator().validate(draft).isValid)
    }

    @Test fun unknownZoneIsRejected() {
        assertFalse(ProjectImportValidator().validate(validDraft(equipmentZone = "Part 99")).isValid)
    }

    @Test fun differentProjectsCanHaveDifferentTowerAndFloorCounts() {
        val draft = validDraft().copy(
            towers = listOf(TowerRow("T01", "Single Tower", 2)),
            floors = listOf(
                FloorRow("T01", -1, "Basement", 2),
                FloorRow("T01", 0, "Ground Floor", 3),
                FloorRow("T01", 1, "First Floor", 4)
            ),
            units = listOf(UnitRow("T01", 1, "V-01", "VILLA", 20)),
            unitFcus = listOf(UnitFcuRow("T01", 1, "V-01", "LIVING", "Living", null, 21))
        )
        assertFalse(ProjectImportValidator().validate(draft).isValid)
        val validFloors = draft.copy(floors = draft.floors.filterNot { it.floorNumber == 0 })
        assertTrue(ProjectImportValidator().validate(validFloors).isValid)
    }

    @Test fun fourServiceLevelsWithDifferentPartCountsAreAccepted() {
        assertTrue(ProjectImportValidator().validate(validDraft()).isValid)
    }

    @Test fun unitTypeIsTakenFromWorkbookInsteadOfFloorNumber() {
        val draft = validDraft().copy(units = listOf(
            UnitRow("T01", 3, "TH-B2", ImportedUnitType.TOWNHOUSE, 12)
        ), unitFcus = listOf(
            UnitFcuRow("T01", 3, "TH-B2", "LIVING", "Living", null, 13)
        ))
        assertTrue(ProjectImportValidator().validate(draft).isValid)
    }

    @Test fun projectDefinedUnitTypesAndRoomNamesAreAccepted() {
        listOf("APARTMENT", "TOWNHOUSE", "VILLA", "STUDIO", "DUPLEX", "CUSTOM-TYPE").forEach { type ->
            val draft = validDraft().copy(
                units = listOf(UnitRow("T01", 3, "U-$type", type, 20)),
                unitFcus = listOf(UnitFcuRow("T01", 3, "U-$type", "ROOM-01", "Flexible Room", null, 21))
            )
            assertTrue("Expected $type to be accepted", ProjectImportValidator().validate(draft).isValid)
        }
    }

    @Test fun blankUnitTypeIsRejected() {
        val draft = validDraft().copy(units = listOf(UnitRow("T01", 3, "U-01", "  ", 20)))
        assertFalse(ProjectImportValidator().validate(draft).isValid)
    }
}
