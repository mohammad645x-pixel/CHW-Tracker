package com.example.chwtracker.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chw_units",
    indices = [
        Index(value = ["building", "consultantStatus"]),
        Index(value = ["building", "workStatus"]),
        Index(value = ["layerType", "levelCode"]),
        Index(value = ["trackType"])
    ]
)
data class ChwUnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val layerType: String,
    val trackType: String,
    val building: String?,
    val levelType: String,
    val levelCode: String,
    val partCode: String?,
    val unitNumber: String?,
    val roomName: String?,
    val thFloorLevel: String?,
    val unitType: String?,
    val combinedAptCode: String?,
    val fcuUnit: String?,
    val elementCode: String?,
    val fullCode: String,
    val step1Status: String,
    val step2Status: String,
    val step3Status: String,
    val step4Status: String,
    val step5Status: String,
    val step6Status: String,
    val step7Status: String,
    val workStatus: String,
    val assignedForemanOrCrew: String,
    val workStartedAtMillis: Long?,
    val targetDurationDays: Int,
    val workCompletedAtMillis: Long?,
    val consultantStatus: String,
    val consultantUpdatedAtMillis: Long?,
    val note: String,
    val photoUri: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "chw_checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = ChwUnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["unitId"])]
)
data class ChwChecklistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val unitId: Long,
    val sortOrder: Int,
    val titleAr: String,
    val isChecked: Boolean
)

@Entity(
    tableName = "workers"
)
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val role: String,
    val phone: String,
    val isDefaultActive: Boolean,
    val createdAtMillis: Long
)

@Entity(
    tableName = "daily_attendance",
    foreignKeys = [
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["dateCode", "attendanceStatus"]),
        Index(value = ["leadTechnicianId"])
    ]
)
data class DailyAttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateCode: String,
    val workerId: Long,
    val attendanceStatus: String,
    val leadTechnicianId: Long?,
    val assignedLayer: String?,
    val assignedBuilding: String?,
    val assignedLevelCode: String?,
    val assignedPartCode: String?,
    val assignedUnitNumber: String?,
    val assignedRoomName: String?,
    val assignedThLevel: String?,
    val assignedTrackType: String?,
    val assignedLocationCode: String?,
    val note: String,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "floor_apt_counts",
    primaryKeys = ["building", "floorCode"]
)
data class FloorAptCountEntity(
    val building: String,
    val floorCode: String,
    val floorNumber: Int,
    val totalApartments: Int
)

@Entity(
    tableName = "floor_configs",
    primaryKeys = ["buildingCode", "floorCode"]
)
data class FloorConfigEntity(
    val buildingCode: String,
    val floorCode: String,
    val floorNumber: Int,
    val totalUnits: Int
)

@Entity(
    tableName = "unit_room_configs"
)
data class UnitRoomConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildingCode: String,
    val floorCode: String,
    val unitNumber: String,
    val roomName: String,
    val thFloorLevel: String?,
    val isCustomRoom: Boolean
)
