package com.example.chwtracker.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import org.json.JSONObject
import com.example.chwtracker.domain.AssignmentTimelineRules
import com.example.chwtracker.domain.ServiceEquipmentRules
import com.example.chwtracker.data.importing.ImportedEquipmentType
import com.example.chwtracker.data.importing.ImportedUnitType
import com.example.chwtracker.data.importing.ProjectImportDraft
import com.example.chwtracker.data.importing.ProjectImportValidator
import com.example.chwtracker.data.importing.ProjectImportUpdatePreview

/** Persisted domain values. Keep these stable; changing a stored name requires a migration. */
enum class AreaType { SERVICE, RESIDENTIAL }
enum class LocationType { SERVICE_LEVEL, ZONE, TOWER, FLOOR, APARTMENT, TOWNHOUSE }
enum class UnitType { APARTMENT, TOWNHOUSE }
enum class WorkerJobTitle { FOREMAN, CHARGE_HAND, PIPE_FITTER, HELPER }
enum class AttendanceStatus { PRESENT, ABSENT }
enum class Priority { HIGH, MEDIUM, LOW }
enum class ExecutionStatus { NOT_READY, READY, IN_PROGRESS, ON_HOLD, COMPLETED }
enum class WorkType { PIPE, FCU }
enum class ServiceEquipmentType { FCU, FAHU, AHU }
enum class HandoverStatus { PENDING, APPROVED, REJECTED }
enum class HandoverKind { PIPE_SCOPE, FCU_INSTALLATION, VALVE_PACKAGE, FCU_INSULATION }
enum class PlanKind { ORIGINAL, ACTUAL }

class ChwConverters {
    @TypeConverter fun areaType(value: AreaType?): String? = value?.name
    @TypeConverter fun areaType(value: String?): AreaType? = value?.let(AreaType::valueOf)
    @TypeConverter fun locationType(value: LocationType?): String? = value?.name
    @TypeConverter fun locationType(value: String?): LocationType? = value?.let(LocationType::valueOf)
    @TypeConverter fun unitType(value: UnitType?): String? = value?.name
    @TypeConverter fun unitType(value: String?): UnitType? = value?.let(UnitType::valueOf)
    @TypeConverter fun workerJobTitle(value: WorkerJobTitle?): String? = value?.name
    @TypeConverter fun workerJobTitle(value: String?): WorkerJobTitle? = value?.let(WorkerJobTitle::valueOf)
    @TypeConverter fun attendanceStatus(value: AttendanceStatus?): String? = value?.name
    @TypeConverter fun attendanceStatus(value: String?): AttendanceStatus? = value?.let(AttendanceStatus::valueOf)
    @TypeConverter fun priority(value: Priority?): String? = value?.name
    @TypeConverter fun priority(value: String?): Priority? = value?.let(Priority::valueOf)
    @TypeConverter fun executionStatus(value: ExecutionStatus?): String? = value?.name
    @TypeConverter fun executionStatus(value: String?): ExecutionStatus? = value?.let(ExecutionStatus::valueOf)
    @TypeConverter fun serviceEquipmentType(value: ServiceEquipmentType?): String? = value?.name
    @TypeConverter fun serviceEquipmentType(value: String?): ServiceEquipmentType? = value?.let(ServiceEquipmentType::valueOf)
    @TypeConverter fun workType(value: WorkType?): String? = value?.name
    @TypeConverter fun workType(value: String?): WorkType? = value?.let(WorkType::valueOf)
    @TypeConverter fun handoverStatus(value: HandoverStatus?): String? = value?.name
    @TypeConverter fun handoverStatus(value: String?): HandoverStatus? = value?.let(HandoverStatus::valueOf)
    @TypeConverter fun handoverKind(value: HandoverKind?): String? = value?.name
    @TypeConverter fun handoverKind(value: String?): HandoverKind? = value?.let(HandoverKind::valueOf)
    @TypeConverter fun planKind(value: PlanKind?): String? = value?.name
    @TypeConverter fun planKind(value: String?): PlanKind? = value?.let(PlanKind::valueOf)
}

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val archivedAt: Long? = null
)

@Entity(tableName = "project_import_identities", foreignKeys = [ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT)], indices = [Index(value = ["projectId"], unique = true), Index(value = ["normalizedProjectCode"], unique = true)])
data class ProjectImportIdentityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val projectCode: String,
    val normalizedProjectCode: String,
    val description: String = "",
    val createdAt: Long
)

@Entity(tableName = "site_areas", foreignKeys = [ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("projectId")])
data class SiteAreaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val type: AreaType
)

@Entity(tableName = "locations", foreignKeys = [
    ForeignKey(entity = SiteAreaEntity::class, parentColumns = ["id"], childColumns = ["siteAreaId"], onDelete = ForeignKey.RESTRICT),
    ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["parentLocationId"], onDelete = ForeignKey.RESTRICT)
], indices = [Index("siteAreaId"), Index("parentLocationId"), Index(value = ["parentLocationId", "code"])])
data class LocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val siteAreaId: Long,
    val parentLocationId: Long? = null,
    val type: LocationType,
    val code: String,
    val displayName: String,
    val createdAt: Long,
    val archivedAt: Long? = null
)

@Entity(tableName = "unit_configurations", foreignKeys = [ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT)], indices = [Index(value = ["locationId"], unique = true)])
data class UnitConfigurationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationId: Long,
    val unitType: UnitType,
    val copiedFromUnitId: Long? = null,
    val createdAt: Long
)

@Entity(tableName = "unit_rooms", foreignKeys = [ForeignKey(entity = UnitConfigurationEntity::class, parentColumns = ["id"], childColumns = ["unitId"], onDelete = ForeignKey.RESTRICT)], indices = [Index(value = ["unitId", "roomKey"], unique = true)])
data class UnitRoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val roomKey: String,
    val displayName: String,
    val isCustomName: Boolean = false
)

@Entity(tableName = "unit_fcus", foreignKeys = [ForeignKey(entity = UnitConfigurationEntity::class, parentColumns = ["id"], childColumns = ["unitId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = UnitRoomEntity::class, parentColumns = ["id"], childColumns = ["roomId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("unitId"), Index(value = ["roomId"], unique = true)])
data class UnitFcuEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val roomId: Long,
    val label: String
)

@Entity(tableName = "workers", indices = [Index(value = ["workerCode"], unique = true)])
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workerCode: String,
    val fullName: String,
    val jobTitle: WorkerJobTitle,
    val createdAt: Long,
    val archivedAt: Long? = null
)

@Entity(tableName = "teams")
data class TeamEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long, val archivedAt: Long? = null)

@Entity(tableName = "team_memberships", foreignKeys = [ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = TeamEntity::class, parentColumns = ["id"], childColumns = ["teamId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workerId"), Index("teamId"), Index(value = ["workerId", "endedAt"])])
data class TeamMembershipEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workerId: Long, val teamId: Long, val startedAt: Long, val endedAt: Long? = null)

@Entity(tableName = "work_groups")
data class WorkGroupEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long, val endedAt: Long? = null)

@Entity(tableName = "work_group_members", foreignKeys = [ForeignKey(entity = WorkGroupEntity::class, parentColumns = ["id"], childColumns = ["workGroupId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workGroupId"), Index("workerId")])
data class WorkGroupMemberEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workGroupId: Long, val workerId: Long, val startedAt: Long, val endedAt: Long? = null)

@Entity(tableName = "attendance", foreignKeys = [ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT)], indices = [Index(value = ["workerId", "workDate"], unique = true), Index("workDate")])
data class AttendanceEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workerId: Long, val workDate: String, val status: AttendanceStatus, val recordedAt: Long, val note: String? = null)

@Entity(tableName = "daily_plans", indices = [Index(value = ["planDate", "kind"], unique = true)])
data class DailyPlanEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val planDate: String, val kind: PlanKind, val createdAt: Long, val finalizedAt: Long? = null)

