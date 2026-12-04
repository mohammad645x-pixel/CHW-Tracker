package com.example.chwtracker.data.importing

import java.util.Locale

/**
 * Pure validation layer: it has no database access and performs no writes.
 * Workbook parsing must map rows to ProjectImportDraft before calling this validator.
 */
class ProjectImportValidator {
    fun validate(draft: ProjectImportDraft): ProjectImportValidationResult {
        val issues = mutableListOf<ImportValidationIssue>()
        fun issue(
            sheet: String,
            row: Int?,
            column: String?,
            key: String?,
            message: String,
            severity: ImportIssueSeverity = ImportIssueSeverity.ERROR
        ) {
            issues += ImportValidationIssue(severity, sheet, row, column, key, message)
        }
        fun key(value: String) = value.trim().lowercase(Locale.ROOT)
        fun duplicateRows(values: List<Pair<String, Int>>, sheet: String, column: String) {
            values.groupBy { key(it.first) }.filter { it.key.isNotBlank() && it.value.size > 1 }
                .values.forEach { duplicates ->
                    duplicates.forEach { (_, row) ->
                        issue(sheet, row, column, null, "Duplicate value after trimming and case-insensitive comparison")
                    }
                }
        }

        if (draft.templateVersion != 1) issue("Instructions", null, "TemplateVersion", null, "Only template version 1 is supported")
        if (draft.projectCode.isBlank()) issue("Project", 2, "ProjectCode", null, "ProjectCode is required")
        if (draft.projectName.isBlank()) issue("Project", 2, "ProjectName", null, "ProjectName is required")

        duplicateRows(draft.serviceLevels.map { it.code to it.excelRow }, "ServiceLevels", "ServiceLevelCode")
        duplicateRows(draft.serviceLevels.map { it.name to it.excelRow }, "ServiceLevels", "ServiceLevelName")
        duplicateRows(draft.towers.map { it.code to it.excelRow }, "Towers", "TowerCode")
        if (draft.serviceLevels.size != 3) {
            issue("ServiceLevels", null, "ServiceLevelCode", null, "Exactly three service levels are required")
        }

        val expectedLevels = setOf("ground floor", "podium 01", "podium 02")
        val actualLevels = draft.serviceLevels.map { key(it.name) }.toSet()
        if (actualLevels != expectedLevels) {
            issue("ServiceLevels", null, null, null, "The Service Area must contain Ground Floor, Podium 01, and Podium 02 exactly once")
        }
        draft.serviceLevels.forEach {
            if (it.code.isBlank()) issue("ServiceLevels", it.excelRow, "ServiceLevelCode", null, "ServiceLevelCode is required")
            if (it.name.isBlank()) issue("ServiceLevels", it.excelRow, "ServiceLevelName", it.code, "ServiceLevelName is required")
        }
        val levelCodes = draft.serviceLevels.map { key(it.code) }.toSet()

        duplicateRows(draft.serviceZones.map { "${it.serviceLevelCode}|${it.zoneCode}" to it.excelRow }, "ServiceZones", "ServiceLevelCode/ZoneCode")
        draft.serviceZones.forEach {
            if (key(it.serviceLevelCode) !in levelCodes) issue("ServiceZones", it.excelRow, "ServiceLevelCode", it.zoneCode, "Unknown ServiceLevelCode")
            if (it.zoneCode.isBlank() || it.name.isBlank()) issue("ServiceZones", it.excelRow, "ZoneCode/ZoneName", null, "ZoneCode and ZoneName are required")
        }
        draft.serviceLevels.forEach { level ->
            val actual = draft.serviceZones.filter { key(it.serviceLevelCode) == key(level.code) }.map { key(it.zoneCode) }.toSet()
            val expected = (1..15).map { "part %02d".format(it) }.toSet()
            if (actual != expected) {
                issue("ServiceZones", null, null, level.code, "Each service level must contain Parts 01 through 15 exactly once")
            }
        }
        val zoneKeys = draft.serviceZones.map { key(it.serviceLevelCode) to key(it.zoneCode) }.toSet()

        duplicateRows(draft.floors.map { "${it.towerCode}|${it.floorNumber}" to it.excelRow }, "Floors", "TowerCode/FloorNumber")
        duplicateRows(draft.units.map { "${it.towerCode}|${it.floorNumber}|${it.unitCode}" to it.excelRow }, "Units", "TowerCode/FloorNumber/UnitCode")
        if (draft.towers.size != 6) issue("Towers", null, "TowerCode", null, "The agreed residential structure contains six towers")
        val towerCodes = draft.towers.map { key(it.code) }.toSet()
        draft.towers.forEach { if (it.code.isBlank() || it.name.isBlank()) issue("Towers", it.excelRow, "TowerCode/TowerName", null, "TowerCode and TowerName are required") }
        draft.towers.forEach { tower ->
            val towerFloors = draft.floors.filter { key(it.towerCode) == key(tower.code) }
            if (towerFloors.map { it.floorNumber }.toSet() != (1..13).toSet()) {
                issue("Floors", null, null, tower.code, "Each tower must contain floors 1 through 13 exactly once")
            }
        }
        draft.floors.forEach {
            if (key(it.towerCode) !in towerCodes) issue("Floors", it.excelRow, "TowerCode", null, "Unknown TowerCode")
            if (it.floorNumber !in 1..13) issue("Floors", it.excelRow, "FloorNumber", it.towerCode, "FloorNumber must be between 1 and 13")
        }
        val floorKeys = draft.floors.map { key(it.towerCode) to it.floorNumber }.toSet()
        draft.units.forEach {
            if ((key(it.towerCode) to it.floorNumber) !in floorKeys) issue("Units", it.excelRow, "TowerCode/FloorNumber", it.unitCode, "Unit references an unknown floor")
            if (it.unitCode.isBlank()) issue("Units", it.excelRow, "UnitCode", null, "UnitCode is required and must be preserved as text")
            val expected = if (it.floorNumber in 1..2) ImportedUnitType.TOWNHOUSE else ImportedUnitType.APARTMENT
            if (it.floorNumber in 1..13 && it.unitType != expected) issue("Units", it.excelRow, "UnitType", it.unitCode, "UnitType conflicts with the agreed floor type")
        }
        val unitKeys = draft.units.map { Triple(key(it.towerCode), it.floorNumber, key(it.unitCode)) }.toSet()
        duplicateRows(draft.unitFcus.map { "${it.towerCode}|${it.floorNumber}|${it.unitCode}|${it.roomKey}" to it.excelRow }, "UnitFCUs", "Unit/RoomKey")
        val apartmentRooms = mapOf(
            "living" to "living", "mbr" to "mbr", "br02" to "br02", "br03" to "br03", "mr" to "mr"
        )
        draft.unitFcus.forEach { fcu ->
            val unitKey = Triple(key(fcu.towerCode), fcu.floorNumber, key(fcu.unitCode))
            val unit = draft.units.firstOrNull {
                Triple(key(it.towerCode), it.floorNumber, key(it.unitCode)) == unitKey
            }
            if (unitKey !in unitKeys || unit == null) {
                issue("UnitFCUs", fcu.excelRow, "TowerCode/FloorNumber/UnitCode", fcu.roomKey, "FCU row references an unknown unit")
                return@forEach
            }
            if (fcu.roomKey.isBlank() || fcu.roomName.isBlank()) {
                issue("UnitFCUs", fcu.excelRow, "RoomKey/RoomName", unit.unitCode, "RoomKey and RoomName are required")
            }
            if (unit.unitType == ImportedUnitType.APARTMENT) {
                val canonical = apartmentRooms[key(fcu.roomKey)]
                if (canonical == null || key(fcu.roomName) != canonical) {
                    issue("UnitFCUs", fcu.excelRow, "RoomKey/RoomName", unit.unitCode, "Apartment rooms must use Living, MBR, BR02, BR03, or MR with the matching RoomKey")
                }
            }
        }
        duplicateRows(draft.unitFcus.map { "${it.towerCode}|${it.floorNumber}|${it.unitCode}|${it.roomName}" to it.excelRow }, "UnitFCUs", "Unit/RoomName")
        duplicateRows(draft.serviceEquipment.map { it.equipmentName to it.excelRow }, "ServiceEquipment", "EquipmentName")
        draft.serviceEquipment.forEach {
            if (it.equipmentName.isBlank()) issue("ServiceEquipment", it.excelRow, "EquipmentName", null, "A distinctive equipment name is required")
            if ((key(it.serviceLevelCode) to key(it.zoneCode)) !in zoneKeys) {
                issue("ServiceEquipment", it.excelRow, "ServiceLevelCode/ZoneCode", it.equipmentName, "Equipment must reference an existing Part/Zone")
            }
        }

        return ProjectImportValidationResult(issues)
    }
}
