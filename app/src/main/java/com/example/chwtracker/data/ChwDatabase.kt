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
import com.example.chwtracker.data.importing.ProjectImportDraft
import com.example.chwtracker.data.importing.ProjectImportValidator
import com.example.chwtracker.data.importing.ProjectImportUpdatePreview

/** Persisted domain values. Keep these stable; changing a stored name requires a migration. */
enum class AreaType { SERVICE, RESIDENTIAL }
enum class LocationType { SERVICE_LEVEL, ZONE, TOWER, FLOOR, UNIT, APARTMENT, TOWNHOUSE }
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
    val unitType: String,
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

@Entity(tableName = "teams", indices = [Index("projectId")])
data class TeamEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long, val archivedAt: Long? = null, val projectId: Long? = null)

@Entity(tableName = "team_memberships", foreignKeys = [ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = TeamEntity::class, parentColumns = ["id"], childColumns = ["teamId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workerId"), Index("teamId"), Index(value = ["workerId", "endedAt"])])
data class TeamMembershipEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workerId: Long, val teamId: Long, val startedAt: Long, val endedAt: Long? = null)

@Entity(tableName = "work_groups", indices = [Index("projectId")])
data class WorkGroupEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long, val endedAt: Long? = null, val projectId: Long? = null)

@Entity(tableName = "work_group_members", foreignKeys = [ForeignKey(entity = WorkGroupEntity::class, parentColumns = ["id"], childColumns = ["workGroupId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workGroupId"), Index("workerId")])
data class WorkGroupMemberEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workGroupId: Long, val workerId: Long, val startedAt: Long, val endedAt: Long? = null)

@Entity(tableName = "attendance", foreignKeys = [ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT)], indices = [Index(value = ["projectId", "workerId", "workDate"], unique = true), Index("workDate"), Index(value = ["projectId", "workDate"])])
data class AttendanceEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workerId: Long, val workDate: String, val status: AttendanceStatus, val recordedAt: Long, val note: String? = null, val projectId: Long? = null)

@Entity(tableName = "daily_plans", indices = [Index(value = ["projectId", "planDate", "kind"], unique = true)])
data class DailyPlanEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val planDate: String, val kind: PlanKind, val createdAt: Long, val finalizedAt: Long? = null, val projectId: Long? = null)

