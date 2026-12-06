package com.example.chwtracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// ==========================================
// 1. المشاريع (Project Isolation)
// ==========================================
@Entity(
    tableName = "projects",
    indices = [Index(value = ["projectCode"], unique = true)]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectCode: String,
    val projectName: String,
    val clientName: String = "",
    val consultantName: String = "",
    val contractorName: String = "",
    val location: String = "",
    val isActive: Boolean = true,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

// ==========================================
// 2. هيكل الخدمة (Service Levels & Zones)
// ==========================================
@Entity(
    tableName = "service_levels",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["projectId", "levelCode"], unique = true)
    ]
)
data class ServiceLevelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val levelCode: String,   // مثال: GF, P01, P02, RT
    val levelName: String,   // مثال: Ground Floor, Podium 01
    val sortOrder: Int = 0
)

@Entity(
    tableName = "service_zones",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ServiceLevelEntity::class,
            parentColumns = ["id"],
            childColumns = ["serviceLevelId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["serviceLevelId"]),
        Index(value = ["projectId", "zoneCode"], unique = true)
    ]
)
data class ServiceZoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val serviceLevelId: Long,
    val zoneCode: String,    // Part / Zone Code بأعداد مرنة
    val zoneName: String = "",
    val description: String = ""
)

// ==========================================
// 3. الهيكل السكني (Towers, Floors, Units, Rooms)
// ==========================================
@Entity(
    tableName = "towers",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["projectId", "towerCode"], unique = true)
    ]
)
data class TowerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val towerCode: String,   // مثال: B1, B2, T1
    val towerName: String = "",
    val sortOrder: Int = 0
)

@Entity(
    tableName = "floors",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TowerEntity::class,
            parentColumns = ["id"],
            childColumns = ["towerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["towerId"]),
        Index(value = ["towerId", "floorCode"], unique = true)
    ]
)
data class FloorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val towerId: Long,
    val floorCode: String,   // مثال: GF, 01, 02, PH
    val floorName: String = "",
    val sortOrder: Int = 0
)

@Entity(
    tableName = "units",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FloorEntity::class,
            parentColumns = ["id"],
            childColumns = ["floorId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["floorId"]),
        Index(value = ["projectId", "unitCode"], unique = true)
    ]
)
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val floorId: Long,
    val unitCode: String,    // مثال: TH-B2 أو B1-01-101 (حقل مستقل تماماً)
    val unitType: String,    // نص مفتوح: APARTMENT, TOWNHOUSE, VILLA, STUDIO, أو غيره
    val notes: String = ""
)

@Entity(
    tableName = "rooms",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["unitId"])
    ]
)
data class RoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val unitId: Long,
    val roomCode: String = "",
    val roomName: String,
    val subLevel: String? = null // مثل طابق داخلي في Townhouse إن وجد
)

// ==========================================
// 4. المعدات (Unit FCUs & Service Equipment)
// ==========================================
@Entity(
    tableName = "unit_fcus",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["unitId"]),
        Index(value = ["projectId", "fcuCode"], unique = true)
    ]
)
data class UnitFcuEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val unitId: Long,
    val roomId: Long? = null,
    val fcuCode: String,
    val fcuModel: String = "",
    val capacityTon: String = "",
    val pipeScopeApproved: Boolean = false // شرط اعتماد Pipe Scope قبل تسليم Valve Package للاستشاري
)

@Entity(
    tableName = "service_equipment",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ServiceZoneEntity::class,
            parentColumns = ["id"],
            childColumns = ["serviceZoneId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["serviceZoneId"]),
        Index(value = ["projectId", "equipmentCode"], unique = true)
    ]
)
data class ServiceEquipmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val serviceZoneId: Long,
    val equipmentCode: String,
    val equipmentType: String, // FAHU, AHU, PUMP, HEADER, VALVE_STATION...
    val description: String = "",
    val pipeScopeApproved: Boolean = false
)