@Entity(tableName = "planned_assignments", foreignKeys = [ForeignKey(entity = DailyPlanEntity::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkGroupEntity::class, parentColumns = ["id"], childColumns = ["workGroupId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("planId"), Index("locationId"), Index("workGroupId")])
data class PlannedAssignmentEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val planId: Long, val locationId: Long, val workGroupId: Long? = null, val workType: WorkType, val stageKey: String, val createdAt: Long)

@Entity(tableName = "planned_assignment_workers", foreignKeys = [ForeignKey(entity = PlannedAssignmentEntity::class, parentColumns = ["id"], childColumns = ["plannedAssignmentId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("plannedAssignmentId"), Index("workerId")])
data class PlannedAssignmentWorkerEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val plannedAssignmentId: Long, val workerId: Long, val isVacantPosition: Boolean = false)

@Entity(tableName = "worker_assignments", foreignKeys = [ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkGroupEntity::class, parentColumns = ["id"], childColumns = ["workGroupId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workerId"), Index("locationId"), Index("workGroupId"), Index(value = ["workerId", "endedAt"])])
data class WorkerAssignmentEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workerId: Long, val workGroupId: Long? = null, val locationId: Long, val workType: WorkType, val stageKey: String, val startedAt: Long, val endedAt: Long? = null)

@Entity(tableName = "service_equipment", foreignKeys = [
    ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.RESTRICT),
    ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["zoneLocationId"], onDelete = ForeignKey.RESTRICT)
], indices = [
    Index("projectId"),
    Index("zoneLocationId"),
    Index(value = ["projectId", "normalizedName"], unique = true)
])
data class ServiceEquipmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val equipmentName: String,
    val normalizedName: String,
    val equipmentType: ServiceEquipmentType,
    val zoneLocationId: Long,
    val description: String = "",
    val createdAt: Long,
    val archivedAt: Long? = null
)

@Entity(tableName = "work_items", foreignKeys = [ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = UnitFcuEntity::class, parentColumns = ["id"], childColumns = ["fcuId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = ServiceEquipmentEntity::class, parentColumns = ["id"], childColumns = ["serviceEquipmentId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("locationId"), Index("fcuId"), Index("serviceEquipmentId")])
data class WorkItemEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val locationId: Long, val workType: WorkType, val fcuId: Long? = null, val scopeKey: String, val createdAt: Long, val serviceEquipmentId: Long? = null)

@Entity(tableName = "work_stage_executions", foreignKeys = [ForeignKey(entity = WorkItemEntity::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workItemId"), Index(value = ["workItemId", "stageKey"])])
data class WorkStageExecutionEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workItemId: Long, val stageKey: String, val status: ExecutionStatus, val startedAt: Long? = null, val completedAt: Long? = null, val updatedAt: Long)

@Entity(tableName = "location_controls", foreignKeys = [ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT)], indices = [Index(value = ["locationId"], unique = true)])
data class LocationControlEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val locationId: Long, val isReady: Boolean, val priority: Priority, val executionOrder: Int, val status: ExecutionStatus? = null, val updatedAt: Long)

@Entity(tableName = "consultant_handovers", foreignKeys = [ForeignKey(entity = WorkItemEntity::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workItemId"), Index("status"), Index("submittedAt")])
data class ConsultantHandoverEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workItemId: Long, val kind: HandoverKind, val status: HandoverStatus, val submittedAt: Long, val decidedAt: Long? = null, val notes: String? = null)

@Entity(tableName = "action_alerts", indices = [Index("resolvedAt"), Index("createdAt"), Index("relatedType"), Index("relatedId")])
data class ActionAlertEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val alertType: String, val relatedType: String, val relatedId: Long, val message: String, val createdAt: Long, val resolvedAt: Long? = null)

@Entity(tableName = "activity_events", indices = [Index("occurredAt"), Index("eventType"), Index("relatedType"), Index("relatedId")])
data class ActivityEventEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val eventType: String, val occurredAt: Long, val relatedType: String? = null, val relatedId: Long? = null, val workerId: Long? = null, val teamId: Long? = null, val locationId: Long? = null, val beforeJson: String? = null, val afterJson: String? = null, val note: String? = null)

/** Validated room data passed from the domain layer into the database transaction. */
data class UnitRoomInput(
    val roomKey: String,
    val displayName: String,
    val isCustomName: Boolean
)

@Dao
abstract class ChwDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertServiceEquipmentInternal(equipment: ServiceEquipmentEntity): Long

    @Query("SELECT * FROM service_equipment WHERE projectId = :projectId AND archivedAt IS NULL ORDER BY normalizedName COLLATE NOCASE")
    abstract suspend fun getServiceEquipment(projectId: Long): List<ServiceEquipmentEntity>

    @Query("SELECT * FROM service_equipment WHERE zoneLocationId = :zoneLocationId AND archivedAt IS NULL ORDER BY normalizedName COLLATE NOCASE")
    abstract suspend fun getServiceEquipmentForZone(zoneLocationId: Long): List<ServiceEquipmentEntity>

    @Query("SELECT * FROM service_equipment WHERE id = :equipmentId AND archivedAt IS NULL LIMIT 1")
    abstract suspend fun getServiceEquipmentById(equipmentId: Long): ServiceEquipmentEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM service_equipment WHERE projectId = :projectId AND normalizedName = :normalizedName)")
    abstract suspend fun hasEquipmentName(projectId: Long, normalizedName: String): Boolean

    @Query("SELECT sa.projectId FROM locations l INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE l.id = :locationId LIMIT 1")
    abstract suspend fun getProjectIdForLocation(locationId: Long): Long?

    @Transaction
    open suspend fun registerServiceEquipment(projectId: Long, zoneLocationId: Long, equipmentName: String, equipmentType: ServiceEquipmentType, description: String, createdAt: Long): Long {
        require(projectId > 0 && zoneLocationId > 0) { "A valid project and service zone are required" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        val name = ServiceEquipmentRules.normalizeName(equipmentName)
        val zone = checkNotNull(getLocation(zoneLocationId)) { "Service zone does not exist" }
        require(zone.type == LocationType.ZONE) { "Service equipment must be assigned to a Part/Zone" }
        require(getProjectIdForLocation(zoneLocationId) == projectId) { "Service zone does not belong to the selected project" }
        check(!hasEquipmentName(projectId, name.normalizedName)) { "Equipment name already exists in this project" }
        return insertServiceEquipmentInternal(
            ServiceEquipmentEntity(
                projectId = projectId,
                equipmentName = name.displayName,
                normalizedName = name.normalizedName,
                equipmentType = equipmentType,
                zoneLocationId = zoneLocationId,
                description = description.trim(),
                createdAt = createdAt
            )
        )
    }
    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertProjectInternal(project: ProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertProjectImportIdentityInternal(identity: ProjectImportIdentityEntity): Long

    @Query("SELECT * FROM project_import_identities WHERE normalizedProjectCode = :normalizedCode LIMIT 1")
    abstract suspend fun getProjectImportIdentityByCode(normalizedCode: String): ProjectImportIdentityEntity?

    @Query("SELECT * FROM project_import_identities WHERE projectId = :projectId LIMIT 1")
    abstract suspend fun getProjectImportIdentity(projectId: Long): ProjectImportIdentityEntity?
    @Query("SELECT * FROM projects WHERE id = :projectId AND archivedAt IS NULL LIMIT 1")
    abstract suspend fun getProjectById(projectId: Long): ProjectEntity?
    @Update abstract suspend fun updateProjectInternal(project: ProjectEntity)
    @Update abstract suspend fun updateProjectImportIdentityInternal(identity: ProjectImportIdentityEntity)
    @Update abstract suspend fun updateLocationInternal(location: LocationEntity)
    @Update abstract suspend fun updateUnitRoomInternal(room: UnitRoomEntity)
    @Update abstract suspend fun updateUnitFcuInternal(fcu: UnitFcuEntity)
    @Update abstract suspend fun updateServiceEquipmentInternal(equipment: ServiceEquipmentEntity)
    @Query("SELECT EXISTS(SELECT 1 FROM work_items wi INNER JOIN work_stage_executions ws ON ws.workItemId = wi.id WHERE wi.serviceEquipmentId = :equipmentId AND ws.status <> 'NOT_READY') OR EXISTS(SELECT 1 FROM work_items wi INNER JOIN consultant_handovers ch ON ch.workItemId = wi.id WHERE wi.serviceEquipmentId = :equipmentId)")
    abstract suspend fun hasServiceEquipmentExecutionHistory(equipmentId: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM work_items WHERE serviceEquipmentId = :equipmentId)")
    abstract suspend fun hasServiceEquipmentWorkItem(equipmentId: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM work_items wi INNER JOIN work_stage_executions ws ON ws.workItemId = wi.id WHERE wi.locationId = :locationId AND wi.workType = 'FCU' AND ws.status <> 'NOT_READY') OR EXISTS(SELECT 1 FROM work_items wi INNER JOIN consultant_handovers ch ON ch.workItemId = wi.id WHERE wi.locationId = :locationId AND wi.workType = 'FCU')")
    abstract suspend fun hasResidentialFcuExecutionHistory(locationId: Long): Boolean


    /**
     * Creates a validated workbook as one atomic project transaction. No operational
     * records (workers, assignments, progress or handovers) are fabricated.
     */
    @Transaction
    open suspend fun importNewProject(draft: ProjectImportDraft, importedAt: Long): Long {
        require(importedAt >= 0) { "Import timestamp cannot be negative" }
        require(draft.templateVersion == 1) { "Unsupported workbook template version" }
        val validation = ProjectImportValidator().validate(draft)
        require(validation.isValid) { "Workbook validation failed inside the import transaction; no project was created." }
        val projectCode = draft.projectCode.trim()
        val normalizedProjectCode = projectCode.lowercase(java.util.Locale.ROOT)
        require(projectCode.isNotEmpty() && draft.projectName.isNotBlank()) { "Project code and name are required" }
        check(getProjectImportIdentityByCode(normalizedProjectCode) == null) { "ProjectCode already exists in CHW Tracker" }

        val projectId = insertProjectInternal(ProjectEntity(name = draft.projectName.trim(), createdAt = importedAt))
        insertProjectImportIdentityInternal(
            ProjectImportIdentityEntity(
                projectId = projectId,
                projectCode = projectCode,
                normalizedProjectCode = normalizedProjectCode,
                description = draft.description.orEmpty().trim(),
                createdAt = importedAt
            )
        )

        val serviceAreaId = insertSiteAreaInternal(SiteAreaEntity(projectId = projectId, name = "Service Area", type = AreaType.SERVICE))
        val residentialAreaId = insertSiteAreaInternal(SiteAreaEntity(projectId = projectId, name = "Residential Area", type = AreaType.RESIDENTIAL))
        val serviceLevelIds = mutableMapOf<String, Long>()
        val zoneIds = mutableMapOf<Pair<String, String>, Long>()
        draft.serviceLevels.forEach { level ->
            val levelKey = level.code.trim().lowercase(java.util.Locale.ROOT)
            val levelId = insertLocationInternal(
                LocationEntity(siteAreaId = serviceAreaId, type = LocationType.SERVICE_LEVEL, code = level.code.trim(), displayName = level.name.trim(), createdAt = importedAt)
            )
            serviceLevelIds[levelKey] = levelId
        }
        draft.serviceZones.forEach { zone ->
            val levelKey = zone.serviceLevelCode.trim().lowercase(java.util.Locale.ROOT)
            val parentId = checkNotNull(serviceLevelIds[levelKey]) { "Unknown service level: ${zone.serviceLevelCode}" }
            val zoneId = insertLocationInternal(
                LocationEntity(siteAreaId = serviceAreaId, parentLocationId = parentId, type = LocationType.ZONE, code = zone.zoneCode.trim(), displayName = zone.name.trim(), createdAt = importedAt)
            )
            zoneIds[levelKey to zone.zoneCode.trim().lowercase(java.util.Locale.ROOT)] = zoneId
        }

        val towerIds = mutableMapOf<String, Long>()
        draft.towers.forEach { tower ->
            val key = tower.code.trim().lowercase(java.util.Locale.ROOT)
            towerIds[key] = insertLocationInternal(
                LocationEntity(siteAreaId = residentialAreaId, type = LocationType.TOWER, code = tower.code.trim(), displayName = tower.name.trim(), createdAt = importedAt)
            )
        }
        val floorIds = mutableMapOf<Pair<String, Int>, Long>()
        draft.floors.forEach { floor ->
            val towerKey = floor.towerCode.trim().lowercase(java.util.Locale.ROOT)
            val parentId = checkNotNull(towerIds[towerKey]) { "Unknown tower: ${floor.towerCode}" }
            floorIds[towerKey to floor.floorNumber] = insertLocationInternal(
                LocationEntity(siteAreaId = residentialAreaId, parentLocationId = parentId, type = LocationType.FLOOR, code = "F%02d".format(floor.floorNumber), displayName = floor.name?.takeIf { it.isNotBlank() }?.trim() ?: "Floor ${floor.floorNumber}", createdAt = importedAt)
            )
        }

        val fcuRowsByUnit = draft.unitFcus.groupBy {
            Triple(it.towerCode.trim().lowercase(java.util.Locale.ROOT), it.floorNumber, it.unitCode.trim().lowercase(java.util.Locale.ROOT))
        }
        draft.units.forEach { unit ->
            val towerKey = unit.towerCode.trim().lowercase(java.util.Locale.ROOT)
            val floorId = checkNotNull(floorIds[towerKey to unit.floorNumber]) { "Unknown floor for unit ${unit.unitCode}" }
            val importedType = unit.unitType
            val unitType = if (importedType == ImportedUnitType.APARTMENT) UnitType.APARTMENT else UnitType.TOWNHOUSE
            val locationId = insertLocationInternal(
                LocationEntity(siteAreaId = residentialAreaId, parentLocationId = floorId, type = if (unitType == UnitType.APARTMENT) LocationType.APARTMENT else LocationType.TOWNHOUSE, code = unit.unitCode.trim(), displayName = unit.unitCode.trim(), createdAt = importedAt)
            )
            val unitId = insertUnitConfiguration(
                UnitConfigurationEntity(locationId = locationId, unitType = unitType, createdAt = importedAt)
            )
            val rows = fcuRowsByUnit[Triple(towerKey, unit.floorNumber, unit.unitCode.trim().lowercase(java.util.Locale.ROOT))].orEmpty()
            rows.forEach { row ->
                val roomId = insertUnitRoom(
                    UnitRoomEntity(unitId = unitId, roomKey = row.roomKey.trim(), displayName = row.roomName.trim(), isCustomName = unitType == UnitType.TOWNHOUSE)
                )
                insertUnitFcu(UnitFcuEntity(unitId = unitId, roomId = roomId, label = row.fcuLabel?.takeIf { it.isNotBlank() }?.trim() ?: "${row.roomName.trim()} FCU"))
            }
        }

        draft.serviceEquipment.forEach { equipment ->
            val levelKey = equipment.serviceLevelCode.trim().lowercase(java.util.Locale.ROOT)
            val zoneKey = equipment.zoneCode.trim().lowercase(java.util.Locale.ROOT)
            val zoneId = checkNotNull(zoneIds[levelKey to zoneKey]) { "Unknown equipment zone: ${equipment.zoneCode}" }
            val normalized = ServiceEquipmentRules.normalizeName(equipment.equipmentName)
            val type = when (equipment.equipmentType) {
                ImportedEquipmentType.FCU -> ServiceEquipmentType.FCU
                ImportedEquipmentType.FAHU -> ServiceEquipmentType.FAHU
                ImportedEquipmentType.AHU -> ServiceEquipmentType.AHU
            }
            insertServiceEquipmentInternal(
                ServiceEquipmentEntity(projectId = projectId, equipmentName = normalized.displayName, normalizedName = normalized.normalizedName, equipmentType = type, zoneLocationId = zoneId, description = equipment.description.orEmpty().trim(), createdAt = importedAt)
            )
        }
        insertActivityEvent(
            ActivityEventEntity(eventType = "PROJECT_IMPORTED", occurredAt = importedAt, relatedType = "PROJECT", relatedId = projectId, afterJson = JSONObject().put("projectCode", projectCode).put("templateVersion", draft.templateVersion).put("units", draft.units.size).put("unitFcus", draft.unitFcus.size).put("serviceEquipment", draft.serviceEquipment.size).toString(), note = "Project created from validated XLSX workbook")
        )
        return projectId
    }



    @Transaction
    open suspend fun previewExistingProjectUpdate(draft: ProjectImportDraft): ProjectImportUpdatePreview {
        require(ProjectImportValidator().validate(draft).isValid) { "Workbook validation failed." }
        fun norm(value: String) = value.trim().lowercase(java.util.Locale.ROOT)
        val code = draft.projectCode.trim()
        val identity = checkNotNull(getProjectImportIdentityByCode(norm(code))) { "No imported project matches ProjectCode " + code }
        val project = checkNotNull(getProjectById(identity.projectId)) { "Project is archived or unavailable" }
        val areas = getSiteAreas(project.id)
        val serviceArea = checkNotNull(areas.firstOrNull { it.type == AreaType.SERVICE }) { "Service Area is missing" }
        val residentialArea = checkNotNull(areas.firstOrNull { it.type == AreaType.RESIDENTIAL }) { "Residential Area is missing" }
        val levelIds = getAreaRoots(serviceArea.id).associate { norm(it.code) to it.id }.toMutableMap()
        var newLevels = 0
        draft.serviceLevels.forEach { row ->
            if (levelIds[norm(row.code)] == null) newLevels++
        }
        val zoneIds = mutableMapOf<Pair<String, String>, Long>()
        draft.serviceLevels.forEach { row ->
            val parent = levelIds[norm(row.code)] ?: return@forEach
            getLocationChildren(parent).forEach { zone -> zoneIds[norm(row.code) to norm(zone.code)] = zone.id }
        }
        var newZones = 0
        draft.serviceZones.forEach { row ->
            if (zoneIds[norm(row.serviceLevelCode) to norm(row.zoneCode)] == null) newZones++
        }
        val towerIds = getAreaRoots(residentialArea.id).associate { norm(it.code) to it.id }.toMutableMap()
        var newTowers = 0
        draft.towers.forEach { row -> if (towerIds[norm(row.code)] == null) newTowers++ }
        val floorIds = mutableMapOf<Pair<String, Int>, Long>()
        towerIds.forEach { (codeKey, towerId) ->
            getLocationChildren(towerId).forEach { floor ->
                val number = floor.code.removePrefix("F").toIntOrNull()
                if (number != null) floorIds[codeKey to number] = floor.id
            }
        }
        var newFloors = 0
        draft.floors.forEach { row -> if (floorIds[norm(row.towerCode) to row.floorNumber] == null) newFloors++ }
        var newUnits = 0
        var newUnitFcus = 0
        val fcuRows = draft.unitFcus.groupBy { Triple(norm(it.towerCode), it.floorNumber, norm(it.unitCode)) }
        draft.units.forEach { row ->
            val towerKey = norm(row.towerCode)
            val floorId = floorIds[towerKey to row.floorNumber]
            val expectedType = if (row.unitType == ImportedUnitType.APARTMENT) LocationType.APARTMENT else LocationType.TOWNHOUSE
            val location = floorId?.let { getLocationChildren(it).firstOrNull { child -> norm(child.code) == norm(row.unitCode) && child.type == expectedType } }
            if (location == null) {
                newUnits++
                newUnitFcus += fcuRows[Triple(towerKey, row.floorNumber, norm(row.unitCode))].orEmpty().size
            } else {
                val config = getUnitConfiguration(location.id)
                val importedRows = fcuRows[Triple(towerKey, row.floorNumber, norm(row.unitCode))].orEmpty()
                if (config == null) {
                    newUnitFcus += importedRows.size
                } else {
                    val existingRoomKeys = getUnitRooms(config.id).map { norm(it.roomKey) }.toSet()
                    newUnitFcus += importedRows.count { norm(it.roomKey) !in existingRoomKeys }
                }
            }
        }
        val equipment = getServiceEquipment(project.id).associateBy { it.normalizedName }
        var newEquipment = 0
        val moves = mutableListOf<String>()
        draft.serviceEquipment.forEach { row ->
            val key = ServiceEquipmentRules.normalizeName(row.equipmentName).normalizedName
            val old = equipment[key]
            if (old == null) newEquipment++
            else {
                val zoneId = zoneIds[norm(row.serviceLevelCode) to norm(row.zoneCode)]
                if (zoneId != null && old.zoneLocationId != zoneId) moves += old.equipmentName
            }
        }
        return ProjectImportUpdatePreview(
            projectId = project.id,
            existingProjectName = project.name,
            incomingProjectName = draft.projectName.trim(),
            newServiceLevels = newLevels,
            newServiceZones = newZones,
            newTowers = newTowers,
            newFloors = newFloors,
            newUnits = newUnits,
            newUnitFcus = newUnitFcus,
            newServiceEquipment = newEquipment,
            equipmentMoves = moves.distinct().sorted()
        )
    }

    /**
     * History-preserving workbook update. Omitted rows are retained, never deleted.
     * Existing FCU identities are retained; new FCUs can be appended. Equipment moves
     * require explicit confirmation and are recorded in the activity log.
     */
    @Transaction
    open suspend fun updateExistingProjectFromWorkbook(
        draft: ProjectImportDraft,
        updatedAt: Long,
        confirmedEquipmentMoves: List<String>
    ): Long {
        require(updatedAt >= 0) { "Update timestamp cannot be negative" }
        require(ProjectImportValidator().validate(draft).isValid) { "Workbook validation failed; no data was changed." }
        fun norm(value: String) = value.trim().lowercase(java.util.Locale.ROOT)
        val code = draft.projectCode.trim()
        val identity = checkNotNull(getProjectImportIdentityByCode(norm(code))) { "No imported project matches ProjectCode " + code }
        val project = checkNotNull(getProjectById(identity.projectId)) { "Project is archived or unavailable" }
        val areas = getSiteAreas(project.id)
        val serviceArea = checkNotNull(areas.firstOrNull { it.type == AreaType.SERVICE }) { "Service Area is missing" }
        val residentialArea = checkNotNull(areas.firstOrNull { it.type == AreaType.RESIDENTIAL }) { "Residential Area is missing" }
        updateProjectInternal(project.copy(name = draft.projectName.trim()))
        updateProjectImportIdentityInternal(identity.copy(description = draft.description.orEmpty().trim()))

        val serviceLevels = mutableMapOf<String, Long>()
        val roots = getAreaRoots(serviceArea.id)
        draft.serviceLevels.forEach { row ->
            val key = norm(row.code)
            val old = roots.firstOrNull { norm(it.code) == key && it.type == LocationType.SERVICE_LEVEL }
            val id = if (old == null) insertLocationInternal(LocationEntity(siteAreaId = serviceArea.id, type = LocationType.SERVICE_LEVEL, code = row.code.trim(), displayName = row.name.trim(), createdAt = updatedAt))
                else { if (old.displayName != row.name.trim()) updateLocationInternal(old.copy(displayName = row.name.trim())); old.id }
            serviceLevels[key] = id
        }
        val zoneIds = mutableMapOf<Pair<String, String>, Long>()
        draft.serviceZones.forEach { row ->
            val parent = checkNotNull(serviceLevels[norm(row.serviceLevelCode)]) { "Unknown service level " + row.serviceLevelCode }
            val old = getLocationChildren(parent).firstOrNull { norm(it.code) == norm(row.zoneCode) && it.type == LocationType.ZONE }
            val id = if (old == null) insertLocationInternal(LocationEntity(siteAreaId = serviceArea.id, parentLocationId = parent, type = LocationType.ZONE, code = row.zoneCode.trim(), displayName = row.name.trim(), createdAt = updatedAt))
                else { if (old.displayName != row.name.trim()) updateLocationInternal(old.copy(displayName = row.name.trim())); old.id }
            zoneIds[norm(row.serviceLevelCode) to norm(row.zoneCode)] = id
        }

        val towerIds = mutableMapOf<String, Long>()
        val towerRoots = getAreaRoots(residentialArea.id)
        draft.towers.forEach { row ->
            val key = norm(row.code)
            val old = towerRoots.firstOrNull { norm(it.code) == key && it.type == LocationType.TOWER }
            val id = if (old == null) insertLocationInternal(LocationEntity(siteAreaId = residentialArea.id, type = LocationType.TOWER, code = row.code.trim(), displayName = row.name.trim(), createdAt = updatedAt))
                else { if (old.displayName != row.name.trim()) updateLocationInternal(old.copy(displayName = row.name.trim())); old.id }
            towerIds[key] = id
        }
        val floorIds = mutableMapOf<Pair<String, Int>, Long>()
        draft.floors.forEach { row ->
            val towerId = checkNotNull(towerIds[norm(row.towerCode)]) { "Unknown tower " + row.towerCode }
            val floorCode = "F%02d".format(row.floorNumber)
            val old = getLocationChildren(towerId).firstOrNull { norm(it.code) == norm(floorCode) && it.type == LocationType.FLOOR }
            val display = row.name?.takeIf { it.isNotBlank() }?.trim() ?: "Floor " + row.floorNumber
            val id = if (old == null) insertLocationInternal(LocationEntity(siteAreaId = residentialArea.id, parentLocationId = towerId, type = LocationType.FLOOR, code = floorCode, displayName = display, createdAt = updatedAt))
                else { if (old.displayName != display) updateLocationInternal(old.copy(displayName = display)); old.id }
            floorIds[norm(row.towerCode) to row.floorNumber] = id
        }

        val fcuRows = draft.unitFcus.groupBy { Triple(norm(it.towerCode), it.floorNumber, norm(it.unitCode)) }
        draft.units.forEach { row ->
            val towerKey = norm(row.towerCode)
            val floorId = checkNotNull(floorIds[towerKey to row.floorNumber]) { "Unknown floor for unit " + row.unitCode }
            val unitType = if (row.unitType == ImportedUnitType.APARTMENT) UnitType.APARTMENT else UnitType.TOWNHOUSE
            val locType = if (unitType == UnitType.APARTMENT) LocationType.APARTMENT else LocationType.TOWNHOUSE
            val oldLoc = getLocationChildren(floorId).firstOrNull { norm(it.code) == norm(row.unitCode) && it.type == locType }
            val locationId = oldLoc?.id ?: insertLocationInternal(LocationEntity(siteAreaId = residentialArea.id, parentLocationId = floorId, type = locType, code = row.unitCode.trim(), displayName = row.unitCode.trim(), createdAt = updatedAt))
            val rows = fcuRows[Triple(towerKey, row.floorNumber, norm(row.unitCode))].orEmpty()
            val config = getUnitConfiguration(locationId)
            if (config == null) {
                val unitId = insertUnitConfiguration(UnitConfigurationEntity(locationId = locationId, unitType = unitType, createdAt = updatedAt))
                rows.forEach { f ->
                    val roomId = insertUnitRoom(UnitRoomEntity(unitId = unitId, roomKey = f.roomKey.trim(), displayName = f.roomName.trim(), isCustomName = unitType == UnitType.TOWNHOUSE))
                    insertUnitFcu(UnitFcuEntity(unitId = unitId, roomId = roomId, label = f.fcuLabel?.takeIf { it.isNotBlank() }?.trim() ?: f.roomName.trim() + " FCU"))
                }
            } else {
                require(config.unitType == unitType) { "Unit type change is blocked for existing unit " + row.unitCode }
                val rooms = getUnitRooms(config.id).associateBy { norm(it.roomKey) }
                val fcus = getUnitFcus(config.id).associateBy { it.roomId }
                val additions = rows.filter { norm(it.roomKey) !in rooms.keys }
                if (additions.isNotEmpty()) {
                    check(!hasResidentialFcuExecutionHistory(locationId)) {
                        "FCU configuration changes are blocked because unit " + row.unitCode + " has execution history"
                    }
                }
                rows.forEach { f ->
                    val oldRoom = rooms[norm(f.roomKey)]
                    if (oldRoom == null) {
                        val roomId = insertUnitRoom(UnitRoomEntity(unitId = config.id, roomKey = f.roomKey.trim(), displayName = f.roomName.trim(), isCustomName = unitType == UnitType.TOWNHOUSE))
                        insertUnitFcu(UnitFcuEntity(unitId = config.id, roomId = roomId, label = f.fcuLabel?.takeIf { it.isNotBlank() }?.trim() ?: f.roomName.trim() + " FCU"))
                    } else {
                        if (oldRoom.displayName != f.roomName.trim()) updateUnitRoomInternal(oldRoom.copy(displayName = f.roomName.trim()))
                        fcus[oldRoom.id]?.let { oldFcu ->
                            val label = f.fcuLabel?.takeIf { it.isNotBlank() }?.trim() ?: f.roomName.trim() + " FCU"
                            if (oldFcu.label != label) updateUnitFcuInternal(oldFcu.copy(label = label))
                        }
                    }
                }
            }
        }

        val equipment = getServiceEquipment(project.id).associateBy { it.normalizedName }
        val moves = mutableListOf<String>()
        draft.serviceEquipment.forEach { row ->
            val zoneId = checkNotNull(zoneIds[norm(row.serviceLevelCode) to norm(row.zoneCode)]) { "Unknown equipment zone " + row.zoneCode }
            val normalized = ServiceEquipmentRules.normalizeName(row.equipmentName)
            val type = when (row.equipmentType) {
                ImportedEquipmentType.FCU -> ServiceEquipmentType.FCU
                ImportedEquipmentType.FAHU -> ServiceEquipmentType.FAHU
                ImportedEquipmentType.AHU -> ServiceEquipmentType.AHU
            }
            val old = equipment[normalized.normalizedName]
            if (old == null) {
                insertServiceEquipmentInternal(ServiceEquipmentEntity(projectId = project.id, equipmentName = normalized.displayName, normalizedName = normalized.normalizedName, equipmentType = type, zoneLocationId = zoneId, description = row.description.orEmpty().trim(), createdAt = updatedAt))
            } else {
                require(old.equipmentType == type || !hasServiceEquipmentWorkItem(old.id)) { "Equipment type change is blocked once an FCU work workflow has been initialized for " + old.equipmentName }
                if (old.zoneLocationId != zoneId) {
                    moves += old.equipmentName
                    insertActivityEvent(ActivityEventEntity(eventType = "SERVICE_EQUIPMENT_MOVED", occurredAt = updatedAt, relatedType = "SERVICE_EQUIPMENT", relatedId = old.id, locationId = zoneId, beforeJson = "{\"zoneLocationId\":" + old.zoneLocationId + "}", afterJson = "{\"zoneLocationId\":" + zoneId + "}", note = "Equipment location updated from Excel workbook"))
                }
                val description = row.description.orEmpty().trim()
                if (old.zoneLocationId != zoneId || old.description != description || old.equipmentType != type) updateServiceEquipmentInternal(old.copy(zoneLocationId = zoneId, description = description, equipmentType = type))
            }
        }
        val actualMoves = moves.distinct().sorted()
        val approvedMoves = confirmedEquipmentMoves.map { it.trim() }.distinct().sorted()
        require(actualMoves == approvedMoves) {
            "Equipment move preview is out of date. Review the latest preview before applying this update."
        }
        insertActivityEvent(ActivityEventEntity(eventType = "PROJECT_UPDATED_FROM_XLSX", occurredAt = updatedAt, relatedType = "PROJECT", relatedId = project.id, beforeJson = JSONObject().put("projectName", project.name).toString(), afterJson = JSONObject().put("projectName", draft.projectName.trim()).put("projectCode", code).toString(), note = "Workbook update; omitted rows were preserved"))
        return project.id
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertSiteAreaInternal(area: SiteAreaEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertLocationInternal(location: LocationEntity): Long

    @Query("SELECT * FROM projects WHERE name = :name AND archivedAt IS NULL LIMIT 1")
    abstract suspend fun getActiveProjectByName(name: String): ProjectEntity?

    @Query("SELECT * FROM site_areas WHERE projectId = :projectId ORDER BY id")
    abstract suspend fun getSiteAreas(projectId: Long): List<SiteAreaEntity>

    @Query("SELECT * FROM locations WHERE siteAreaId = :siteAreaId AND parentLocationId IS NULL ORDER BY id")
    abstract suspend fun getAreaRoots(siteAreaId: Long): List<LocationEntity>

    @Query("SELECT * FROM locations WHERE parentLocationId = :parentId ORDER BY code COLLATE NOCASE")
    abstract suspend fun getLocationChildren(parentId: Long): List<LocationEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM locations WHERE parentLocationId = :parentId AND code = :code AND archivedAt IS NULL)")
    abstract suspend fun hasActiveChildCode(parentId: Long, code: String): Boolean

    /** Adds a real drawing unit under a configured floor, without generating its identifier. */
    @Transaction
    open suspend fun createUnitLocation(
        floorId: Long,
        unitType: UnitType,
        unitCode: String,
        createdAt: Long
    ): Long {
        val normalizedCode = unitCode.trim()
        require(normalizedCode.isNotEmpty()) { "Unit identifier cannot be blank" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        val floor = checkNotNull(getLocation(floorId)) { "Floor does not exist" }
        require(floor.type == LocationType.FLOOR) { "Units can only be added under a floor" }
        val floorNumber = floor.code.removePrefix("F").toIntOrNull()
            ?: throw IllegalArgumentException("Floor code is invalid")
        val expectedType = if (floorNumber <= 2) UnitType.TOWNHOUSE else UnitType.APARTMENT
        require(unitType == expectedType) { "This floor only accepts $expectedType units" }
        require(!hasActiveChildCode(floorId, normalizedCode)) { "This unit identifier already exists on this floor" }

        return insertLocationInternal(
            LocationEntity(
                siteAreaId = floor.siteAreaId,
                parentLocationId = floorId,
                type = if (unitType == UnitType.APARTMENT) LocationType.APARTMENT else LocationType.TOWNHOUSE,
                code = normalizedCode,
                displayName = normalizedCode,
                createdAt = createdAt
            )
        )
    }

    /** Creates the confirmed site hierarchy in one transaction; unit numbers remain operator-entered. */
    @Transaction
    open suspend fun createProjectStructure(projectName: String, createdAt: Long): Long {
        val normalizedName = projectName.trim()
        require(normalizedName.isNotEmpty()) { "Project name cannot be blank" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        require(getActiveProjectByName(normalizedName) == null) { "An active project with this name already exists" }

        val projectId = insertProjectInternal(ProjectEntity(name = normalizedName, createdAt = createdAt))
        val serviceAreaId = insertSiteAreaInternal(
            SiteAreaEntity(projectId = projectId, name = "Service Area", type = AreaType.SERVICE)
        )
        val residentialAreaId = insertSiteAreaInternal(
            SiteAreaEntity(projectId = projectId, name = "Residential Area", type = AreaType.RESIDENTIAL)
        )

        listOf("Ground Floor", "Podium 01", "Podium 02").forEachIndexed { index, levelName ->
            val levelId = insertLocationInternal(
                LocationEntity(
                    siteAreaId = serviceAreaId,
                    type = LocationType.SERVICE_LEVEL,
                    code = listOf("GF", "P01", "P02")[index],
                    displayName = levelName,
                    createdAt = createdAt
                )
            )
            (1..15).forEach { part ->
                val code = "Part %02d".format(part)
                insertLocationInternal(
                    LocationEntity(
                        siteAreaId = serviceAreaId,
                        parentLocationId = levelId,
                        type = LocationType.ZONE,
                        code = code,
                        displayName = code,
                        createdAt = createdAt
                    )
                )
            }
        }

        (1..6).forEach { towerNumber ->
            val towerCode = "T%02d".format(towerNumber)
            val towerId = insertLocationInternal(
                LocationEntity(
                    siteAreaId = residentialAreaId,
                    type = LocationType.TOWER,
                    code = towerCode,
                    displayName = "Tower $towerNumber",
                    createdAt = createdAt
                )
            )
            (1..13).forEach { floorNumber ->
                val floorCode = "F%02d".format(floorNumber)
                insertLocationInternal(
                    LocationEntity(
                        siteAreaId = residentialAreaId,
                        parentLocationId = towerId,
                        type = LocationType.FLOOR,
                        code = floorCode,
                        displayName = "Floor $floorNumber",
                        createdAt = createdAt
                    )
                )
            }
        }
        return projectId
    }

    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertWorkItem(item: WorkItemEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertWorkStageExecution(stage: WorkStageExecutionEntity): Long
    @Update abstract suspend fun updateWorkStageExecution(stage: WorkStageExecutionEntity)

    @Query("SELECT * FROM work_items WHERE locationId = :locationId AND workType = :workType AND scopeKey = :scopeKey LIMIT 1")
    abstract suspend fun findWorkItem(locationId: Long, workType: WorkType, scopeKey: String): WorkItemEntity?

    @Query("SELECT wi.* FROM work_items wi LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId WHERE (wi.serviceEquipmentId IS NULL AND wi.locationId = :locationId) OR se.zoneLocationId = :locationId ORDER BY wi.workType, wi.scopeKey")
    abstract suspend fun getWorkItemsForLocation(locationId: Long): List<WorkItemEntity>

    @Query("SELECT * FROM work_items WHERE serviceEquipmentId = :equipmentId LIMIT 1")
    abstract suspend fun getWorkItemForServiceEquipment(equipmentId: Long): WorkItemEntity?

    @Query("SELECT * FROM work_stage_executions WHERE workItemId = :workItemId ORDER BY id")
    abstract suspend fun getWorkStages(workItemId: Long): List<WorkStageExecutionEntity>

    @Query("SELECT * FROM work_stage_executions WHERE workItemId = :workItemId AND stageKey = :stageKey LIMIT 1")
    abstract suspend fun findWorkStage(workItemId: Long, stageKey: String): WorkStageExecutionEntity?

    @Transaction
    open suspend fun ensureWorkItem(locationId: Long, workType: WorkType, fcuId: Long?, scopeKey: String, stageKeys: List<String>, createdAt: Long, serviceEquipmentId: Long? = null): Long {
        require(locationId > 0) { "A valid location is required" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        require(scopeKey.isNotBlank()) { "Work scope key cannot be blank" }
        require(stageKeys.isNotEmpty() && stageKeys.all { it.isNotBlank() } && stageKeys.distinct().size == stageKeys.size) {
            "Work stages must be non-empty, non-blank, and unique"
        }
        require(
            (workType == WorkType.PIPE && fcuId == null && serviceEquipmentId == null) ||
                (workType == WorkType.FCU && ((fcuId != null && fcuId > 0 && serviceEquipmentId == null) ||
                    (serviceEquipmentId != null && serviceEquipmentId > 0 && fcuId == null)))
        ) { "Pipe work has no FCU reference; FCU work must reference exactly one residential or service FCU" }
        if (serviceEquipmentId != null) {
            val equipment = checkNotNull(getServiceEquipmentById(serviceEquipmentId)) { "Service FCU does not exist" }
            check(equipment.equipmentType == ServiceEquipmentType.FCU) { "Only service FCUs can have an FCU work workflow" }
            check(equipment.zoneLocationId == locationId) { "Service FCU must be tracked at its registered Part/Zone" }
        }
        val existing = if (serviceEquipmentId != null) {
            getWorkItemForServiceEquipment(serviceEquipmentId)
        } else {
            findWorkItem(locationId, workType, scopeKey)
        }
        if (existing != null) {
            check(existing.fcuId == fcuId && existing.serviceEquipmentId == serviceEquipmentId) {
                "The existing work scope is linked to a different FCU; refusing to reuse it"
            }
        }
        val itemId = existing?.id ?: insertWorkItem(
            WorkItemEntity(locationId = locationId, workType = workType, fcuId = fcuId, scopeKey = scopeKey, createdAt = createdAt, serviceEquipmentId = serviceEquipmentId)
        )
        stageKeys.forEach { key ->
            if (findWorkStage(itemId, key) == null) {
                insertWorkStageExecution(
                    WorkStageExecutionEntity(workItemId = itemId, stageKey = key, status = ExecutionStatus.NOT_READY, updatedAt = createdAt)
                )
            }
        }
        return itemId
    }

    @Transaction
    open suspend fun setWorkStageStatus(workItemId: Long, stageKey: String, status: ExecutionStatus, changedAt: Long): Boolean {
        val current = checkNotNull(findWorkStage(workItemId, stageKey)) { "Work stage does not exist" }
        if (current.status == ExecutionStatus.COMPLETED && status != ExecutionStatus.COMPLETED) {
            throw IllegalStateException("Completed stages are historical records and cannot be reopened here")
        }

        val workItem = checkNotNull(getWorkItemById(workItemId)) { "Work item does not exist" }
        val isStartingOrCompleting = status == ExecutionStatus.IN_PROGRESS || status == ExecutionStatus.COMPLETED
        if (workItem.workType == WorkType.FCU && isStartingOrCompleting) {
            when (stageKey) {
                "Valve Package Installation" -> {
                    val currentWorkLocationId = workItem.serviceEquipmentId?.let { getServiceEquipmentById(it)?.zoneLocationId } ?: workItem.locationId
                    val pipeItem = checkNotNull(getPipeWorkItem(currentWorkLocationId)) {
                        "Pipe work must be initialized before valve package installation"
                    }
                    val pipeInstallation = findWorkStage(pipeItem.id, "Pipe Installation")
                    check(pipeInstallation?.status == ExecutionStatus.COMPLETED) {
                        "Pipe installation must be completed before valve package installation"
                    }
                    check(getApprovedHandover(pipeItem.id, HandoverKind.PIPE_SCOPE) != null) {
                        "Pipe scope must be approved by the consultant before valve package installation"
                    }
                }
                "Valve Package Pressure Test" -> {
                    check(findWorkStage(workItemId, "Valve Package Installation")?.status == ExecutionStatus.COMPLETED) {
                        "Valve package installation must be completed before its pressure test"
                    }
                }
            }
        }

        val startedAt = current.startedAt ?: if (status == ExecutionStatus.IN_PROGRESS || status == ExecutionStatus.COMPLETED) changedAt else null
        val completedAt = if (status == ExecutionStatus.COMPLETED) current.completedAt ?: changedAt else current.completedAt
        updateWorkStageExecution(current.copy(status = status, startedAt = startedAt, completedAt = completedAt, updatedAt = changedAt))
        return true
    }

    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertUnitConfiguration(configuration: UnitConfigurationEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertUnitRoom(room: UnitRoomEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertUnitFcu(fcu: UnitFcuEntity): Long

    @Query("SELECT * FROM locations WHERE id = :locationId")
    abstract suspend fun getLocation(locationId: Long): LocationEntity?

    @Query("SELECT * FROM unit_configurations WHERE locationId = :locationId LIMIT 1")
    abstract suspend fun getUnitConfiguration(locationId: Long): UnitConfigurationEntity?

    @Query("SELECT * FROM unit_rooms WHERE unitId = :unitId ORDER BY id")
    abstract suspend fun getUnitRooms(unitId: Long): List<UnitRoomEntity>

    @Query("SELECT * FROM unit_fcus WHERE unitId = :unitId ORDER BY id")
    abstract suspend fun getUnitFcus(unitId: Long): List<UnitFcuEntity>

    @Transaction
    open suspend fun createUnitConfiguration(
        locationId: Long,
        unitType: UnitType,
        rooms: List<UnitRoomInput>,
        createdAt: Long
    ): Long {
        val location = checkNotNull(getLocation(locationId)) { "Target location does not exist" }
        val expectedLocationType = when (unitType) {
            UnitType.APARTMENT -> LocationType.APARTMENT
            UnitType.TOWNHOUSE -> LocationType.TOWNHOUSE
        }
        require(location.type == expectedLocationType) { "Unit type does not match target location" }
        require(getUnitConfiguration(locationId) == null) { "This location already has a unit configuration" }
        require(rooms.map(UnitRoomInput::roomKey).distinct().size == rooms.size) { "Room keys must be unique" }
        require(rooms.all { it.roomKey.isNotBlank() && it.displayName.isNotBlank() }) { "Room names cannot be blank" }

        val unitId = insertUnitConfiguration(
            UnitConfigurationEntity(locationId = locationId, unitType = unitType, createdAt = createdAt)
        )
        rooms.forEach { input ->
            val roomId = insertUnitRoom(
                UnitRoomEntity(
                    unitId = unitId,
                    roomKey = input.roomKey,
                    displayName = input.displayName,
                    isCustomName = input.isCustomName
                )
            )
            insertUnitFcu(
                UnitFcuEntity(
                    unitId = unitId,
                    roomId = roomId,
                    label = "${input.displayName} FCU"
                )
            )
        }
        return unitId
    }

    /** Copies configuration only. Execution history, assignments and handovers are intentionally excluded. */
    @Transaction
    open suspend fun copyUnitConfiguration(
        sourceLocationId: Long,
        targetLocationId: Long,
        copiedAt: Long
    ): Long {
        require(sourceLocationId != targetLocationId) { "Source and target locations must differ" }
        val sourceLocation = checkNotNull(getLocation(sourceLocationId)) { "Source location does not exist" }
        val targetLocation = checkNotNull(getLocation(targetLocationId)) { "Target location does not exist" }
        require(sourceLocation.type == targetLocation.type) { "Source and target unit types must match" }

        val source = checkNotNull(getUnitConfiguration(sourceLocationId)) { "Source unit has no configuration" }
        require(getUnitConfiguration(targetLocationId) == null) { "Target location already has a unit configuration" }

        val newUnitId = insertUnitConfiguration(
            UnitConfigurationEntity(
                locationId = targetLocationId,
                unitType = source.unitType,
                copiedFromUnitId = source.id,
                createdAt = copiedAt
            )
        )
        val sourceRooms = getUnitRooms(source.id)
        val sourceFcuList = getUnitFcus(source.id)
        require(sourceFcuList.size == sourceRooms.size &&
            sourceFcuList.map(UnitFcuEntity::roomId).distinct().size == sourceRooms.size
        ) { "Source unit configuration is incomplete: every room must have exactly one FCU" }
        val sourceFcus = sourceFcuList.associateBy(UnitFcuEntity::roomId)
        sourceRooms.forEach { sourceRoom ->
            val newRoomId = insertUnitRoom(
                UnitRoomEntity(
                    unitId = newUnitId,
                    roomKey = sourceRoom.roomKey,
                    displayName = sourceRoom.displayName,
                    isCustomName = sourceRoom.isCustomName
                )
            )
            sourceFcus[sourceRoom.id]?.let { sourceFcu ->
                insertUnitFcu(
                    UnitFcuEntity(
                        unitId = newUnitId,
                        roomId = newRoomId,
                        label = sourceFcu.label
                    )
                )
            }
        }
        return newUnitId
    }


    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertConsultantHandoverInternal(handover: ConsultantHandoverEntity): Long

    @Update
    protected abstract suspend fun updateConsultantHandoverInternal(handover: ConsultantHandoverEntity)

    @Query("SELECT * FROM consultant_handovers WHERE workItemId = :workItemId ORDER BY submittedAt DESC, id DESC")
    abstract suspend fun getHandoversForWorkItem(workItemId: Long): List<ConsultantHandoverEntity>

    @Query("SELECT * FROM consultant_handovers WHERE workItemId = :workItemId AND kind = :kind AND status = 'PENDING' LIMIT 1")
    abstract suspend fun getPendingHandover(workItemId: Long, kind: HandoverKind): ConsultantHandoverEntity?

    @Query("SELECT * FROM consultant_handovers WHERE workItemId = :workItemId AND kind = :kind AND status = 'APPROVED' ORDER BY decidedAt DESC LIMIT 1")
    abstract suspend fun getApprovedHandover(workItemId: Long, kind: HandoverKind): ConsultantHandoverEntity?

    @Query("SELECT * FROM work_items WHERE locationId = :locationId AND workType = 'PIPE' AND scopeKey = 'PIPE_MAIN' LIMIT 1")
    abstract suspend fun getPipeWorkItem(locationId: Long): WorkItemEntity?

    @Query("SELECT * FROM work_items WHERE id = :workItemId LIMIT 1")
    abstract suspend fun getWorkItemById(workItemId: Long): WorkItemEntity?

    @Query("SELECT * FROM consultant_handovers WHERE id = :handoverId LIMIT 1")
    abstract suspend fun getHandoverById(handoverId: Long): ConsultantHandoverEntity?

    @Transaction
    open suspend fun submitConsultantHandover(workItemId: Long, kind: HandoverKind, submittedAt: Long, notes: String?): Long {
        require(submittedAt >= 0) { "Submission time cannot be negative" }
        val workItem = checkNotNull(getWorkItemById(workItemId)) { "Work item does not exist" }
        val requiredWorkType = if (kind == HandoverKind.PIPE_SCOPE) WorkType.PIPE else WorkType.FCU
        require(workItem.workType == requiredWorkType) {
            if (kind == HandoverKind.PIPE_SCOPE) "Pipe scope handover must belong to pipe work"
            else "FCU handover must belong to an FCU work item"
        }
        val requiredStage = when (kind) {
            HandoverKind.PIPE_SCOPE -> "Pipe Consultant Inspection / Handover"
            HandoverKind.FCU_INSTALLATION -> "FCU Installation"
            HandoverKind.VALVE_PACKAGE -> "Valve Package Installation"
            HandoverKind.FCU_INSULATION -> "FCU Insulation"
        }
        check(findWorkStage(workItemId, requiredStage)?.status == ExecutionStatus.COMPLETED) {
            "$requiredStage must be completed before submitting this consultant handover"
        }
        check(getPendingHandover(workItemId, kind) == null) { "A handover of this type is already pending" }
        val currentHandoverLocationId = workItem.serviceEquipmentId?.let { getServiceEquipmentById(it)?.zoneLocationId } ?: workItem.locationId
        if (kind == HandoverKind.VALVE_PACKAGE) {
            val pipeItem = checkNotNull(getPipeWorkItem(currentHandoverLocationId)) { "Pipe work has not been initialized" }
            check(getApprovedHandover(pipeItem.id, HandoverKind.PIPE_SCOPE) != null) {
                "Pipe scope must be approved by the consultant before valve package handover"
            }
        }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val handoverId = insertConsultantHandoverInternal(
            ConsultantHandoverEntity(workItemId = workItemId, kind = kind, status = HandoverStatus.PENDING, submittedAt = submittedAt, notes = cleanNotes)
        )
        insertActivityEvent(ActivityEventEntity(
            eventType = "CONSULTANT_HANDOVER_SUBMITTED",
            occurredAt = submittedAt,
            relatedType = "CONSULTANT_HANDOVER",
            relatedId = handoverId,
            locationId = currentHandoverLocationId,
            afterJson = "{\"workItemId\":$workItemId,\"kind\":\"$kind\",\"status\":\"PENDING\"}",
            note = cleanNotes
        ))
        return handoverId
    }

    @Transaction
    open suspend fun decideConsultantHandover(handoverId: Long, approved: Boolean, decidedAt: Long, notes: String?): Boolean {
        require(decidedAt >= 0) { "Decision time cannot be negative" }
        val current = checkNotNull(getHandoverById(handoverId)) { "Handover does not exist" }
        check(current.status == HandoverStatus.PENDING) { "Only pending handovers can receive a decision" }
        require(decidedAt >= current.submittedAt) { "Decision time cannot precede submission" }
        val cleanNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val nextStatus = if (approved) HandoverStatus.APPROVED else HandoverStatus.REJECTED
        updateConsultantHandoverInternal(current.copy(
            status = nextStatus,
            decidedAt = decidedAt,
            notes = cleanNotes ?: current.notes
        ))
        val workItem = checkNotNull(getWorkItemById(current.workItemId))
        val currentHandoverLocationId = workItem.serviceEquipmentId?.let { getServiceEquipmentById(it)?.zoneLocationId } ?: workItem.locationId
        insertActivityEvent(ActivityEventEntity(
            eventType = if (approved) "CONSULTANT_HANDOVER_APPROVED" else "CONSULTANT_HANDOVER_REJECTED",
            occurredAt = decidedAt,
            relatedType = "CONSULTANT_HANDOVER",
            relatedId = handoverId,
            locationId = currentHandoverLocationId,
            beforeJson = "{\"status\":\"PENDING\"}",
            afterJson = "{\"status\":\"$nextStatus\"}",
            note = cleanNotes
        ))
        return true
    }

    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertWorker(worker: WorkerEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertTeam(team: TeamEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) protected abstract suspend fun insertMembershipInternal(membership: TeamMembershipEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) protected abstract suspend fun insertAssignmentInternal(assignment: WorkerAssignmentEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertActivityEvent(event: ActivityEventEntity): Long
    @Query("SELECT * FROM workers WHERE archivedAt IS NULL ORDER BY fullName COLLATE NOCASE") abstract suspend fun getActiveWorkers(): List<WorkerEntity>
    @Query("SELECT * FROM worker_assignments WHERE workerId = :workerId AND endedAt IS NULL LIMIT 1") abstract suspend fun getActiveAssignment(workerId: Long): WorkerAssignmentEntity?
    @Query("SELECT * FROM worker_assignments WHERE workerId = :workerId ORDER BY startedAt DESC, id DESC LIMIT 1") abstract suspend fun getLatestAssignment(workerId: Long): WorkerAssignmentEntity?
    @Query("SELECT * FROM team_memberships WHERE workerId = :workerId AND endedAt IS NULL LIMIT 1") abstract suspend fun getPrimaryMembership(workerId: Long): TeamMembershipEntity?
    @Query("SELECT * FROM team_memberships WHERE workerId = :workerId ORDER BY startedAt DESC, id DESC LIMIT 1") abstract suspend fun getLatestMembership(workerId: Long): TeamMembershipEntity?
    @Query("UPDATE worker_assignments SET endedAt = :endedAt WHERE id = :assignmentId AND endedAt IS NULL") abstract suspend fun closeAssignment(assignmentId: Long, endedAt: Long): Int
    @Query("UPDATE team_memberships SET endedAt = :endedAt WHERE id = :membershipId AND endedAt IS NULL") abstract suspend fun closeMembership(membershipId: Long, endedAt: Long): Int
    @Transaction
    open suspend fun transferWorker(workerId: Long, newAssignment: WorkerAssignmentEntity, transferredAt: Long): Long {
        require(newAssignment.workerId == workerId) { "Assignment worker does not match transfer worker" }
        require(newAssignment.startedAt == transferredAt) { "Transfer timestamp must match new assignment start" }
        require(transferredAt >= 0) { "Transfer time cannot be negative" }
        val previous = getActiveAssignment(workerId)
        if (previous != null) {
            AssignmentTimelineRules.requireValidTransfer(previous.startedAt, transferredAt)
            check(closeAssignment(previous.id, transferredAt) == 1) { "Previous assignment changed during transfer" }
        } else {
            val latest = getLatestAssignment(workerId)
            check(latest == null || latest.endedAt != null) { "Worker has an open assignment that cannot be transferred safely" }
            AssignmentTimelineRules.requireValidNewStart(transferredAt, latest?.endedAt)
        }
        return insertAssignmentInternal(newAssignment)
    }
    @Transaction
    open suspend fun startAssignment(assignment: WorkerAssignmentEntity): Long {
        require(assignment.endedAt == null) { "A new assignment must be active" }
        check(getActiveAssignment(assignment.workerId) == null) { "Worker already has an active assignment; use transferWorker" }
        val latest = getLatestAssignment(assignment.workerId)
        check(latest == null || latest.endedAt != null) { "Worker has an open assignment that cannot be started over" }
        AssignmentTimelineRules.requireValidNewStart(assignment.startedAt, latest?.endedAt)
        return insertAssignmentInternal(assignment)
    }
    @Transaction
    open suspend fun moveWorkerToTeam(workerId: Long, newTeamId: Long, movedAt: Long): Long {
        require(movedAt >= 0) { "Team change time cannot be negative" }
        val current = getPrimaryMembership(workerId)
        if (current != null) {
            AssignmentTimelineRules.requireValidTransfer(current.startedAt, movedAt)
            check(closeMembership(current.id, movedAt) == 1) { "Previous team membership changed" }
        } else {
            val latest = getLatestMembership(workerId)
            check(latest == null || latest.endedAt != null) { "Worker has an open team membership that cannot be replaced" }
            AssignmentTimelineRules.requireValidNewStart(movedAt, latest?.endedAt)
        }
        return insertMembershipInternal(TeamMembershipEntity(workerId = workerId, teamId = newTeamId, startedAt = movedAt))
    }
}

@Database(
    entities = [ProjectEntity::class, ProjectImportIdentityEntity::class, SiteAreaEntity::class, LocationEntity::class, UnitConfigurationEntity::class, UnitRoomEntity::class, UnitFcuEntity::class, WorkerEntity::class, TeamEntity::class, TeamMembershipEntity::class, WorkGroupEntity::class, WorkGroupMemberEntity::class, AttendanceEntity::class, DailyPlanEntity::class, PlannedAssignmentEntity::class, PlannedAssignmentWorkerEntity::class, WorkerAssignmentEntity::class, ServiceEquipmentEntity::class, WorkItemEntity::class, WorkStageExecutionEntity::class, LocationControlEntity::class, ConsultantHandoverEntity::class, ActionAlertEntity::class, ActivityEventEntity::class],
    version = 3,
    exportSchema = true
)
@TypeConverters(ChwConverters::class)
abstract class ChwAppDatabase : RoomDatabase() {
    abstract fun chwDao(): ChwDao
}
