package com.example.chwtracker.data.importing

enum class ImportedEquipmentType { FCU, FAHU, AHU }
enum class ImportedUnitType { APARTMENT, TOWNHOUSE }
enum class ImportIssueSeverity { ERROR, WARNING }

data class ProjectImportDraft(
    val templateVersion: Int,
    val projectCode: String,
    val projectName: String,
    val description: String? = null,
    val serviceLevels: List<ServiceLevelRow>,
    val serviceZones: List<ServiceZoneRow>,
    val towers: List<TowerRow>,
    val floors: List<FloorRow>,
    val units: List<UnitRow>,
    val unitFcus: List<UnitFcuRow>,
    val serviceEquipment: List<ServiceEquipmentRow>
)

data class ServiceLevelRow(val code: String, val name: String, val excelRow: Int)
data class ServiceZoneRow(val serviceLevelCode: String, val zoneCode: String, val name: String, val excelRow: Int)
data class TowerRow(val code: String, val name: String, val excelRow: Int)
data class FloorRow(val towerCode: String, val floorNumber: Int, val name: String?, val excelRow: Int)
data class UnitRow(
    val towerCode: String,
    val floorNumber: Int,
    val unitCode: String,
    val unitType: ImportedUnitType,
    val excelRow: Int
)
data class UnitFcuRow(
    val towerCode: String,
    val floorNumber: Int,
    val unitCode: String,
    val roomKey: String,
    val roomName: String,
    val fcuLabel: String?,
    val excelRow: Int
)
data class ServiceEquipmentRow(
    val equipmentName: String,
    val equipmentType: ImportedEquipmentType,
    val serviceLevelCode: String,
    val zoneCode: String,
    val description: String?,
    val excelRow: Int
)

data class ImportValidationIssue(
    val severity: ImportIssueSeverity,
    val sheet: String,
    val excelRow: Int?,
    val column: String?,
    val rowKey: String?,
    val message: String
)

data class ProjectImportValidationResult(val issues: List<ImportValidationIssue>) {
    val errors: List<ImportValidationIssue> get() = issues.filter { it.severity == ImportIssueSeverity.ERROR }
    val warnings: List<ImportValidationIssue> get() = issues.filter { it.severity == ImportIssueSeverity.WARNING }
    val isValid: Boolean get() = errors.isEmpty()
}

/** Read-only diff summary shown before an existing project workbook update. */
data class ProjectImportUpdatePreview(
    val projectId: Long,
    val existingProjectName: String,
    val incomingProjectName: String,
    val newServiceLevels: Int,
    val newServiceZones: Int,
    val newTowers: Int,
    val newFloors: Int,
    val newUnits: Int,
    val newUnitFcus: Int,
    val newServiceEquipment: Int,
    val equipmentMoves: List<String>,
    val existingRowsPreserved: Boolean = true
)