// ==========================================
// 5. مراحل العمل وحالة الاستشاري (Work Stages)
// ==========================================
@Entity(
    tableName = "work_stages",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId", "workCategory", "workStatus"]),
        Index(value = ["projectId", "targetType", "targetId"]),
        Index(value = ["projectId", "consultantStatus"])
    ]
)
data class WorkStageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val workCategory: String,      // RESIDENTIAL أو SERVICE
    val targetType: String,        // UNIT_FCU, UNIT, SERVICE_ZONE, SERVICE_EQUIPMENT
    val targetId: Long,            // معرف الوحدة أو FCU أو ServiceZone أو المعدة
    val targetCode: String,        // كود العرض السريع (مثل TH-B2 / FCU-01)
    val stageOrder: Int,           // 1..5 لمراحل FCU أو ترتيب مراحل الخدمة
    val stageCode: String,         // FCU_INSTALLATION, VALVE_PACKAGE_INSTALLATION, VALVE_PACKAGE_PRESSURE_TEST, FCU_PAINTING, FCU_INSULATION, PIPE_SCOPE, PIPE_PRESSURE_TEST
    val stageTitle: String,
    val workStatus: String = "NOT_READY",          // NOT_READY, READY, IN_PROGRESS, ON_HOLD, COMPLETED
    val consultantStatus: String = "NOT_SUBMITTED", // NOT_SUBMITTED, SUBMITTED, APPROVED, REJECTED
    val startedAtMillis: Long? = null,
    val completedAtMillis: Long? = null,
    val consultantUpdatedAtMillis: Long? = null,
    val notes: String = "",
    val updatedAtMillis: Long
)

// ==========================================
// 6. العمال والفرق والإسنادات (People & Teams)
// ==========================================
@Entity(
    tableName = "teams",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class TeamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val teamName: String,
    val foremanName: String = "",
    val specialty: String = "" // Piping, Insulation, FCU, Welding...
)

@Entity(
    tableName = "workers",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["teamId"])
    ]
)
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val teamId: Long? = null,
    val workerCode: String = "",
    val fullName: String,
    val tradeRole: String, // Pipe Fitter, Welder, Insulator, Chargehand, Helper...
    val phone: String = "",
    val isActive: Boolean = true,
    val createdAtMillis: Long
)

@Entity(
    tableName = "worker_assignments",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["workerId"]),
        Index(value = ["workStageId"])
    ]
)
data class WorkerAssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val workerId: Long,
    val teamId: Long? = null,
    val workCategory: String,      // RESIDENTIAL أو SERVICE
    val locationCode: String,      // كود الموقع (مبنى/طابق/وحدة أو Service Zone)
    val workStageId: Long? = null, // ربط مباشر بمرحلة التنفيذ
    val stageTitle: String = "",
    val assignedDateCode: String,  // YYYY-MM-DD
    val status: String = "ACTIVE", // ACTIVE, COMPLETED, REASSIGNED
    val notes: String = "",
    val createdAtMillis: Long
)

// ==========================================
// 7. سجل النشاط (Activity Log)
// ==========================================
@Entity(
    tableName = "activity_logs",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["projectId", "timestampMillis"]),
        Index(value = ["projectId", "actionType"])
    ]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val actionType: String,        // STAGE_READY, STAGE_START, STAGE_HOLD, STAGE_RESUME, STAGE_COMPLETE, STAGE_REOPEN, CONSULTANT_SUBMIT, CONSULTANT_APPROVE, WORKER_ADD, WORKER_ASSIGN, STRUCTURE_EDIT...
    val affectedEntityType: String,// WORK_STAGE, UNIT, SERVICE_ZONE, WORKER, PROJECT
    val affectedEntityId: Long? = null,
    val affectedCode: String,      // كود العنصر المتأثر
    val details: String = "",
    val timestampMillis: Long
)