@Entity(tableName = "planned_assignments", foreignKeys = [ForeignKey(entity = DailyPlanEntity::class, parentColumns = ["id"], childColumns = ["planId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkGroupEntity::class, parentColumns = ["id"], childColumns = ["workGroupId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkItemEntity::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("planId"), Index("locationId"), Index("workGroupId"), Index("workItemId")])
data class PlannedAssignmentEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val planId: Long, val locationId: Long, val workGroupId: Long? = null, val workType: WorkType, val stageKey: String, val createdAt: Long, val workItemId: Long? = null)

@Entity(tableName = "planned_assignment_workers", foreignKeys = [ForeignKey(entity = PlannedAssignmentEntity::class, parentColumns = ["id"], childColumns = ["plannedAssignmentId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("plannedAssignmentId"), Index("workerId")])
data class PlannedAssignmentWorkerEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val plannedAssignmentId: Long, val workerId: Long, val isVacantPosition: Boolean = false)

data class PlannedWorkerPosition(val workerId: Long, val isVacantPosition: Boolean = false)
data class PlannedAssignmentDraft(
    val locationId: Long,
    val workType: WorkType,
    val stageKey: String,
    val workers: List<PlannedWorkerPosition>,
    val workItemId: Long? = null
)

@Entity(tableName = "worker_assignments", foreignKeys = [ForeignKey(entity = WorkerEntity::class, parentColumns = ["id"], childColumns = ["workerId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = LocationEntity::class, parentColumns = ["id"], childColumns = ["locationId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkGroupEntity::class, parentColumns = ["id"], childColumns = ["workGroupId"], onDelete = ForeignKey.RESTRICT), ForeignKey(entity = WorkItemEntity::class, parentColumns = ["id"], childColumns = ["workItemId"], onDelete = ForeignKey.RESTRICT)], indices = [Index("workerId"), Index("locationId"), Index("workGroupId"), Index(value = ["workerId", "endedAt"]), Index("workItemId")])
data class WorkerAssignmentEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val workerId: Long, val workGroupId: Long? = null, val locationId: Long, val workType: WorkType, val stageKey: String, val startedAt: Long, val endedAt: Long? = null, val workItemId: Long? = null)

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

data class ProjectDirectoryRow(
    val id: Long,
    val name: String,
    val projectCode: String,
    val description: String,
    val createdAt: Long
)

data class DashboardCounts(
    val totalWorkers: Int,
    val assignedWorkers: Int,
    val activeWorkGroups: Int,
    val activeTeams: Int,
    val totalUnits: Int,
    val readyLocations: Int,
    val inProgressStages: Int,
    val onHoldStages: Int,
    val completedStages: Int,
    val presentToday: Int,
    val absentToday: Int,
    val openAlerts: Int
)

data class ReadyLocationAlertRow(val relatedId: Long, val message: String)
data class OnHoldStageAlertRow(val relatedId: Long, val stageKey: String, val locationName: String)
data class CarryForwardStageRow(
    val stageExecutionId: Long,
    val workItemId: Long,
    val locationId: Long,
    val locationName: String,
    val workType: WorkType,
    val stageKey: String,
    val statusSummary: String,
    val scopeName: String
)
data class HandoverAlertRow(
    val relatedId: Long,
    val handoverKind: String,
    val handoverStatus: String,
    val stageKey: String?,
    val locationName: String
)
data class TeamMovementHistoryRow(
    val membershipId: Long,
    val workerId: Long,
    val workerName: String,
    val workerCode: String,
    val teamId: Long,
    val teamName: String,
    val startedAt: Long,
    val endedAt: Long?,
    val previousTeamName: String?
)

data class AssignmentMovementHistoryRow(
    val assignmentId: Long,
    val workerId: Long,
    val workerName: String,
    val workerCode: String,
    val locationName: String,
    val workType: WorkType,
    val stageKey: String,
    val startedAt: Long,
    val endedAt: Long?,
    val previousLocationName: String?,
    val previousWorkType: WorkType?,
    val previousStageKey: String?,
    val groupName: String?
)

data class HandoverReportRow(
    val handoverId: Long,
    val locationName: String,
    val scopeName: String,
    val kind: String,
    val status: String,
    val submittedAt: Long,
    val decidedAt: Long?,
    val notes: String?
)

data class ActionAlertCandidate(
    val alertType: String,
    val relatedType: String,
    val relatedId: Long,
    val message: String
)

@Dao
abstract class ChwDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertServiceEquipmentInternal(equipment: ServiceEquipmentEntity): Long

    @Query("SELECT * FROM service_equipment WHERE projectId = :projectId AND archivedAt IS NULL ORDER BY normalizedName COLLATE NOCASE")
    abstract suspend fun getServiceEquipment(projectId: Long): List<ServiceEquipmentEntity>

    @Query("SELECT * FROM service_equipment WHERE projectId = :projectId ORDER BY normalizedName COLLATE NOCASE")
    protected abstract suspend fun getAllServiceEquipmentForProjectIncludingArchived(projectId: Long): List<ServiceEquipmentEntity>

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
    @Query("""
        SELECT p.id AS id, p.name AS name, COALESCE(pi.projectCode, '') AS projectCode,
               COALESCE(pi.description, '') AS description, p.createdAt AS createdAt
        FROM projects p
        LEFT JOIN project_import_identities pi ON pi.projectId = p.id
        WHERE p.archivedAt IS NULL
        ORDER BY p.createdAt DESC, p.id DESC
    """)
    abstract suspend fun getActiveProjects(): List<ProjectDirectoryRow>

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
            val unitType = unit.unitType.trim()
            val locationId = insertLocationInternal(
                LocationEntity(siteAreaId = residentialAreaId, parentLocationId = floorId, type = LocationType.UNIT, code = unit.unitCode.trim(), displayName = unit.unitCode.trim(), createdAt = importedAt)
            )
            val unitId = insertUnitConfiguration(
                UnitConfigurationEntity(locationId = locationId, unitType = unitType, createdAt = importedAt)
            )
            val rows = fcuRowsByUnit[Triple(towerKey, unit.floorNumber, unit.unitCode.trim().lowercase(java.util.Locale.ROOT))].orEmpty()
            rows.forEach { row ->
                val roomId = insertUnitRoom(
                    UnitRoomEntity(unitId = unitId, roomKey = row.roomKey.trim(), displayName = row.roomName.trim(), isCustomName = true)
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
            val location = floorId?.let { getLocationChildren(it).firstOrNull { child -> norm(child.code) == norm(row.unitCode) && child.type in setOf(LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE) } }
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
        val equipment = getAllServiceEquipmentForProjectIncludingArchived(project.id).associateBy { it.normalizedName }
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
            val unitType = row.unitType.trim()
            val oldLoc = getLocationChildren(floorId).firstOrNull { norm(it.code) == norm(row.unitCode) && it.type in setOf(LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE) }
            val locationId = oldLoc?.id ?: insertLocationInternal(LocationEntity(siteAreaId = residentialArea.id, parentLocationId = floorId, type = LocationType.UNIT, code = row.unitCode.trim(), displayName = row.unitCode.trim(), createdAt = updatedAt))
            val rows = fcuRows[Triple(towerKey, row.floorNumber, norm(row.unitCode))].orEmpty()
            val config = getUnitConfiguration(locationId)
            if (config == null) {
                val unitId = insertUnitConfiguration(UnitConfigurationEntity(locationId = locationId, unitType = unitType, createdAt = updatedAt))
                rows.forEach { f ->
                    val roomId = insertUnitRoom(UnitRoomEntity(unitId = unitId, roomKey = f.roomKey.trim(), displayName = f.roomName.trim(), isCustomName = true))
                    insertUnitFcu(UnitFcuEntity(unitId = unitId, roomId = roomId, label = f.fcuLabel?.takeIf { it.isNotBlank() }?.trim() ?: f.roomName.trim() + " FCU"))
                }
            } else {
                require(config.unitType.equals(unitType, ignoreCase = true)) { "Unit type change is blocked for existing unit " + row.unitCode }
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
                        val roomId = insertUnitRoom(UnitRoomEntity(unitId = config.id, roomKey = f.roomKey.trim(), displayName = f.roomName.trim(), isCustomName = true))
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

        val equipment = getAllServiceEquipmentForProjectIncludingArchived(project.id).associateBy { it.normalizedName }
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
                if (old.archivedAt != null || old.zoneLocationId != zoneId || old.description != description || old.equipmentType != type) {
                    updateServiceEquipmentInternal(old.copy(
                        zoneLocationId = zoneId,
                        description = description,
                        equipmentType = type,
                        archivedAt = null
                    ))
                }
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
        unitType: String,
        unitCode: String,
        createdAt: Long
    ): Long {
        require(unitType.trim().isNotEmpty()) { "Unit type cannot be blank" }
        val normalizedCode = unitCode.trim()
        require(normalizedCode.isNotEmpty()) { "Unit identifier cannot be blank" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        val floor = checkNotNull(getLocation(floorId)) { "Floor does not exist" }
        require(floor.type == LocationType.FLOOR) { "Units can only be added under a floor" }
        require(!hasActiveChildCode(floorId, normalizedCode)) { "This unit identifier already exists on this floor" }

        return insertLocationInternal(
            LocationEntity(
                siteAreaId = floor.siteAreaId,
                parentLocationId = floorId,
                type = LocationType.UNIT,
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

    @Query("""
        SELECT wse.id AS stageExecutionId,
               wi.id AS workItemId,
               CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END AS locationId,
               l.displayName AS locationName,
               wi.workType AS workType,
               wse.stageKey AS stageKey,
               wse.status AS statusSummary,
               COALESCE(se.equipmentName, uf.label, wi.scopeKey) AS scopeName
        FROM work_stage_executions wse
        INNER JOIN work_items wi ON wi.id = wse.workItemId
        LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
        LEFT JOIN unit_fcus uf ON uf.id = wi.fcuId
        INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
        WHERE wse.status IN ('IN_PROGRESS', 'ON_HOLD')
          AND l.archivedAt IS NULL
        ORDER BY wse.updatedAt DESC, l.displayName COLLATE NOCASE, scopeName COLLATE NOCASE, wse.stageKey COLLATE NOCASE
    """)
    abstract suspend fun getCarryForwardStages(): List<CarryForwardStageRow>

    @Query("""
        SELECT wse.id AS stageExecutionId, wi.id AS workItemId,
               CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END AS locationId,
               l.displayName AS locationName, wi.workType AS workType, wse.stageKey AS stageKey,
               wse.status AS statusSummary, COALESCE(se.equipmentName, uf.label, wi.scopeKey) AS scopeName
        FROM work_stage_executions wse
        INNER JOIN work_items wi ON wi.id = wse.workItemId
        LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
        LEFT JOIN unit_fcus uf ON uf.id = wi.fcuId
        INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE sa.projectId = :projectId AND wse.status IN ('IN_PROGRESS', 'ON_HOLD') AND l.archivedAt IS NULL
        ORDER BY wse.updatedAt DESC, l.displayName COLLATE NOCASE, scopeName COLLATE NOCASE, wse.stageKey COLLATE NOCASE
    """)
    abstract suspend fun getCarryForwardStagesForProject(projectId: Long): List<CarryForwardStageRow>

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
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(changedAt)
        val current = checkNotNull(findWorkStage(workItemId, stageKey)) { "Work stage does not exist" }
        check(changedAt >= current.updatedAt) { "Stage update time cannot precede its latest recorded change" }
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
        if (current.status != status) {
            val eventLocationId = workItem.serviceEquipmentId
                ?.let { getServiceEquipmentById(it)?.zoneLocationId }
                ?: workItem.locationId
            insertActivityEvent(ActivityEventEntity(
                eventType = "WORK_STAGE_STATUS_CHANGED",
                occurredAt = changedAt,
                relatedType = "WORK_STAGE",
                relatedId = current.id,
                locationId = eventLocationId,
                beforeJson = JSONObject().put("status", current.status.name)
                    .put("startedAt", current.startedAt).put("completedAt", current.completedAt).toString(),
                afterJson = JSONObject().put("status", status.name)
                    .put("startedAt", startedAt).put("completedAt", completedAt)
                    .put("workItemId", workItemId).put("workType", workItem.workType.name)
                    .put("stageKey", stageKey).toString(),
                note = "$stageKey changed from ${current.status.name} to ${status.name}"
            ))
        }
        return true
    }

    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertUnitConfiguration(configuration: UnitConfigurationEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertUnitRoom(room: UnitRoomEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertUnitFcu(fcu: UnitFcuEntity): Long

    @Query("SELECT * FROM locations WHERE id = :locationId")
    abstract suspend fun getLocation(locationId: Long): LocationEntity?

    @Query("SELECT * FROM location_controls WHERE locationId = :locationId LIMIT 1")
    abstract suspend fun getLocationControl(locationId: Long): LocationControlEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertLocationControlInternal(control: LocationControlEntity): Long

    @Query("""
        UPDATE location_controls
        SET isReady = :isReady, priority = :priority, executionOrder = :executionOrder,
            status = :status, updatedAt = :updatedAt
        WHERE locationId = :locationId
    """)
    protected abstract suspend fun updateLocationControlInternal(
        locationId: Long, isReady: Boolean, priority: Priority,
        executionOrder: Int, status: ExecutionStatus?, updatedAt: Long
    ): Int

    @Transaction
    open suspend fun saveLocationControl(
        locationId: Long,
        isReady: Boolean,
        priority: Priority,
        executionOrder: Int,
        status: ExecutionStatus?,
        updatedAt: Long
    ) {
        require(executionOrder >= 1) { "Execution order must be 1 or greater" }
        val location = checkNotNull(getLocation(locationId)) { "Location does not exist" }
        require(location.archivedAt == null) { "Archived locations cannot be updated" }
        require(location.type in listOf(LocationType.ZONE, LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)) {
            "Controls can only be set for a Zone, Apartment or Townhouse"
        }
        val previous = getLocationControl(locationId)
        val before = previous?.let {
            JSONObject().put("isReady", it.isReady).put("priority", it.priority.name)
                .put("executionOrder", it.executionOrder).put("status", it.status?.name).toString()
        }
        if (previous == null) {
            insertLocationControlInternal(LocationControlEntity(
                locationId = locationId, isReady = isReady, priority = priority,
                executionOrder = executionOrder, status = status, updatedAt = updatedAt
            ))
        } else {
            check(updateLocationControlInternal(
                locationId, isReady, priority, executionOrder, status, updatedAt
            ) == 1) { "Location controls changed while saving" }
        }
        val after = JSONObject().put("isReady", isReady).put("priority", priority.name)
            .put("executionOrder", executionOrder).put("status", status?.name).toString()
        if (before != after) {
            insertActivityEvent(ActivityEventEntity(
                eventType = "LOCATION_CONTROLS_UPDATED", occurredAt = updatedAt,
                relatedType = "LOCATION", relatedId = locationId, locationId = locationId,
                beforeJson = before, afterJson = after,
                note = "Readiness, priority, execution order or location status updated"
            ))
        }
    }

    @Query("SELECT * FROM unit_configurations WHERE locationId = :locationId LIMIT 1")
    abstract suspend fun getUnitConfiguration(locationId: Long): UnitConfigurationEntity?

    @Query("SELECT * FROM unit_rooms WHERE unitId = :unitId ORDER BY id")
    abstract suspend fun getUnitRooms(unitId: Long): List<UnitRoomEntity>

    @Query("SELECT * FROM unit_fcus WHERE unitId = :unitId ORDER BY id")
    abstract suspend fun getUnitFcus(unitId: Long): List<UnitFcuEntity>

    @Transaction
    open suspend fun createUnitConfiguration(
        locationId: Long,
        unitType: String,
        rooms: List<UnitRoomInput>,
        createdAt: Long
    ): Long {
        val location = checkNotNull(getLocation(locationId)) { "Target location does not exist" }
        val normalizedUnitType = unitType.trim()
        require(normalizedUnitType.isNotEmpty()) { "Unit type cannot be blank" }
        require(location.type in setOf(LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)) {
            "Target location must be a residential unit"
        }
        require(getUnitConfiguration(locationId) == null) { "This location already has a unit configuration" }
        require(rooms.map(UnitRoomInput::roomKey).distinct().size == rooms.size) { "Room keys must be unique" }
        require(rooms.all { it.roomKey.isNotBlank() && it.displayName.isNotBlank() }) { "Room names cannot be blank" }

        val unitId = insertUnitConfiguration(
            UnitConfigurationEntity(locationId = locationId, unitType = normalizedUnitType, createdAt = createdAt)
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


    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertDailyPlanInternal(plan: DailyPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertPlannedAssignmentInternal(assignment: PlannedAssignmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertPlannedWorkerInternal(worker: PlannedAssignmentWorkerEntity): Long

    @Update
    protected abstract suspend fun updateDailyPlanInternal(plan: DailyPlanEntity)

    @Query("SELECT * FROM daily_plans WHERE projectId = :projectId AND planDate = :planDate AND kind = :kind LIMIT 1")
    abstract suspend fun getDailyPlan(projectId: Long, planDate: String, kind: PlanKind): DailyPlanEntity?

    @Query("SELECT * FROM daily_plans WHERE id = :planId LIMIT 1")
    protected abstract suspend fun getDailyPlanById(planId: Long): DailyPlanEntity?

    @Query("SELECT * FROM planned_assignments WHERE id = :assignmentId LIMIT 1")
    protected abstract suspend fun getPlannedAssignmentById(assignmentId: Long): PlannedAssignmentEntity?

    @Update
    protected abstract suspend fun updatePlannedAssignmentInternal(assignment: PlannedAssignmentEntity)

    @Query("SELECT * FROM planned_assignments WHERE planId = :planId ORDER BY id")
    abstract suspend fun getPlannedAssignments(planId: Long): List<PlannedAssignmentEntity>

    @Query("SELECT * FROM planned_assignment_workers WHERE plannedAssignmentId = :assignmentId ORDER BY id")
    abstract suspend fun getPlannedWorkers(assignmentId: Long): List<PlannedAssignmentWorkerEntity>

    @Query("DELETE FROM planned_assignment_workers WHERE plannedAssignmentId IN (SELECT id FROM planned_assignments WHERE planId = :planId)")
    protected abstract suspend fun deletePlannedWorkersForPlan(planId: Long)

    @Query("DELETE FROM planned_assignments WHERE planId = :planId")
    protected abstract suspend fun deletePlannedAssignmentsForPlan(planId: Long)

    @Transaction
    open suspend fun saveDailyPlanSnapshot(
        projectId: Long,
        planDate: String,
        kind: PlanKind,
        assignments: List<PlannedAssignmentDraft>,
        createdAt: Long
    ): Long {
        com.example.chwtracker.domain.WorkforceRules.validateAttendanceDate(planDate)
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(createdAt)
        require(assignments.isNotEmpty()) { "Add at least one planned work assignment" }
        val allWorkerIds = assignments.flatMap { it.workers.map(PlannedWorkerPosition::workerId) }
        // A plan may contain an unstaffed carry-forward task; the supervisor assigns workers later.
        require(allWorkerIds.distinct().size == allWorkerIds.size) { "A worker can appear only once in a daily plan" }

        assignments.forEach { draft ->
            val location = checkNotNull(getLocation(draft.locationId)) { "A planned location no longer exists" }
            check(location.archivedAt == null && location.type in setOf(LocationType.ZONE, LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)) {
                "Choose an active Part/Zone, Apartment or Townhouse"
            }
            check(getProjectIdForLocation(location.id) == projectId) { "A daily plan cannot contain locations from another project" }
            val stages = if (draft.workType == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES else WorkTrackingRepository.FCU_STAGES
            require(draft.stageKey in stages) { "A planned stage does not match its work type" }
            if (draft.workItemId != null) {
                val scope = checkNotNull(getWorkItemById(draft.workItemId)) { "A planned FCU/Pipe work scope no longer exists" }
                val scopeLocationId = scope.serviceEquipmentId?.let { getServiceEquipmentById(it)?.zoneLocationId } ?: scope.locationId
                check(scopeLocationId == draft.locationId && scope.workType == draft.workType) { "The selected work scope does not belong to this planned location and work type" }
                check(findWorkStage(scope.id, draft.stageKey)?.status in listOf(ExecutionStatus.IN_PROGRESS, ExecutionStatus.ON_HOLD)) { "Only an unfinished work stage can be carried forward" }
            }
            if (draft.workType == WorkType.FCU) {
                val hasFcu = when (location.type) {
                    LocationType.ZONE -> getServiceEquipmentForZone(location.id).any { it.equipmentType == ServiceEquipmentType.FCU }
                    LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE ->
                        getUnitConfiguration(location.id)?.let { getUnitFcus(it.id).isNotEmpty() } == true
                    else -> false
                }
                check(hasFcu) { "The selected location has no configured FCU work scopes" }
            }
            draft.workers.forEach { position ->
                val worker = checkNotNull(getWorkerById(position.workerId)) { "A planned worker no longer exists" }
                check(worker.archivedAt == null) { "Archived workers cannot be included in a plan" }
                if (kind == PlanKind.ACTUAL) {
                    val attendance = checkNotNull(getAttendanceForProject(worker.id, planDate, projectId)) {
                        "Record attendance for every worker before saving the actual plan"
                    }
                    if (position.isVacantPosition) {
                        check(attendance.status == AttendanceStatus.ABSENT) { "Only an absent worker can occupy a vacant planned position" }
                    } else {
                        check(attendance.status == AttendanceStatus.PRESENT) { "Only present workers can receive actual assignments" }
                    }
                } else {
                    require(!position.isVacantPosition) { "Original plans cannot contain vacant positions" }
                }
            }
        }

        val existing = getDailyPlan(projectId, planDate, kind)
        val planId = if (existing == null) {
            insertDailyPlanInternal(DailyPlanEntity(planDate = planDate, kind = kind, createdAt = createdAt, projectId = projectId))
        } else {
            check(existing.finalizedAt == null) { "This plan has been finalized and is read-only" }
            check(getPlannedAssignments(existing.id).none { it.workGroupId != null }) {
                "A plan task has already started; its execution snapshot cannot be rewritten"
            }
            deletePlannedWorkersForPlan(existing.id)
            deletePlannedAssignmentsForPlan(existing.id)
            updateDailyPlanInternal(existing.copy(createdAt = createdAt))
            existing.id
        }
        assignments.forEach { draft ->
            val assignmentId = insertPlannedAssignmentInternal(PlannedAssignmentEntity(
                planId = planId, locationId = draft.locationId, workType = draft.workType,
                stageKey = draft.stageKey, createdAt = createdAt, workItemId = draft.workItemId
            ))
            draft.workers.forEach { position ->
                insertPlannedWorkerInternal(PlannedAssignmentWorkerEntity(
                    plannedAssignmentId = assignmentId,
                    workerId = position.workerId,
                    isVacantPosition = position.isVacantPosition
                ))
            }
        }
        insertActivityEvent(ActivityEventEntity(
            eventType = if (kind == PlanKind.ORIGINAL) "ORIGINAL_DAILY_PLAN_SAVED" else "ACTUAL_DAILY_PLAN_SAVED",
            occurredAt = createdAt, relatedType = "DAILY_PLAN", relatedId = planId,
            afterJson = JSONObject().put("date", planDate).put("kind", kind.name)
                .put("assignmentCount", assignments.size).put("workerPositionCount", allWorkerIds.size).toString()
        ))
        return planId
    }


    @Transaction
    open suspend fun startPlannedAssignment(assignmentId: Long, groupName: String, startedAt: Long): Long {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(startedAt)
        val assignment = checkNotNull(getPlannedAssignmentById(assignmentId)) { "Planned task does not exist" }
        val plan = checkNotNull(getDailyPlanById(assignment.planId)) { "Daily plan does not exist" }
        check(plan.kind == PlanKind.ACTUAL && plan.finalizedAt != null) {
            "Finalize the actual execution plan before starting planned tasks"
        }
        check(startedAt >= checkNotNull(plan.finalizedAt)) { "Task start time cannot precede plan finalization" }
        check(assignment.workGroupId == null) { "This planned task has already been started" }
        val positions = getPlannedWorkers(assignment.id)
        val workerIds = positions.filterNot { it.isVacantPosition }.map { it.workerId }
        check(workerIds.isNotEmpty()) { "This task has no present workers; assign a replacement before starting" }
        val cleanName = com.example.chwtracker.domain.WorkforceRules.validateTeamName(groupName)
        val groupId = createAndAssignWorkGroup(
            name = cleanName,
            workerIds = workerIds,
            locationId = assignment.locationId,
            workType = assignment.workType,
            stageKey = assignment.stageKey,
            workDate = plan.planDate,
            startedAt = startedAt,
            workItemId = assignment.workItemId
        )
        updatePlannedAssignmentInternal(assignment.copy(workGroupId = groupId))
        insertActivityEvent(ActivityEventEntity(
            eventType = "PLANNED_TASK_STARTED",
            occurredAt = startedAt,
            relatedType = "PLANNED_ASSIGNMENT",
            relatedId = assignment.id,
            locationId = assignment.locationId,
            afterJson = JSONObject().put("planDate", plan.planDate)
                .put("workGroupId", groupId).put("workerIds", workerIds).put("workItemId", assignment.workItemId).toString()
        ))
        return groupId
    }

    @Transaction
    open suspend fun finalizeDailyPlan(projectId: Long, planDate: String, kind: PlanKind, finalizedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateAttendanceDate(planDate)
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(finalizedAt)
        val plan = checkNotNull(getDailyPlan(projectId, planDate, kind)) { "No plan exists for this date in the selected project" }
        check(plan.finalizedAt == null) { "This plan is already finalized" }
        check(finalizedAt >= plan.createdAt) { "Finalization time cannot precede plan creation" }
        updateDailyPlanInternal(plan.copy(finalizedAt = finalizedAt))
        insertActivityEvent(ActivityEventEntity(
            eventType = "DAILY_PLAN_FINALIZED", occurredAt = finalizedAt,
            relatedType = "DAILY_PLAN", relatedId = plan.id,
            afterJson = JSONObject().put("date", planDate).put("kind", kind.name).toString()
        ))
    }

    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertWorker(worker: WorkerEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertTeam(team: TeamEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) protected abstract suspend fun insertMembershipInternal(membership: TeamMembershipEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) protected abstract suspend fun insertAssignmentInternal(assignment: WorkerAssignmentEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) abstract suspend fun insertActivityEvent(event: ActivityEventEntity): Long
    @Query("SELECT * FROM workers WHERE archivedAt IS NULL ORDER BY fullName COLLATE NOCASE") abstract suspend fun getActiveWorkers(): List<WorkerEntity>
    @Query("SELECT * FROM workers ORDER BY fullName COLLATE NOCASE") abstract suspend fun getAllWorkersForReport(): List<WorkerEntity>

    @Query("""
        SELECT DISTINCT w.* FROM workers w
        LEFT JOIN team_memberships tm ON tm.workerId = w.id
        LEFT JOIN teams t ON t.id = tm.teamId
        LEFT JOIN worker_assignments wa ON wa.workerId = w.id
        LEFT JOIN locations l ON l.id = wa.locationId
        LEFT JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE t.projectId = :projectId OR sa.projectId = :projectId
        ORDER BY w.fullName COLLATE NOCASE
    """)
    abstract suspend fun getAllWorkersForProjectReport(projectId: Long): List<WorkerEntity>
    @Query("""
        SELECT tm.id AS membershipId, tm.workerId AS workerId,
               w.fullName AS workerName, w.workerCode AS workerCode,
               tm.teamId AS teamId, t.name AS teamName, tm.startedAt AS startedAt, tm.endedAt AS endedAt,
               (
                   SELECT oldTeam.name
                   FROM team_memberships previous
                   INNER JOIN teams oldTeam ON oldTeam.id = previous.teamId
                   WHERE previous.workerId = tm.workerId
                     AND previous.endedAt IS NOT NULL
                     AND previous.endedAt <= tm.startedAt
                     AND previous.id != tm.id
                   ORDER BY previous.startedAt DESC, previous.id DESC
                   LIMIT 1
               ) AS previousTeamName
        FROM team_memberships tm
        INNER JOIN workers w ON w.id = tm.workerId
        INNER JOIN teams t ON t.id = tm.teamId
        ORDER BY tm.startedAt DESC, tm.id DESC
        LIMIT :limit
    """)
    abstract suspend fun getTeamMovementHistory(limit: Int = 30): List<TeamMovementHistoryRow>

    @Query("""
        SELECT wa.id AS assignmentId, wa.workerId AS workerId,
               w.fullName AS workerName, w.workerCode AS workerCode,
               l.displayName AS locationName, wa.workType AS workType,
               wa.stageKey AS stageKey, wa.startedAt AS startedAt, wa.endedAt AS endedAt,
               (
                   SELECT oldLocation.displayName
                   FROM worker_assignments previous
                   INNER JOIN locations oldLocation ON oldLocation.id = previous.locationId
                   WHERE previous.workerId = wa.workerId
                     AND previous.endedAt IS NOT NULL
                     AND previous.endedAt <= wa.startedAt
                     AND previous.id != wa.id
                   ORDER BY previous.startedAt DESC, previous.id DESC
                   LIMIT 1
               ) AS previousLocationName,
               (
                   SELECT previous.workType
                   FROM worker_assignments previous
                   WHERE previous.workerId = wa.workerId
                     AND previous.endedAt IS NOT NULL
                     AND previous.endedAt <= wa.startedAt
                     AND previous.id != wa.id
                   ORDER BY previous.startedAt DESC, previous.id DESC
                   LIMIT 1
               ) AS previousWorkType,
               (
                   SELECT previous.stageKey
                   FROM worker_assignments previous
                   WHERE previous.workerId = wa.workerId
                     AND previous.endedAt IS NOT NULL
                     AND previous.endedAt <= wa.startedAt
                     AND previous.id != wa.id
                   ORDER BY previous.startedAt DESC, previous.id DESC
                   LIMIT 1
               ) AS previousStageKey,
               wg.name AS groupName
        FROM worker_assignments wa
        INNER JOIN workers w ON w.id = wa.workerId
        INNER JOIN locations l ON l.id = wa.locationId
        LEFT JOIN work_groups wg ON wg.id = wa.workGroupId
        ORDER BY wa.startedAt DESC, wa.id DESC
        LIMIT :limit
    """)
    abstract suspend fun getAssignmentMovementHistory(limit: Int = 30): List<AssignmentMovementHistoryRow>

    @Query("SELECT * FROM worker_assignments WHERE workerId = :workerId AND endedAt IS NULL LIMIT 1") abstract suspend fun getActiveAssignment(workerId: Long): WorkerAssignmentEntity?
    @Query("SELECT * FROM worker_assignments WHERE workerId = :workerId ORDER BY startedAt DESC, id DESC LIMIT 1") abstract suspend fun getLatestAssignment(workerId: Long): WorkerAssignmentEntity?

    @Query("""
        SELECT wa.* FROM worker_assignments wa
        INNER JOIN locations l ON l.id = wa.locationId
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE wa.workerId = :workerId AND sa.projectId = :projectId
        ORDER BY wa.startedAt DESC, wa.id DESC LIMIT 1
    """)
    abstract suspend fun getLatestAssignmentForProject(workerId: Long, projectId: Long): WorkerAssignmentEntity?
    @Query("SELECT * FROM team_memberships WHERE workerId = :workerId AND endedAt IS NULL LIMIT 1") abstract suspend fun getPrimaryMembership(workerId: Long): TeamMembershipEntity?
    @Query("SELECT * FROM team_memberships WHERE workerId = :workerId ORDER BY startedAt DESC, id DESC LIMIT 1") abstract suspend fun getLatestMembership(workerId: Long): TeamMembershipEntity?
    @Query("UPDATE worker_assignments SET endedAt = :endedAt WHERE id = :assignmentId AND endedAt IS NULL") abstract suspend fun closeAssignment(assignmentId: Long, endedAt: Long): Int
    @Query("UPDATE team_memberships SET endedAt = :endedAt WHERE id = :membershipId AND endedAt IS NULL") abstract suspend fun closeMembership(membershipId: Long, endedAt: Long): Int
    @Transaction
    open suspend fun transferWorker(workerId: Long, newAssignment: WorkerAssignmentEntity, transferredAt: Long): Long {
        require(newAssignment.workerId == workerId) { "Assignment worker does not match transfer worker" }
        require(newAssignment.startedAt == transferredAt) { "Transfer timestamp must match new assignment start" }
        require(transferredAt >= 0) { "Transfer time cannot be negative" }
        val projectId = checkNotNull(getProjectIdForLocation(newAssignment.locationId)) { "Target assignment location is not linked to a project" }
        val previous = getActiveAssignmentForProject(workerId, projectId)
        if (previous != null) {
            AssignmentTimelineRules.requireValidTransfer(previous.startedAt, transferredAt)
            check(closeAssignment(previous.id, transferredAt) == 1) { "Previous assignment changed during transfer" }
        } else {
            val latest = getLatestAssignmentForProject(workerId, projectId)
            check(latest == null || latest.endedAt != null) { "Worker has an open assignment that cannot be transferred safely in this project" }
            AssignmentTimelineRules.requireValidNewStart(transferredAt, latest?.endedAt)
        }
        return insertAssignmentInternal(newAssignment)
    }
    @Transaction
    open suspend fun startAssignment(assignment: WorkerAssignmentEntity): Long {
        require(assignment.endedAt == null) { "A new assignment must be active" }
        val projectId = checkNotNull(getProjectIdForLocation(assignment.locationId)) { "Assignment location is not linked to a project" }
        check(getActiveAssignmentForProject(assignment.workerId, projectId) == null) { "Worker already has an active assignment in this project; use transferWorker" }
        val latest = getLatestAssignmentForProject(assignment.workerId, projectId)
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

    @Transaction
    open suspend fun moveWorkerToTeamWithEvent(workerId: Long, newTeamId: Long, movedAt: Long): Long {
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Archived workers cannot change teams" }
        val target = checkNotNull(getActiveTeamById(newTeamId)) { "Select an active team" }
        val previous = getPrimaryMembership(workerId)
        check(previous?.teamId != newTeamId) { "Worker is already in this primary team" }
        val id = moveWorkerToTeam(workerId, newTeamId, movedAt)
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_TEAM_CHANGED", occurredAt = movedAt, relatedType = "WORKER",
            relatedId = workerId, workerId = workerId, teamId = newTeamId,
            beforeJson = previous?.let { JSONObject().put("teamId", it.teamId).toString() },
            afterJson = JSONObject().put("teamId", target.id).put("teamName", target.name).toString()
        ))
        return id
    }

    @Transaction
    open suspend fun updateWorkerProfile(workerId: Long, fullName: String, jobTitle: WorkerJobTitle, updatedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(updatedAt)
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Archived workers cannot be edited" }
        val cleanName = com.example.chwtracker.domain.WorkforceRules.validateWorkerName(fullName)
        updateWorkerInternal(worker.copy(fullName = cleanName, jobTitle = jobTitle))
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_PROFILE_UPDATED", occurredAt = updatedAt, relatedType = "WORKER",
            relatedId = workerId, workerId = workerId,
            beforeJson = JSONObject().put("fullName", worker.fullName).put("jobTitle", worker.jobTitle.name).toString(),
            afterJson = JSONObject().put("fullName", cleanName).put("jobTitle", jobTitle.name).toString()
        ))
    }

    @Transaction
    open suspend fun renameTeam(teamId: Long, name: String, updatedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(updatedAt)
        val team = checkNotNull(getActiveTeamById(teamId)) { "Team does not exist or is archived" }
        val cleanName = com.example.chwtracker.domain.WorkforceRules.validateTeamName(name)
        check(!activeTeamNameExists(cleanName, teamId)) { "Another active team already uses this name" }
        updateTeamInternal(team.copy(name = cleanName))
        insertActivityEvent(ActivityEventEntity(
            eventType = "TEAM_RENAMED", occurredAt = updatedAt, relatedType = "TEAM", relatedId = teamId,
            beforeJson = JSONObject().put("name", team.name).toString(),
            afterJson = JSONObject().put("name", cleanName).toString()
        ))
    }

    @Transaction
    open suspend fun archiveTeam(teamId: Long, archivedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(archivedAt)
        val team = checkNotNull(getActiveTeamById(teamId)) { "Team does not exist or is already archived" }
        check(countActiveTeamMembers(teamId) == 0) { "Move all workers to another team before archiving this team" }
        updateTeamInternal(team.copy(archivedAt = archivedAt))
        insertActivityEvent(ActivityEventEntity(
            eventType = "TEAM_ARCHIVED", occurredAt = archivedAt, relatedType = "TEAM", relatedId = teamId,
            beforeJson = JSONObject().put("name", team.name).toString()
        ))
    }

    @Transaction
    open suspend fun archiveWorker(workerId: Long, archivedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(archivedAt)
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Worker is already archived" }
        check(getActiveAssignment(workerId) == null) { "Transfer or close the worker's active assignment before archiving" }
        check(getActiveWorkGroupMembership(workerId) == null) { "Remove the worker from the active work group before archiving" }
        val membership = getPrimaryMembership(workerId)
        if (membership != null) {
            check(closeMembership(membership.id, archivedAt) == 1) { "Primary team membership changed" }
        }
        updateWorkerInternal(worker.copy(archivedAt = archivedAt))
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_ARCHIVED", occurredAt = archivedAt, relatedType = "WORKER",
            relatedId = workerId, workerId = workerId, teamId = membership?.teamId,
            beforeJson = JSONObject().put("fullName", worker.fullName).put("workerCode", worker.workerCode).toString()
        ))
    }

    // Workforce master data and immutable operational history.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertWorkGroupInternal(group: WorkGroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertWorkGroupMemberInternal(member: WorkGroupMemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertAttendanceInternal(attendance: AttendanceEntity): Long

    @Update
    protected abstract suspend fun updateAttendanceInternal(attendance: AttendanceEntity)

    @Update
    protected abstract suspend fun updateWorkerInternal(worker: WorkerEntity)

    @Update
    protected abstract suspend fun updateTeamInternal(team: TeamEntity)

    @Query("SELECT * FROM workers WHERE id = :workerId LIMIT 1")
    abstract suspend fun getWorkerById(workerId: Long): WorkerEntity?

    @Query("SELECT * FROM locations WHERE archivedAt IS NULL AND type IN ('ZONE', 'UNIT', 'APARTMENT', 'TOWNHOUSE') ORDER BY displayName COLLATE NOCASE, code COLLATE NOCASE")
    abstract suspend fun getAssignableLocations(): List<LocationEntity>

    @Query("SELECT * FROM teams WHERE id = :teamId AND archivedAt IS NULL LIMIT 1")
    abstract suspend fun getActiveTeamById(teamId: Long): TeamEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM teams WHERE archivedAt IS NULL AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND id != :exceptId)")
    protected abstract suspend fun activeTeamNameExists(name: String, exceptId: Long): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM teams WHERE projectId = :projectId AND archivedAt IS NULL AND LOWER(TRIM(name)) = LOWER(TRIM(:name)) AND id != :exceptId)")
    protected abstract suspend fun activeTeamNameExistsInProject(projectId: Long, name: String, exceptId: Long): Boolean

    @Query("SELECT * FROM teams WHERE archivedAt IS NULL ORDER BY name COLLATE NOCASE")
    abstract suspend fun getActiveTeams(): List<TeamEntity>

    @Query("SELECT * FROM teams ORDER BY name COLLATE NOCASE")
    abstract suspend fun getAllTeamsForReport(): List<TeamEntity>

    @Query("SELECT * FROM teams WHERE projectId = :projectId ORDER BY name COLLATE NOCASE")
    abstract suspend fun getAllTeamsForProjectReport(projectId: Long): List<TeamEntity>

    @Query("SELECT * FROM team_memberships WHERE teamId = :teamId AND endedAt IS NULL ORDER BY startedAt")
    abstract suspend fun getActiveTeamMembers(teamId: Long): List<TeamMembershipEntity>

    @Query("SELECT * FROM attendance WHERE workerId = :workerId AND workDate = :workDate LIMIT 1")
    abstract suspend fun getAttendance(workerId: Long, workDate: String): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE workDate = :workDate ORDER BY workerId")
    abstract suspend fun getAttendanceForDate(workDate: String): List<AttendanceEntity>

    @Query("SELECT * FROM work_groups WHERE endedAt IS NULL ORDER BY createdAt DESC")
    abstract suspend fun getActiveWorkGroups(): List<WorkGroupEntity>

    @Query("SELECT * FROM work_group_members WHERE workGroupId = :groupId AND endedAt IS NULL ORDER BY startedAt")
    abstract suspend fun getActiveWorkGroupMembers(groupId: Long): List<WorkGroupMemberEntity>

    @Query("SELECT * FROM work_group_members WHERE workerId = :workerId AND endedAt IS NULL LIMIT 1")
    abstract suspend fun getActiveWorkGroupMembership(workerId: Long): WorkGroupMemberEntity?

    @Query("SELECT * FROM worker_assignments WHERE workGroupId = :groupId AND endedAt IS NULL ORDER BY workerId")
    abstract suspend fun getActiveAssignmentsForGroup(groupId: Long): List<WorkerAssignmentEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM workers WHERE workerCode = :workerCode)")
    protected abstract suspend fun workerCodeExists(workerCode: String): Boolean

    @Query("SELECT COUNT(*) FROM team_memberships WHERE teamId = :teamId AND endedAt IS NULL")
    protected abstract suspend fun countActiveTeamMembers(teamId: Long): Int

    @Query("UPDATE work_group_members SET endedAt = :endedAt WHERE id = :memberId AND endedAt IS NULL")
    protected abstract suspend fun closeWorkGroupMember(memberId: Long, endedAt: Long): Int

    @Query("UPDATE work_groups SET endedAt = :endedAt WHERE id = :groupId AND endedAt IS NULL")
    protected abstract suspend fun closeWorkGroup(groupId: Long, endedAt: Long): Int

    @Transaction
    open suspend fun createTeam(name: String, createdAt: Long): Long {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(createdAt)
        val cleanName = com.example.chwtracker.domain.WorkforceRules.validateTeamName(name)
        check(!activeTeamNameExists(cleanName, -1L)) { "An active team already uses this name" }
        val id = insertTeam(TeamEntity(name = cleanName, createdAt = createdAt))
        insertActivityEvent(ActivityEventEntity(
            eventType = "TEAM_CREATED", occurredAt = createdAt, relatedType = "TEAM",
            relatedId = id, afterJson = JSONObject().put("name", cleanName).toString()
        ))
        return id
    }

    @Transaction
    open suspend fun createWorkerWithPrimaryTeam(worker: WorkerEntity, teamId: Long): Long {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(worker.createdAt)
        val code = com.example.chwtracker.domain.WorkforceRules.normalizeWorkerCode(worker.workerCode)
        val name = com.example.chwtracker.domain.WorkforceRules.validateWorkerName(worker.fullName)
        require(worker.archivedAt == null) { "A new worker cannot be archived" }
        check(getActiveTeamById(teamId) != null) { "Select an active primary team" }
        check(!workerCodeExists(code)) { "Worker ID already exists" }
        val workerId = insertWorker(worker.copy(workerCode = code, fullName = name))
        insertMembershipInternal(TeamMembershipEntity(workerId = workerId, teamId = teamId, startedAt = worker.createdAt))
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_CREATED", occurredAt = worker.createdAt, relatedType = "WORKER",
            relatedId = workerId, workerId = workerId, teamId = teamId,
            afterJson = JSONObject().put("workerCode", code).put("fullName", name)
                .put("jobTitle", worker.jobTitle.name).toString()
        ))
        return workerId
    }

    @Transaction
    open suspend fun changeWorkerPrimaryTeam(workerId: Long, newTeamId: Long, changedAt: Long): Long {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(changedAt)
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Archived workers cannot be moved" }
        val team = checkNotNull(getActiveTeamById(newTeamId)) { "Target team is unavailable" }
        val old = getPrimaryMembership(workerId)
        check(old?.teamId != newTeamId) { "Worker already belongs to this primary team" }
        val oldTeamId = old?.teamId
        val membershipId = moveWorkerToTeam(workerId, newTeamId, changedAt)
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_PRIMARY_TEAM_CHANGED", occurredAt = changedAt,
            relatedType = "WORKER", relatedId = workerId, workerId = workerId, teamId = newTeamId,
            beforeJson = JSONObject().put("teamId", oldTeamId).toString(),
            afterJson = JSONObject().put("teamId", team.id).toString()
        ))
        return membershipId
    }

    @Transaction
    open suspend fun removeWorkerFromPrimaryTeam(workerId: Long, removedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(removedAt)
        val current = checkNotNull(getPrimaryMembership(workerId)) { "Worker has no active primary team" }
        check(removedAt >= current.startedAt) { "Removal time cannot precede team membership" }
        check(closeMembership(current.id, removedAt) == 1) { "Primary team membership changed" }
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_REMOVED_FROM_TEAM", occurredAt = removedAt,
            relatedType = "WORKER", relatedId = workerId, workerId = workerId, teamId = current.teamId,
            beforeJson = JSONObject().put("teamId", current.teamId).toString()
        ))
    }

    @Transaction
    open suspend fun recordAttendance(workerId: Long, workDate: String, status: AttendanceStatus, recordedAt: Long, note: String? = null): Long {
        com.example.chwtracker.domain.WorkforceRules.validateAttendanceDate(workDate)
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(recordedAt)
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Archived workers cannot receive attendance" }
        if (status == AttendanceStatus.ABSENT) {
            check(getActiveAssignment(workerId) == null) {
                "End or transfer the worker's active assignment before marking them Absent"
            }
        }
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val existing = getAttendance(workerId, workDate)
        val id = if (existing == null) {
            insertAttendanceInternal(AttendanceEntity(
                workerId = workerId, workDate = workDate, status = status,
                recordedAt = recordedAt, note = cleanNote
            ))
        } else {
            updateAttendanceInternal(existing.copy(status = status, recordedAt = recordedAt, note = cleanNote))
            existing.id
        }
        insertActivityEvent(ActivityEventEntity(
            eventType = "ATTENDANCE_RECORDED", occurredAt = recordedAt,
            relatedType = "WORKER", relatedId = workerId, workerId = workerId,
            beforeJson = existing?.let { JSONObject().put("status", it.status.name).toString() },
            afterJson = JSONObject().put("date", workDate).put("status", status.name).toString(),
            note = cleanNote
        ))
        return id
    }

    /**
     * Creates a temporary group and starts its workers on one location/stage atomically.
     * Each worker must be present, active and free of another active assignment.
     */
    @Transaction
    open suspend fun createAndAssignWorkGroup(
        name: String,
        workerIds: List<Long>,
        locationId: Long,
        workType: WorkType,
        stageKey: String,
        workDate: String,
        startedAt: Long,
        workItemId: Long? = null
    ): Long {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(startedAt)
        com.example.chwtracker.domain.WorkforceRules.validateAttendanceDate(workDate)
        com.example.chwtracker.domain.WorkforceRules.requireGroupMembersNotEmpty(workerIds)
        val cleanName = com.example.chwtracker.domain.WorkforceRules.validateTeamName(name)
        require(stageKey.isNotBlank() && stageKey.length <= 120) { "A valid work stage is required" }
        val targetLocation = checkNotNull(getLocation(locationId)) { "Work location does not exist" }
        check(targetLocation.archivedAt == null && targetLocation.type in setOf(LocationType.ZONE, LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)) {
            "Assignments must target an active Part/Zone, Apartment or Townhouse"
        }
        val allowedStages = if (workType == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES else WorkTrackingRepository.FCU_STAGES
        require(stageKey.trim() in allowedStages) { "Selected stage does not belong to the chosen work type" }
        if (workItemId != null) {
            val scope = checkNotNull(getWorkItemById(workItemId)) { "Selected work scope does not exist" }
            val scopeLocationId = scope.serviceEquipmentId?.let { getServiceEquipmentById(it)?.zoneLocationId } ?: scope.locationId
            check(scopeLocationId == locationId && scope.workType == workType) { "Selected work scope does not belong to this location and work type" }
            check(findWorkStage(workItemId, stageKey.trim())?.status in listOf(ExecutionStatus.IN_PROGRESS, ExecutionStatus.ON_HOLD)) { "The selected unfinished work stage is no longer available to carry forward" }
        }
        val projectId = checkNotNull(getProjectIdForLocation(locationId)) { "Work location is not attached to a project" }
        if (workType == WorkType.FCU) {
            val hasConfiguredFcu = when (targetLocation.type) {
                LocationType.ZONE -> getServiceEquipmentForZone(locationId).any { it.equipmentType == ServiceEquipmentType.FCU }
                LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE -> getUnitConfiguration(locationId)?.let { getUnitFcus(it.id).isNotEmpty() } == true
                else -> false
            }
            check(hasConfiguredFcu) { "This location has no configured FCU work scopes" }
        }
        workerIds.forEach { id ->
            val worker = checkNotNull(getWorkerById(id)) { "Worker $id does not exist" }
            check(worker.archivedAt == null) { "Archived workers cannot be assigned" }
            check(getAttendanceForProject(id, workDate, projectId)?.status == AttendanceStatus.PRESENT) {
                "Only workers marked Present in this project can receive an active assignment"
            }
            check(getActiveAssignmentForProject(id, projectId) == null) { "Worker ${worker.fullName} already has an active assignment in this project" }
            val latest = getLatestAssignmentForProject(id, projectId)
            com.example.chwtracker.domain.AssignmentTimelineRules.requireValidNewStart(startedAt, latest?.endedAt)
        }
        val groupId = insertWorkGroupInternal(WorkGroupEntity(name = cleanName, createdAt = startedAt, projectId = projectId))
        workerIds.forEach { id ->
            insertWorkGroupMemberInternal(WorkGroupMemberEntity(workGroupId = groupId, workerId = id, startedAt = startedAt))
            insertAssignmentInternal(WorkerAssignmentEntity(
                workerId = id, workGroupId = groupId, locationId = locationId,
                workType = workType, stageKey = stageKey.trim(), startedAt = startedAt, workItemId = workItemId
            ))
        }
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORK_GROUP_ASSIGNED", occurredAt = startedAt,
            relatedType = "WORK_GROUP", relatedId = groupId, locationId = locationId,
            afterJson = JSONObject().put("name", cleanName).put("workerIds", workerIds)
                .put("workType", workType.name).put("stageKey", stageKey.trim())
                .put("workItemId", workItemId).toString()
        ))
        return groupId
    }

    /** Transfers one worker immediately; the old assignment is closed, never completed. */
    @Transaction
    open suspend fun transferWorkerWithEvent(workerId: Long, newAssignment: WorkerAssignmentEntity, transferredAt: Long): Long {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(transferredAt)
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Archived workers cannot be assigned" }
        require(newAssignment.workerId == workerId && newAssignment.startedAt == transferredAt) {
            "Transfer assignment must match the worker and transfer timestamp"
        }
        val targetLocation = checkNotNull(getLocation(newAssignment.locationId)) { "Target work location does not exist" }
        check(targetLocation.archivedAt == null && targetLocation.type in setOf(LocationType.ZONE, LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)) {
            "Choose an active Part/Zone, Apartment or Townhouse"
        }
        val allowedStages = if (newAssignment.workType == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES else WorkTrackingRepository.FCU_STAGES
        require(newAssignment.stageKey in allowedStages) { "Target stage does not belong to the selected work type" }
        check(getAttendance(workerId, java.time.LocalDate.now().toString())?.status == AttendanceStatus.PRESENT) {
            "Only a worker marked Present today can be transferred to an active assignment"
        }
        if (newAssignment.workItemId != null) {
            val scope = checkNotNull(getWorkItemById(newAssignment.workItemId)) { "Target work scope does not exist" }
            val scopeLocationId = scope.serviceEquipmentId?.let { getServiceEquipmentById(it)?.zoneLocationId } ?: scope.locationId
            check(scopeLocationId == newAssignment.locationId && scope.workType == newAssignment.workType) { "Target work scope does not match the assignment" }
            check(findWorkStage(scope.id, newAssignment.stageKey)?.status in listOf(ExecutionStatus.IN_PROGRESS, ExecutionStatus.ON_HOLD)) { "Target work stage is no longer unfinished" }
        }
        val targetGroupId = newAssignment.workGroupId
        if (targetGroupId != null) {
            check(getActiveWorkGroups().any { it.id == targetGroupId }) { "Target work group is not active" }
            val groupAssignments = getActiveAssignmentsForGroup(targetGroupId)
            check(groupAssignments.isNotEmpty()) { "Target work group has no active task" }
            check(groupAssignments.all {
                it.locationId == newAssignment.locationId &&
                    it.workType == newAssignment.workType &&
                    it.stageKey == newAssignment.stageKey &&
                    it.workItemId == newAssignment.workItemId
            }) { "Target assignment must match the active work group's location, stage and exact Pipe/FCU scope" }
        }
        val old = getActiveAssignment(workerId)
        val oldGroupMember = getActiveWorkGroupMembership(workerId)
        check(oldGroupMember == null || old?.workGroupId == oldGroupMember.workGroupId) {
            "Worker has an inconsistent active group membership; transfer was stopped"
        }
        check(targetGroupId == null || targetGroupId != oldGroupMember?.workGroupId) {
            "Choose a different work group for the transfer"
        }
        val newId = transferWorker(workerId, newAssignment, transferredAt)
        if (oldGroupMember != null) {
            check(closeWorkGroupMember(oldGroupMember.id, transferredAt) == 1) { "Previous group membership changed" }
            if (getActiveWorkGroupMembers(oldGroupMember.workGroupId).isEmpty()) {
                closeTemporaryWorkGroup(oldGroupMember.workGroupId, transferredAt)
            }
        }
        if (targetGroupId != null) {
            insertWorkGroupMemberInternal(WorkGroupMemberEntity(
                workGroupId = targetGroupId, workerId = workerId, startedAt = transferredAt
            ))
        }
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKER_ASSIGNMENT_TRANSFERRED", occurredAt = transferredAt,
            relatedType = "WORKER", relatedId = workerId, workerId = workerId,
            locationId = newAssignment.locationId,
            beforeJson = old?.let { JSONObject().put("locationId", it.locationId)
                .put("workType", it.workType.name).put("stageKey", it.stageKey)
                .put("workItemId", it.workItemId).toString() },
            afterJson = JSONObject().put("locationId", newAssignment.locationId)
                .put("workType", newAssignment.workType.name).put("stageKey", newAssignment.stageKey)
                .put("workItemId", newAssignment.workItemId).toString(),
            note = "Previous task remains incomplete unless separately confirmed"
        ))
        return newId
    }

    @Query("""
        SELECT
            (SELECT COUNT(*) FROM workers WHERE archivedAt IS NULL) AS totalWorkers,
            (SELECT COUNT(*) FROM worker_assignments WHERE endedAt IS NULL) AS assignedWorkers,
            (SELECT COUNT(*) FROM work_groups WHERE endedAt IS NULL) AS activeWorkGroups,
            (SELECT COUNT(*) FROM teams WHERE archivedAt IS NULL) AS activeTeams,
            (SELECT COUNT(*) FROM locations WHERE archivedAt IS NULL AND type IN ('UNIT', 'APARTMENT', 'TOWNHOUSE')) AS totalUnits,
            (SELECT COUNT(*) FROM location_controls lc INNER JOIN locations l ON l.id = lc.locationId
                WHERE lc.isReady = 1 AND l.archivedAt IS NULL) AS readyLocations,
            (SELECT COUNT(*) FROM work_stage_executions WHERE status = 'IN_PROGRESS') AS inProgressStages,
            (SELECT COUNT(*) FROM work_stage_executions WHERE status = 'ON_HOLD') AS onHoldStages,
            (SELECT COUNT(*) FROM work_stage_executions WHERE status = 'COMPLETED') AS completedStages,
            (SELECT COUNT(*) FROM attendance WHERE workDate = :workDate AND status = 'PRESENT') AS presentToday,
            (SELECT COUNT(*) FROM attendance WHERE workDate = :workDate AND status = 'ABSENT') AS absentToday,
            (SELECT COUNT(*) FROM action_alerts WHERE resolvedAt IS NULL) AS openAlerts
    """)
    abstract suspend fun getDashboardCounts(workDate: String): DashboardCounts

    @Query("""
        SELECT
            (SELECT COUNT(DISTINCT w.id) FROM workers w
                WHERE w.archivedAt IS NULL AND (
                    EXISTS(SELECT 1 FROM team_memberships tm INNER JOIN teams t ON t.id = tm.teamId WHERE tm.workerId = w.id AND t.projectId = :projectId)
                    OR EXISTS(SELECT 1 FROM worker_assignments wa INNER JOIN locations l ON l.id = wa.locationId INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE wa.workerId = w.id AND sa.projectId = :projectId)
                    OR EXISTS(SELECT 1 FROM attendance a WHERE a.workerId = w.id AND a.projectId = :projectId)
                )) AS totalWorkers,
            (SELECT COUNT(*) FROM worker_assignments wa INNER JOIN locations l ON l.id = wa.locationId INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE wa.endedAt IS NULL AND sa.projectId = :projectId) AS assignedWorkers,
            (SELECT COUNT(*) FROM work_groups WHERE projectId = :projectId AND endedAt IS NULL) AS activeWorkGroups,
            (SELECT COUNT(*) FROM teams WHERE projectId = :projectId AND archivedAt IS NULL) AS activeTeams,
            (SELECT COUNT(*) FROM locations l INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE sa.projectId = :projectId AND l.archivedAt IS NULL AND l.type = 'UNIT') AS totalUnits,
            (SELECT COUNT(*) FROM location_controls lc INNER JOIN locations l ON l.id = lc.locationId INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE sa.projectId = :projectId AND lc.isReady = 1 AND l.archivedAt IS NULL) AS readyLocations,
            (SELECT COUNT(*) FROM work_stage_executions wse INNER JOIN work_items wi ON wi.id = wse.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE sa.projectId = :projectId AND wse.status = 'IN_PROGRESS') AS inProgressStages,
            (SELECT COUNT(*) FROM work_stage_executions wse INNER JOIN work_items wi ON wi.id = wse.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE sa.projectId = :projectId AND wse.status = 'ON_HOLD') AS onHoldStages,
            (SELECT COUNT(*) FROM work_stage_executions wse INNER JOIN work_items wi ON wi.id = wse.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE sa.projectId = :projectId AND wse.status = 'COMPLETED') AS completedStages,
            (SELECT COUNT(*) FROM attendance WHERE projectId = :projectId AND workDate = :workDate AND status = 'PRESENT') AS presentToday,
            (SELECT COUNT(*) FROM attendance WHERE projectId = :projectId AND workDate = :workDate AND status = 'ABSENT') AS absentToday,
            (SELECT COUNT(*) FROM action_alerts aa WHERE aa.resolvedAt IS NULL AND (
                (aa.relatedType = 'LOCATION' AND EXISTS(SELECT 1 FROM locations l INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE l.id = aa.relatedId AND sa.projectId = :projectId))
                OR (aa.relatedType = 'WORK_STAGE' AND EXISTS(SELECT 1 FROM work_stage_executions wse INNER JOIN work_items wi ON wi.id = wse.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE wse.id = aa.relatedId AND sa.projectId = :projectId))
                OR (aa.relatedType = 'CONSULTANT_HANDOVER' AND EXISTS(SELECT 1 FROM consultant_handovers ch INNER JOIN work_items wi ON wi.id = ch.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE ch.id = aa.relatedId AND sa.projectId = :projectId))
            )) AS openAlerts
    """)
    abstract suspend fun getDashboardCountsForProject(projectId: Long, workDate: String): DashboardCounts

    @Query("""
        SELECT * FROM action_alerts aa WHERE aa.resolvedAt IS NULL AND (
            (aa.relatedType = 'LOCATION' AND EXISTS(SELECT 1 FROM locations l INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE l.id = aa.relatedId AND sa.projectId = :projectId))
            OR (aa.relatedType = 'WORK_STAGE' AND EXISTS(SELECT 1 FROM work_stage_executions wse INNER JOIN work_items wi ON wi.id = wse.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE wse.id = aa.relatedId AND sa.projectId = :projectId))
            OR (aa.relatedType = 'CONSULTANT_HANDOVER' AND EXISTS(SELECT 1 FROM consultant_handovers ch INNER JOIN work_items wi ON wi.id = ch.workItemId LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE ch.id = aa.relatedId AND sa.projectId = :projectId))
        ) ORDER BY aa.createdAt DESC LIMIT :limit
    """)
    abstract suspend fun getOpenActionAlertsForProject(projectId: Long, limit: Int = 8): List<ActionAlertEntity>

    @Query("""
        SELECT * FROM activity_events e WHERE
            e.relatedType = 'PROJECT' AND e.relatedId = :projectId
            OR EXISTS(SELECT 1 FROM locations l INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE l.id = e.locationId AND sa.projectId = :projectId)
            OR EXISTS(SELECT 1 FROM teams t WHERE t.id = e.teamId AND t.projectId = :projectId)
            OR EXISTS(SELECT 1 FROM worker_assignments wa INNER JOIN locations l ON l.id = wa.locationId INNER JOIN site_areas sa ON sa.id = l.siteAreaId WHERE wa.workerId = e.workerId AND sa.projectId = :projectId)
            OR EXISTS(SELECT 1 FROM attendance a WHERE a.workerId = e.workerId AND a.projectId = :projectId)
        ORDER BY e.occurredAt DESC, e.id DESC LIMIT :limit
    """)
    abstract suspend fun getRecentActivityEventsForProject(projectId: Long, limit: Int = 8): List<ActivityEventEntity>

    @Query("""
        SELECT l.id AS relatedId, l.displayName AS message
        FROM locations l
        INNER JOIN location_controls lc ON lc.locationId = l.id
        WHERE lc.isReady = 1
          AND l.archivedAt IS NULL
          AND l.type IN ('ZONE', 'UNIT', 'APARTMENT', 'TOWNHOUSE')
          AND NOT EXISTS (
              SELECT 1 FROM worker_assignments wa
              WHERE wa.locationId = l.id AND wa.endedAt IS NULL
          )
        ORDER BY lc.executionOrder, l.displayName COLLATE NOCASE
    """)
    abstract suspend fun getReadyLocationsWithoutWorkers(): List<ReadyLocationAlertRow>

    @Query("""
        SELECT wse.id AS relatedId, wse.stageKey AS stageKey, l.displayName AS locationName
        FROM work_stage_executions wse
        INNER JOIN work_items wi ON wi.id = wse.workItemId
        LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
        INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
        WHERE wse.status = 'ON_HOLD' AND l.archivedAt IS NULL
        ORDER BY wse.updatedAt DESC, wse.id DESC
    """)
    abstract suspend fun getOnHoldStageAlertRows(): List<OnHoldStageAlertRow>

    @Query("""
        SELECT ch.id AS relatedId, ch.kind AS handoverKind, ch.status AS handoverStatus,
               wse.stageKey AS stageKey, l.displayName AS locationName
        FROM consultant_handovers ch
        INNER JOIN work_items wi ON wi.id = ch.workItemId
        LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
        INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
        LEFT JOIN work_stage_executions wse ON wse.workItemId = wi.id AND wse.stageKey = CASE ch.kind
            WHEN 'PIPE_SCOPE' THEN 'Pipe Consultant Inspection / Handover'
            WHEN 'FCU_INSTALLATION' THEN 'FCU Installation'
            WHEN 'VALVE_PACKAGE' THEN 'Valve Package Installation'
            WHEN 'FCU_INSULATION' THEN 'FCU Insulation'
        END
        WHERE ch.status IN ('PENDING', 'REJECTED') AND l.archivedAt IS NULL
        ORDER BY COALESCE(ch.decidedAt, ch.submittedAt) DESC, ch.id DESC
    """)
    abstract suspend fun getHandoverAlertRows(): List<HandoverAlertRow>

    @Query("SELECT * FROM action_alerts WHERE resolvedAt IS NULL")
    abstract suspend fun getOpenActionAlertsForSync(): List<ActionAlertEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertActionAlertInternal(alert: ActionAlertEntity): Long

    @Query("UPDATE action_alerts SET resolvedAt = :resolvedAt WHERE id = :alertId AND resolvedAt IS NULL")
    protected abstract suspend fun resolveActionAlertInternal(alertId: Long, resolvedAt: Long): Int

    @Transaction
    open suspend fun syncActionAlerts(syncedAt: Long): Pair<Int, Int> {
        require(syncedAt >= 0) { "Alert sync timestamp cannot be negative" }
        val candidates = mutableListOf<ActionAlertCandidate>()
        getReadyLocationsWithoutWorkers().forEach { row ->
            candidates += ActionAlertCandidate(
                alertType = "READY_LOCATION_WITHOUT_TEAM",
                relatedType = "LOCATION",
                relatedId = row.relatedId,
                message = "${row.message} is marked Ready but has no active assigned workers"
            )
        }
        getOnHoldStageAlertRows().forEach { row ->
            candidates += ActionAlertCandidate(
                alertType = "WORK_STAGE_ON_HOLD",
                relatedType = "WORK_STAGE",
                relatedId = row.relatedId,
                message = "${row.locationName}: ${row.stageKey} is On Hold"
            )
        }
        getHandoverAlertRows().forEach { row ->
            val rejected = row.handoverStatus == "REJECTED"
            candidates += ActionAlertCandidate(
                alertType = if (rejected) "CONSULTANT_HANDOVER_REJECTED" else "CONSULTANT_HANDOVER_PENDING",
                relatedType = "CONSULTANT_HANDOVER",
                relatedId = row.relatedId,
                message = "${row.locationName}: ${row.handoverKind.replace('_', ' ')} handover " +
                    if (rejected) "was rejected and needs rework" else "is awaiting consultant decision"
            )
        }

        val open = getOpenActionAlertsForSync()
        val candidateKeys = candidates.map { "${it.alertType}|${it.relatedType}|${it.relatedId}" }.toSet()
        val openByKey = open.associateBy { "${it.alertType}|${it.relatedType}|${it.relatedId}" }
        var created = 0
        var resolved = 0
        candidates.distinctBy { "${it.alertType}|${it.relatedType}|${it.relatedId}" }.forEach { candidate ->
            val key = "${candidate.alertType}|${candidate.relatedType}|${candidate.relatedId}"
            if (key !in openByKey) {
                val alertId = insertActionAlertInternal(ActionAlertEntity(
                    alertType = candidate.alertType,
                    relatedType = candidate.relatedType,
                    relatedId = candidate.relatedId,
                    message = candidate.message,
                    createdAt = syncedAt
                ))
                insertActivityEvent(ActivityEventEntity(
                    eventType = "ACTION_ALERT_CREATED",
                    occurredAt = syncedAt,
                    relatedType = candidate.relatedType,
                    relatedId = candidate.relatedId,
                    afterJson = JSONObject().put("alertId", alertId)
                        .put("alertType", candidate.alertType).toString(),
                    note = candidate.message
                ))
                created++
            }
        }
        open.forEach { alert ->
            val key = "${alert.alertType}|${alert.relatedType}|${alert.relatedId}"
            if (key !in candidateKeys && resolveActionAlertInternal(alert.id, syncedAt) == 1) {
                insertActivityEvent(ActivityEventEntity(
                    eventType = "ACTION_ALERT_RESOLVED",
                    occurredAt = syncedAt,
                    relatedType = alert.relatedType,
                    relatedId = alert.relatedId,
                    beforeJson = JSONObject().put("alertId", alert.id)
                        .put("alertType", alert.alertType).toString(),
                    note = alert.message
                ))
                resolved++
            }
        }
        return created to resolved
    }

    @Query("""
        SELECT CASE :relatedType
            WHEN 'LOCATION' THEN :relatedId
            WHEN 'WORK_STAGE' THEN (
                SELECT CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
                FROM work_stage_executions wse
                INNER JOIN work_items wi ON wi.id = wse.workItemId
                LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
                WHERE wse.id = :relatedId LIMIT 1
            )
            WHEN 'CONSULTANT_HANDOVER' THEN (
                SELECT CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
                FROM consultant_handovers ch
                INNER JOIN work_items wi ON wi.id = ch.workItemId
                LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
                WHERE ch.id = :relatedId LIMIT 1
            )
            ELSE NULL
        END
    """)
    abstract suspend fun getActionAlertLocationId(relatedType: String, relatedId: Long): Long?

    @Query("""
        SELECT p.name FROM locations l
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        INNER JOIN projects p ON p.id = sa.projectId
        WHERE l.id = :locationId AND l.archivedAt IS NULL AND p.archivedAt IS NULL
        LIMIT 1
    """)
    abstract suspend fun getProjectNameForLocation(locationId: Long): String?

    @Query("""
        SELECT ch.id AS handoverId, l.displayName AS locationName,
               COALESCE(se.equipmentName, uf.label, wi.scopeKey) AS scopeName,
               ch.kind AS kind, ch.status AS status, ch.submittedAt AS submittedAt,
               ch.decidedAt AS decidedAt, ch.notes AS notes
        FROM consultant_handovers ch
        INNER JOIN work_items wi ON wi.id = ch.workItemId
        LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
        LEFT JOIN unit_fcus uf ON uf.id = wi.fcuId
        INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
        ORDER BY ch.submittedAt DESC, ch.id DESC
    """)
    abstract suspend fun getHandoverReportRows(): List<HandoverReportRow>

    @Query("""
        SELECT ch.id AS handoverId, l.displayName AS locationName,
               COALESCE(se.equipmentName, uf.label, wi.scopeKey) AS scopeName,
               ch.kind AS kind, ch.status AS status, ch.submittedAt AS submittedAt,
               ch.decidedAt AS decidedAt, ch.notes AS notes
        FROM consultant_handovers ch
        INNER JOIN work_items wi ON wi.id = ch.workItemId
        LEFT JOIN service_equipment se ON se.id = wi.serviceEquipmentId
        LEFT JOIN unit_fcus uf ON uf.id = wi.fcuId
        INNER JOIN locations l ON l.id = CASE WHEN se.id IS NOT NULL THEN se.zoneLocationId ELSE wi.locationId END
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE sa.projectId = :projectId
        ORDER BY ch.submittedAt DESC, ch.id DESC
    """)
    abstract suspend fun getHandoverReportRowsForProject(projectId: Long): List<HandoverReportRow>

    @Query("SELECT * FROM action_alerts WHERE resolvedAt IS NULL ORDER BY createdAt DESC LIMIT :limit")
    abstract suspend fun getOpenActionAlerts(limit: Int = 8): List<ActionAlertEntity>

    @Query("SELECT * FROM activity_events ORDER BY occurredAt DESC, id DESC LIMIT :limit")
    abstract suspend fun getRecentActivityEvents(limit: Int = 8): List<ActivityEventEntity>


    @Query("SELECT * FROM worker_assignments WHERE endedAt IS NULL ORDER BY startedAt, id")
    protected abstract suspend fun getAllActiveAssignments(): List<WorkerAssignmentEntity>

    @Query("""
        SELECT wa.* FROM worker_assignments wa
        INNER JOIN locations l ON l.id = wa.locationId
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE wa.endedAt IS NULL AND sa.projectId = :projectId
        ORDER BY wa.startedAt, wa.id
    """)
    protected abstract suspend fun getAllActiveAssignmentsForProject(projectId: Long): List<WorkerAssignmentEntity>

    @Query("""
        SELECT wgm.* FROM work_group_members wgm
        INNER JOIN work_groups wg ON wg.id = wgm.workGroupId
        WHERE wgm.workerId = :workerId AND wg.projectId = :projectId AND wgm.endedAt IS NULL
        LIMIT 1
    """)
    protected abstract suspend fun getActiveWorkGroupMembershipForProject(workerId: Long, projectId: Long): WorkGroupMemberEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM activity_events WHERE eventType = 'WORKDAY_ENDED' AND relatedType = 'WORKDAY' AND afterJson = :dateJson)")
    protected abstract suspend fun hasWorkdayEndEvent(dateJson: String): Boolean

    /**
     * Closes the current day's active workforce assignments without completing any work stage.
     * All changes and activity events are committed atomically; history remains available.
     */
    @Transaction
    open suspend fun endWorkday(projectId: Long, workDate: String, endedAt: Long): Int {
        com.example.chwtracker.domain.WorkforceRules.validateAttendanceDate(workDate)
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(endedAt)
        val localEndDate = java.time.Instant.ofEpochMilli(endedAt)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        require(localEndDate == workDate) { "End time must belong to the selected work date" }
        val workdayDateJson = JSONObject().put("date", workDate).put("projectId", projectId).toString()
        check(!hasWorkdayEndEvent(workdayDateJson)) { "This workday has already been closed" }

        var closedAssignments = 0
        val groups = getActiveWorkGroupsForProject(projectId)
        groups.forEach { group ->
            val members = getActiveWorkGroupMembers(group.id)
            members.forEach { member ->
                val assignment = getActiveAssignmentForProject(member.workerId, projectId)
                if (assignment != null && assignment.workGroupId == group.id) {
                    check(endedAt >= assignment.startedAt) { "End time cannot precede an active assignment" }
                    check(closeAssignment(assignment.id, endedAt) == 1) { "An assignment changed while ending the workday" }
                    closedAssignments++
                    insertActivityEvent(ActivityEventEntity(
                        eventType = "WORKER_ASSIGNMENT_ENDED_FOR_DAY",
                        occurredAt = endedAt,
                        relatedType = "WORKER",
                        relatedId = member.workerId,
                        workerId = member.workerId,
                        locationId = assignment.locationId,
                        beforeJson = JSONObject().put("workType", assignment.workType.name)
                            .put("stageKey", assignment.stageKey).put("workGroupId", group.id).toString(),
                        note = "Workday ended; unfinished work remains incomplete"
                    ))
                } else if (assignment != null) {
                    check(assignment.workGroupId == null) {
                        "Worker assignment and active group membership are inconsistent"
                    }
                }
                check(closeWorkGroupMember(member.id, endedAt) == 1) {
                    "A group membership changed while ending the workday"
                }
            }
            check(closeWorkGroup(group.id, endedAt) == 1) { "A work group changed while ending the workday" }
            insertActivityEvent(ActivityEventEntity(
                eventType = "WORK_GROUP_CLOSED_FOR_DAY",
                occurredAt = endedAt,
                relatedType = "WORK_GROUP",
                relatedId = group.id,
                note = "Workday ended; no work stage was marked Completed"
            ))
        }

        // Also close any valid active assignment that is not attached to a temporary group.
        getAllActiveAssignmentsForProject(projectId).forEach { assignment ->
            check(endedAt >= assignment.startedAt) { "End time cannot precede an active assignment" }
            check(assignment.workGroupId == null) {
                "An active grouped assignment remained after group closure; workday was not finalized"
            }
            check(closeAssignment(assignment.id, endedAt) == 1) { "An assignment changed while ending the workday" }
            closedAssignments++
            val membership = getActiveWorkGroupMembershipForProject(assignment.workerId, projectId)
            if (membership != null) {
                check(closeWorkGroupMember(membership.id, endedAt) == 1) {
                    "A group membership changed while ending the workday"
                }
                if (getActiveWorkGroupMembers(membership.workGroupId).isEmpty()) {
                    closeWorkGroup(membership.workGroupId, endedAt)
                }
            }
            insertActivityEvent(ActivityEventEntity(
                eventType = "WORKER_ASSIGNMENT_ENDED_FOR_DAY",
                occurredAt = endedAt,
                relatedType = "WORKER",
                relatedId = assignment.workerId,
                workerId = assignment.workerId,
                locationId = assignment.locationId,
                beforeJson = JSONObject().put("workType", assignment.workType.name)
                    .put("stageKey", assignment.stageKey).toString(),
                note = "Workday ended; unfinished work remains incomplete"
            ))
        }
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORKDAY_ENDED",
            occurredAt = endedAt,
            relatedType = "WORKDAY",
            afterJson = workdayDateJson,
            note = "Closed $closedAssignments active worker assignments for $workDate; work stages were not auto-completed"
        ))
        return closedAssignments
    }

    @Transaction
    open suspend fun closeTemporaryWorkGroup(groupId: Long, endedAt: Long) {
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(endedAt)
        val group = checkNotNull(getActiveWorkGroups().firstOrNull { it.id == groupId }) { "Active work group does not exist" }
        val members = getActiveWorkGroupMembers(groupId)
        members.forEach { member ->
            val projectId = checkNotNull(group.projectId) { "Work group is not linked to a project" }
            val assignment = getActiveAssignmentForProject(member.workerId, projectId)
            if (assignment != null && assignment.workGroupId == groupId) {
                check(endedAt >= assignment.startedAt) { "Group end time cannot precede assignment" }
                check(closeAssignment(assignment.id, endedAt) == 1) { "Worker assignment changed" }
            }
            check(closeWorkGroupMember(member.id, endedAt) == 1) { "Group membership changed" }
        }
        check(closeWorkGroup(groupId, endedAt) == 1) { "Work group changed" }
        insertActivityEvent(ActivityEventEntity(
            eventType = "WORK_GROUP_CLOSED", occurredAt = endedAt,
            relatedType = "WORK_GROUP", relatedId = group.id,
            note = "Temporary group closed; work stage was not marked complete"
        ))
    }


    // Project-scoped workforce queries. Worker records remain a shared master
    // register; team membership, attendance and active work are project-bound.
    @Query("SELECT * FROM teams WHERE projectId = :projectId AND archivedAt IS NULL ORDER BY name COLLATE NOCASE")
    abstract suspend fun getActiveTeamsForProject(projectId: Long): List<TeamEntity>

    @Query("SELECT * FROM work_groups WHERE projectId = :projectId AND endedAt IS NULL ORDER BY createdAt DESC")
    abstract suspend fun getActiveWorkGroupsForProject(projectId: Long): List<WorkGroupEntity>

    @Query("SELECT * FROM attendance WHERE projectId = :projectId AND workerId = :workerId AND workDate = :workDate LIMIT 1")
    abstract suspend fun getAttendanceForProject(workerId: Long, workDate: String, projectId: Long): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE projectId = :projectId AND workDate = :workDate ORDER BY workerId")
    abstract suspend fun getAttendanceForProjectDate(projectId: Long, workDate: String): List<AttendanceEntity>

    @Query("""
        SELECT DISTINCT w.* FROM workers w
        LEFT JOIN team_memberships tm ON tm.workerId = w.id
        LEFT JOIN teams t ON t.id = tm.teamId
        LEFT JOIN worker_assignments wa ON wa.workerId = w.id
        LEFT JOIN locations l ON l.id = wa.locationId
        LEFT JOIN site_areas sa ON sa.id = l.siteAreaId
        LEFT JOIN attendance a ON a.workerId = w.id AND a.projectId = :projectId
        WHERE w.archivedAt IS NULL
          AND (t.projectId = :projectId OR sa.projectId = :projectId OR a.projectId = :projectId)
        ORDER BY w.fullName COLLATE NOCASE
    """)
    abstract suspend fun getActiveWorkersForProject(projectId: Long): List<WorkerEntity>

    @Query("""
        SELECT tm.* FROM team_memberships tm
        INNER JOIN teams t ON t.id = tm.teamId
        WHERE tm.workerId = :workerId AND t.projectId = :projectId AND tm.endedAt IS NULL
        ORDER BY tm.startedAt DESC, tm.id DESC LIMIT 1
    """)
    abstract suspend fun getPrimaryMembershipForProject(workerId: Long, projectId: Long): TeamMembershipEntity?

    @Query("""
        SELECT wa.* FROM worker_assignments wa
        INNER JOIN locations l ON l.id = wa.locationId
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE wa.workerId = :workerId AND sa.projectId = :projectId AND wa.endedAt IS NULL
        LIMIT 1
    """)
    abstract suspend fun getActiveAssignmentForProject(workerId: Long, projectId: Long): WorkerAssignmentEntity?

    @Query("""
        SELECT l.* FROM locations l
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        WHERE sa.projectId = :projectId AND l.archivedAt IS NULL
          AND l.type IN ('ZONE', 'UNIT', 'APARTMENT', 'TOWNHOUSE')
        ORDER BY l.displayName COLLATE NOCASE, l.code COLLATE NOCASE
    """)
    abstract suspend fun getAssignableLocationsForProject(projectId: Long): List<LocationEntity>

    @Query("""
        SELECT tm.id AS membershipId, tm.workerId AS workerId, w.fullName AS workerName,
               w.workerCode AS workerCode, tm.teamId AS teamId, t.name AS teamName,
               tm.startedAt AS startedAt, tm.endedAt AS endedAt, NULL AS previousTeamName
        FROM team_memberships tm
        INNER JOIN workers w ON w.id = tm.workerId
        INNER JOIN teams t ON t.id = tm.teamId
        WHERE t.projectId = :projectId
        ORDER BY tm.startedAt DESC, tm.id DESC LIMIT :limit
    """)
    abstract suspend fun getTeamMovementHistoryForProject(projectId: Long, limit: Int = 30): List<TeamMovementHistoryRow>

    @Query("""
        SELECT wa.id AS assignmentId, wa.workerId AS workerId, w.fullName AS workerName,
               w.workerCode AS workerCode, l.displayName AS locationName, wa.workType AS workType,
               wa.stageKey AS stageKey, wa.startedAt AS startedAt, wa.endedAt AS endedAt,
               NULL AS previousLocationName, NULL AS previousWorkType, NULL AS previousStageKey,
               wg.name AS groupName
        FROM worker_assignments wa
        INNER JOIN workers w ON w.id = wa.workerId
        INNER JOIN locations l ON l.id = wa.locationId
        INNER JOIN site_areas sa ON sa.id = l.siteAreaId
        LEFT JOIN work_groups wg ON wg.id = wa.workGroupId
        WHERE sa.projectId = :projectId
        ORDER BY wa.startedAt DESC, wa.id DESC LIMIT :limit
    """)
    abstract suspend fun getAssignmentMovementHistoryForProject(projectId: Long, limit: Int = 30): List<AssignmentMovementHistoryRow>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    protected abstract suspend fun insertTeamForProjectInternal(team: TeamEntity): Long

    @Transaction
    open suspend fun createTeamForProject(projectId: Long, name: String, createdAt: Long): Long {
        require(projectId > 0) { "A valid project is required" }
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(createdAt)
        val cleanName = com.example.chwtracker.domain.WorkforceRules.validateTeamName(name)
        val duplicate = activeTeamNameExistsInProject(projectId, cleanName, -1L)
        check(!duplicate) { "An active team already uses this name" }
        return insertTeamForProjectInternal(TeamEntity(name = cleanName, createdAt = createdAt, projectId = projectId))
    }

    @Transaction
    open suspend fun recordAttendanceForProject(
        projectId: Long,
        workerId: Long,
        workDate: String,
        status: AttendanceStatus,
        recordedAt: Long,
        note: String? = null
    ): Long {
        require(projectId > 0) { "A valid project is required" }
        com.example.chwtracker.domain.WorkforceRules.validateAttendanceDate(workDate)
        com.example.chwtracker.domain.WorkforceRules.validateTimestamp(recordedAt)
        val worker = checkNotNull(getWorkerById(workerId)) { "Worker does not exist" }
        check(worker.archivedAt == null) { "Archived workers cannot receive attendance" }
        if (status == AttendanceStatus.ABSENT) {
            check(getActiveAssignmentForProject(workerId, projectId) == null) {
                "End the worker's active assignment in this project before marking them Absent"
            }
        }
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }
        val existing = getAttendanceForProject(workerId, workDate, projectId)
        return if (existing == null) {
            insertAttendanceInternal(AttendanceEntity(
                workerId = workerId, workDate = workDate, status = status,
                recordedAt = recordedAt, note = cleanNote, projectId = projectId
            ))
        } else {
            updateAttendanceInternal(existing.copy(status = status, recordedAt = recordedAt, note = cleanNote))
            existing.id
        }
    }

}

@Database(
    entities = [ProjectEntity::class, ProjectImportIdentityEntity::class, SiteAreaEntity::class, LocationEntity::class, UnitConfigurationEntity::class, UnitRoomEntity::class, UnitFcuEntity::class, WorkerEntity::class, TeamEntity::class, TeamMembershipEntity::class, WorkGroupEntity::class, WorkGroupMemberEntity::class, AttendanceEntity::class, DailyPlanEntity::class, PlannedAssignmentEntity::class, PlannedAssignmentWorkerEntity::class, WorkerAssignmentEntity::class, ServiceEquipmentEntity::class, WorkItemEntity::class, WorkStageExecutionEntity::class, LocationControlEntity::class, ConsultantHandoverEntity::class, ActionAlertEntity::class, ActivityEventEntity::class],
    version = 6,
    exportSchema = true
)
@TypeConverters(ChwConverters::class)
abstract class ChwAppDatabase : RoomDatabase() {
    abstract fun chwDao(): ChwDao
}
