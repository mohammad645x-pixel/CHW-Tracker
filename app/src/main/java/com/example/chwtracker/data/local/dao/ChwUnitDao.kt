package com.example.chwtracker.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.FloorEntity
import com.example.chwtracker.data.local.entity.ProjectEntity
import com.example.chwtracker.data.local.entity.RoomEntity
import com.example.chwtracker.data.local.entity.ServiceEquipmentEntity
import com.example.chwtracker.data.local.entity.ServiceLevelEntity
import com.example.chwtracker.data.local.entity.ServiceZoneEntity
import com.example.chwtracker.data.local.entity.TeamEntity
import com.example.chwtracker.data.local.entity.TowerEntity
import com.example.chwtracker.data.local.entity.UnitEntity
import com.example.chwtracker.data.local.entity.UnitFcuEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity
import com.example.chwtracker.data.local.entity.WorkerAssignmentEntity
import com.example.chwtracker.data.local.entity.WorkerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMillis DESC, id DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    fun observeProjectById(projectId: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProject(projectId: Long): ProjectEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM projects WHERE id = :projectId)")
    suspend fun projectExists(projectId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Delete
    suspend fun deleteProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long): Int
}

@Dao
interface StructureDao {
    @Query("SELECT EXISTS(SELECT 1 FROM service_levels WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsServiceLevel(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM service_zones WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsServiceZone(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM towers WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsTower(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM floors WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsFloor(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM units WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsUnit(projectId: Long, id: Long): Boolean


    @Query("SELECT * FROM service_levels WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getServiceLevel(projectId: Long, id: Long): ServiceLevelEntity?
    @Query("SELECT * FROM service_zones WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getServiceZone(projectId: Long, id: Long): ServiceZoneEntity?
    @Query("SELECT * FROM towers WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getTower(projectId: Long, id: Long): TowerEntity?
    @Query("SELECT * FROM floors WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getFloor(projectId: Long, id: Long): FloorEntity?
    @Query("SELECT * FROM units WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getUnit(projectId: Long, id: Long): UnitEntity?
    @Query("SELECT * FROM rooms WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getRoom(projectId: Long, id: Long): RoomEntity?
    @Query("SELECT * FROM unit_fcus WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getUnitFcu(projectId: Long, id: Long): UnitFcuEntity?
    @Query("SELECT * FROM service_equipment WHERE id = :id AND projectId = :projectId LIMIT 1") suspend fun getServiceEquipment(projectId: Long, id: Long): ServiceEquipmentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertServiceLevel(item: ServiceLevelEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertServiceZone(item: ServiceZoneEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertTower(item: TowerEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertFloor(item: FloorEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertUnit(item: UnitEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRoom(item: RoomEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertUnitFcu(item: UnitFcuEntity): Long
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertServiceEquipment(item: ServiceEquipmentEntity): Long

    @Update suspend fun updateServiceLevel(item: ServiceLevelEntity)
    @Update suspend fun updateServiceZone(item: ServiceZoneEntity)
    @Update suspend fun updateTower(item: TowerEntity)
    @Update suspend fun updateFloor(item: FloorEntity)
    @Update suspend fun updateUnit(item: UnitEntity)
    @Update suspend fun updateRoom(item: RoomEntity)
    @Update suspend fun updateUnitFcu(item: UnitFcuEntity)
    @Update suspend fun updateServiceEquipment(item: ServiceEquipmentEntity)

    @Query("DELETE FROM service_levels WHERE id = :id AND projectId = :projectId") suspend fun deleteServiceLevel(projectId: Long, id: Long): Int
    @Query("DELETE FROM service_zones WHERE id = :id AND projectId = :projectId") suspend fun deleteServiceZone(projectId: Long, id: Long): Int
    @Query("DELETE FROM towers WHERE id = :id AND projectId = :projectId") suspend fun deleteTower(projectId: Long, id: Long): Int
    @Query("DELETE FROM floors WHERE id = :id AND projectId = :projectId") suspend fun deleteFloor(projectId: Long, id: Long): Int
    @Query("DELETE FROM units WHERE id = :id AND projectId = :projectId") suspend fun deleteUnit(projectId: Long, id: Long): Int
    @Query("DELETE FROM rooms WHERE id = :id AND projectId = :projectId") suspend fun deleteRoom(projectId: Long, id: Long): Int
    @Query("DELETE FROM unit_fcus WHERE id = :id AND projectId = :projectId") suspend fun deleteUnitFcu(projectId: Long, id: Long): Int
    @Query("DELETE FROM service_equipment WHERE id = :id AND projectId = :projectId") suspend fun deleteServiceEquipment(projectId: Long, id: Long): Int


    // Service Levels & Zones
    @Query("SELECT * FROM service_levels WHERE projectId = :projectId ORDER BY sortOrder ASC, id ASC")
    fun observeServiceLevels(projectId: Long): Flow<List<ServiceLevelEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertServiceLevels(items: List<ServiceLevelEntity>)

    @Query("SELECT * FROM service_zones WHERE projectId = :projectId ORDER BY zoneCode ASC")
    fun observeServiceZones(projectId: Long): Flow<List<ServiceZoneEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertServiceZones(items: List<ServiceZoneEntity>)

    // Towers & Floors
    @Query("SELECT * FROM towers WHERE projectId = :projectId ORDER BY sortOrder ASC, towerCode ASC")
    fun observeTowers(projectId: Long): Flow<List<TowerEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTowers(items: List<TowerEntity>)

    @Query("SELECT * FROM floors WHERE projectId = :projectId ORDER BY sortOrder ASC, floorCode ASC")
    fun observeFloors(projectId: Long): Flow<List<FloorEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFloors(items: List<FloorEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM rooms WHERE id = :roomId AND projectId = :projectId AND unitId = :unitId)")
    suspend fun ownsRoomForUnit(projectId: Long, roomId: Long, unitId: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM unit_fcus WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsUnitFcu(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM service_equipment WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsServiceEquipment(projectId: Long, id: Long): Boolean

    // Units & Rooms
    @Query("SELECT * FROM units WHERE projectId = :projectId ORDER BY unitCode ASC")
    fun observeUnits(projectId: Long): Flow<List<UnitEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUnits(items: List<UnitEntity>)

    @Query("SELECT * FROM rooms WHERE projectId = :projectId ORDER BY id ASC")
    fun observeRooms(projectId: Long): Flow<List<RoomEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRooms(items: List<RoomEntity>)

    // Equipment
    @Query("SELECT * FROM unit_fcus WHERE projectId = :projectId ORDER BY fcuCode ASC")
    fun observeUnitFcus(projectId: Long): Flow<List<UnitFcuEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUnitFcus(items: List<UnitFcuEntity>)

    @Query("SELECT pipeScopeApproved FROM unit_fcus WHERE id = :fcuId AND projectId = :projectId LIMIT 1")
    suspend fun isFcuPipeScopeApproved(projectId: Long, fcuId: Long): Boolean?

    @Query("UPDATE unit_fcus SET pipeScopeApproved = :approved WHERE id = :fcuId AND projectId = :projectId")
    suspend fun setFcuPipeScopeApproved(projectId: Long, fcuId: Long, approved: Boolean): Int

    @Query("SELECT * FROM service_equipment WHERE projectId = :projectId ORDER BY equipmentCode ASC")
    fun observeServiceEquipment(projectId: Long): Flow<List<ServiceEquipmentEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertServiceEquipment(items: List<ServiceEquipmentEntity>)

    @Query("SELECT pipeScopeApproved FROM service_equipment WHERE id = :equipmentId AND projectId = :projectId LIMIT 1")
    suspend fun isEquipmentPipeScopeApproved(projectId: Long, equipmentId: Long): Boolean?

    @Query("UPDATE service_equipment SET pipeScopeApproved = :approved WHERE id = :equipmentId AND projectId = :projectId")
    suspend fun setEquipmentPipeScopeApproved(projectId: Long, equipmentId: Long, approved: Boolean): Int
}

@Dao
interface WorkStageDao {
    @Query("SELECT * FROM work_stages WHERE id = :stageId AND projectId = :projectId LIMIT 1")
    suspend fun getStage(projectId: Long, stageId: Long): WorkStageEntity?

    @Query("SELECT * FROM work_stages WHERE projectId = :projectId ORDER BY targetCode ASC, stageOrder ASC")
    fun observeStagesByProject(projectId: Long): Flow<List<WorkStageEntity>>

    @Query("SELECT * FROM work_stages WHERE projectId = :projectId AND workCategory = :category ORDER BY targetCode ASC, stageOrder ASC")
    fun observeStagesByCategory(projectId: Long, category: String): Flow<List<WorkStageEntity>>

    @Query("SELECT * FROM work_stages WHERE projectId = :projectId AND targetType = :targetType AND targetId = :targetId ORDER BY stageOrder ASC")
    fun observeStagesForTarget(projectId: Long, targetType: String, targetId: Long): Flow<List<WorkStageEntity>>

    @Query("SELECT COUNT(*) FROM work_stages WHERE projectId = :projectId")
    fun observeTotalStagesCount(projectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM work_stages WHERE projectId = :projectId AND workStatus = 'COMPLETED'")
    fun observeCompletedStagesCount(projectId: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM work_stages WHERE projectId = :projectId AND workStatus = :status")
    fun observeStageCountByStatus(projectId: Long, status: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM work_stages WHERE projectId = :projectId AND workCategory = :category")
    fun observeStageCountByCategory(projectId: Long, category: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM work_stages WHERE projectId = :projectId AND (workStatus = 'ON_HOLD' OR consultantStatus = 'REJECTED')")
    fun observeAttentionCount(projectId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStage(stage: WorkStageEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStages(stages: List<WorkStageEntity>)

    @Update
    suspend fun updateStage(stage: WorkStageEntity)


    @Query("""
        UPDATE work_stages
        SET workStatus = :newStatus,
            startedAtMillis = CASE WHEN :newStatus = 'IN_PROGRESS' AND startedAtMillis IS NULL THEN :nowMillis ELSE startedAtMillis END,
            completedAtMillis = CASE WHEN :newStatus = 'COMPLETED' THEN :nowMillis WHEN :newStatus = 'IN_PROGRESS' THEN NULL ELSE completedAtMillis END,
            updatedAtMillis = :nowMillis
        WHERE id = :stageId AND projectId = :projectId AND workStatus = :expectedStatus
    """)
    suspend fun transitionStageStatus(projectId: Long, stageId: Long, expectedStatus: String, newStatus: String, nowMillis: Long): Int

    @Query("""
        UPDATE work_stages
        SET workStatus = :newStatus,
            startedAtMillis = COALESCE(startedAtMillis, :nowMillis),
            completedAtMillis = CASE WHEN :newStatus = 'COMPLETED' THEN :nowMillis ELSE completedAtMillis END,
            updatedAtMillis = :nowMillis
        WHERE id = :stageId AND projectId = :projectId
    """)
    suspend fun updateStageStatus(projectId: Long, stageId: Long, newStatus: String, nowMillis: Long)

    @Query("""
        UPDATE work_stages
        SET workStatus = 'IN_PROGRESS',
            completedAtMillis = NULL,
            updatedAtMillis = :nowMillis
        WHERE id = :stageId AND projectId = :projectId AND workStatus = 'COMPLETED'
    """)
    suspend fun reopenStage(projectId: Long, stageId: Long, nowMillis: Long): Int

    @Query("""
        UPDATE work_stages
        SET consultantStatus = :newConsultantStatus,
            consultantUpdatedAtMillis = :nowMillis,
            updatedAtMillis = :nowMillis
        WHERE id = :stageId AND projectId = :projectId
    """)
    suspend fun updateConsultantStatus(
        projectId: Long,
        stageId: Long,
        newConsultantStatus: String,
        nowMillis: Long
    ): Int
}

@Dao
interface PeopleDao {
    @Query("SELECT EXISTS(SELECT 1 FROM teams WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsTeam(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM workers WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsWorker(projectId: Long, id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM work_stages WHERE id = :id AND projectId = :projectId)")
    suspend fun ownsWorkStage(projectId: Long, id: Long): Boolean

    @Query("SELECT * FROM teams WHERE id = :id AND projectId = :projectId LIMIT 1")
    suspend fun getTeam(projectId: Long, id: Long): TeamEntity?
    @Query("UPDATE workers SET teamId = NULL WHERE projectId = :projectId AND teamId = :teamId")
    suspend fun clearWorkersTeam(projectId: Long, teamId: Long): Int
    @Query("UPDATE worker_assignments SET teamId = NULL WHERE projectId = :projectId AND teamId = :teamId")
    suspend fun clearAssignmentsTeam(projectId: Long, teamId: Long): Int

    @Query("SELECT * FROM teams WHERE projectId = :projectId ORDER BY teamName ASC")
    fun observeTeams(projectId: Long): Flow<List<TeamEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTeam(team: TeamEntity): Long
    @Update suspend fun updateTeam(team: TeamEntity)
    @Query("DELETE FROM teams WHERE id = :id AND projectId = :projectId")
    suspend fun deleteTeam(projectId: Long, id: Long): Int


    @Query("SELECT * FROM workers WHERE id = :id AND projectId = :projectId LIMIT 1")
    suspend fun getWorker(projectId: Long, id: Long): WorkerEntity?

    @Query("SELECT * FROM workers WHERE projectId = :projectId ORDER BY fullName ASC")
    fun observeWorkers(projectId: Long): Flow<List<WorkerEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWorker(worker: WorkerEntity): Long

    @Query("SELECT fullName FROM workers WHERE projectId = :projectId AND fullName COLLATE NOCASE IN (:names)")
    suspend fun findExistingWorkerNames(projectId: Long, names: List<String>): List<String>

    @Update
    suspend fun updateWorker(worker: WorkerEntity)
    @Query("DELETE FROM workers WHERE id = :id AND projectId = :projectId")
    suspend fun deleteWorker(projectId: Long, id: Long): Int


    @Query("SELECT * FROM worker_assignments WHERE id = :id AND projectId = :projectId LIMIT 1")
    suspend fun getAssignment(projectId: Long, id: Long): WorkerAssignmentEntity?
    @Query("SELECT * FROM worker_assignments WHERE projectId = :projectId AND workerId = :workerId ORDER BY createdAtMillis DESC")
    suspend fun getAssignmentsForWorker(projectId: Long, workerId: Long): List<WorkerAssignmentEntity>

    @Query("SELECT * FROM worker_assignments WHERE projectId = :projectId AND workerId = :workerId AND assignedDateCode = :dateCode AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveAssignmentForDate(projectId: Long, workerId: Long, dateCode: String): WorkerAssignmentEntity?

    @Query("UPDATE worker_assignments SET status = 'COMPLETED' WHERE projectId = :projectId AND workStageId = :stageId AND status = 'ACTIVE'")
    suspend fun completeAssignmentsForStage(projectId: Long, stageId: Long): Int

    @Query("SELECT * FROM worker_assignments WHERE projectId = :projectId ORDER BY createdAtMillis DESC")
    fun observeAssignments(projectId: Long): Flow<List<WorkerAssignmentEntity>>

    @Query("SELECT * FROM worker_assignments WHERE projectId = :projectId AND workerId = :workerId ORDER BY createdAtMillis DESC")
    fun observeAssignmentsForWorker(projectId: Long, workerId: Long): Flow<List<WorkerAssignmentEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAssignment(assignment: WorkerAssignmentEntity): Long

    @Update
    suspend fun updateAssignment(assignment: WorkerAssignmentEntity)

    @Query("DELETE FROM worker_assignments WHERE id = :id AND projectId = :projectId")
    suspend fun deleteAssignment(projectId: Long, id: Long): Int

}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs WHERE projectId = :projectId ORDER BY timestampMillis DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(projectId: Long, limit: Int = 50): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE projectId = :projectId ORDER BY timestampMillis DESC, id DESC")
    fun observeAllLogs(projectId: Long): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLog(log: ActivityLogEntity): Long
}
