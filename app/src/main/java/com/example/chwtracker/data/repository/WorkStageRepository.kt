package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity

/**
 * Transactional entry point for stage workflow mutations.
 * Callers must use this repository instead of writing stage/consultant status directly.
 */
class WorkStageRepository(
    private val database: ChwAppDatabase
) {
    private val stages get() = database.workStageDao()
    private val structure get() = database.structureDao()
    private val logs get() = database.activityLogDao()

    fun observeStages(projectId: Long) = stages.observeStagesByProject(projectId)

    suspend fun createStage(stage: WorkStageEntity, nowMillis: Long = System.currentTimeMillis()): Long = database.withTransaction {
        require(stage.projectId > 0L) { "Select a valid project before creating a stage" }
        val project = database.projectDao().getProject(stage.projectId)
            ?: throw IllegalArgumentException("Project not found")
        require(project.projectCategory == stage.workCategory) {
            "Stage category ${stage.workCategory} does not match active project category ${project.projectCategory}"
        }
        requireValidTarget(stage)
        require(stage.stageCode.isNotBlank() && stage.stageTitle.isNotBlank()) { "Stage code and title are required" }
        require(stage.stageOrder > 0) { "Stage order must be greater than zero" }
        val id = stages.insertStage(stage.copy(updatedAtMillis = nowMillis))
        logs.insertLog(ActivityLogEntity(
            projectId = stage.projectId, actionType = "STAGE_CREATE", affectedEntityType = "WORK_STAGE",
            affectedEntityId = id, affectedCode = stage.targetCode,
            details = "Created ${stage.stageCode} for ${stage.targetType}:${stage.targetId}", timestampMillis = nowMillis
        ))
        id
    }


    suspend fun transitionStage(projectId: Long, stageId: Long, newStatus: String, nowMillis: Long = System.currentTimeMillis()) {
        database.withTransaction {
            require(projectId > 0L && stageId > 0L)
            val stage = stages.getStage(projectId, stageId) ?: throw IllegalArgumentException("Stage not found in the selected project")
            requireValidTarget(stage)
            val action = ALLOWED_TRANSITIONS[stage.workStatus]?.get(newStatus)
                ?: throw IllegalArgumentException("Invalid stage transition: ${stage.workStatus} -> $newStatus")
            val changed = stages.transitionStageStatus(projectId, stageId, stage.workStatus, newStatus, nowMillis)
            check(changed == 1) { "Stage changed before the transition could be saved" }
            if (newStatus == STATUS_COMPLETED) {
                val released = database.peopleDao().completeAssignmentsForStage(projectId, stageId)
                if (released > 0) {
                    logs.insertLog(ActivityLogEntity(
                        projectId = projectId, actionType = "WORKERS_RELEASED",
                        affectedEntityType = "WORK_STAGE", affectedEntityId = stage.id,
                        affectedCode = stage.targetCode,
                        details = "Released $released active worker assignments after stage completion",
                        timestampMillis = nowMillis
                    ))
                }
            }
            logs.insertLog(ActivityLogEntity(
                projectId = projectId, actionType = action, affectedEntityType = "WORK_STAGE",
                affectedEntityId = stage.id, affectedCode = stage.targetCode,
                details = "Stage ${stage.stageCode}: ${stage.workStatus} -> $newStatus",
                timestampMillis = nowMillis
            ))
        }
    }

    suspend fun reopenCompletedStage(
        projectId: Long,
        stageId: Long,
        nowMillis: Long
    ) {
        database.withTransaction {
            val stage = stages.getStage(projectId, stageId)
                ?: throw IllegalArgumentException("Stage not found in the selected project")
            requireValidTarget(stage)

            require(stage.workStatus == STATUS_COMPLETED) {
                "Only a completed stage can be reopened"
            }

            val updatedRows = stages.reopenStage(projectId, stageId, nowMillis)
            check(updatedRows == 1) { "Stage changed before it could be reopened" }

            logs.insertLog(
                ActivityLogEntity(
                    projectId = projectId,
                    actionType = "STAGE_REOPEN",
                    affectedEntityType = "WORK_STAGE",
                    affectedEntityId = stage.id,
                    affectedCode = stage.targetCode,
                    details = "Reopened stage: ${stage.stageCode}",
                    timestampMillis = nowMillis
                )
            )
        }
    }

    /**
     * Submits a stage to the consultant. Valve Package stages are rejected unless
     * the Pipe Scope approval flag on the same project-scoped target is true.
     */
    suspend fun submitToConsultant(
        projectId: Long,
        stageId: Long,
        nowMillis: Long
    ) {
        database.withTransaction {
            val stage = stages.getStage(projectId, stageId)
                ?: throw IllegalArgumentException("Stage not found in the selected project")
            requireValidTarget(stage)

            require(stage.consultantStatus != STATUS_SUBMITTED &&
                stage.consultantStatus != STATUS_APPROVED) {
                "Stage is already submitted or approved"
            }

            if (stage.stageCode in VALVE_PACKAGE_STAGE_CODES) {
                val pipeScopeApproved = when (stage.targetType) {
                    TARGET_UNIT_FCU ->
                        structure.isFcuPipeScopeApproved(projectId, stage.targetId) == true
                    TARGET_SERVICE_EQUIPMENT ->
                        structure.isEquipmentPipeScopeApproved(projectId, stage.targetId) == true
                    else -> false
                }
                check(pipeScopeApproved) {
                    "Pipe Scope must be approved before submitting Valve Package"
                }
            }

            val updatedRows = stages.updateConsultantStatus(
                projectId = projectId,
                stageId = stageId,
                newConsultantStatus = STATUS_SUBMITTED,
                nowMillis = nowMillis
            )
            check(updatedRows == 1) { "Stage could not be submitted" }

            logs.insertLog(
                ActivityLogEntity(
                    projectId = projectId,
                    actionType = "CONSULTANT_SUBMIT",
                    affectedEntityType = "WORK_STAGE",
                    affectedEntityId = stage.id,
                    affectedCode = stage.targetCode,
                    details = "Submitted stage: ${stage.stageCode}",
                    timestampMillis = nowMillis
                )
            )
        }
    }

    /**
     * Records consultant approval of Pipe Scope and mirrors that approval onto
     * the exact project-scoped target used by the Valve Package gate.
     */
    suspend fun approvePipeScope(
        projectId: Long,
        stageId: Long,
        nowMillis: Long
    ) {
        database.withTransaction {
            val stage = stages.getStage(projectId, stageId)
                ?: throw IllegalArgumentException("Stage not found in the selected project")
            requireValidTarget(stage)

            require(stage.stageCode == PIPE_SCOPE_STAGE_CODE) {
                "Only a Pipe Scope stage can approve Pipe Scope"
            }
            require(stage.consultantStatus == STATUS_SUBMITTED) {
                "Pipe Scope must be submitted before it can be approved"
            }

            val approvedRows = when (stage.targetType) {
                TARGET_UNIT_FCU ->
                    structure.setFcuPipeScopeApproved(projectId, stage.targetId, true)
                TARGET_SERVICE_EQUIPMENT ->
                    structure.setEquipmentPipeScopeApproved(projectId, stage.targetId, true)
                else -> 0
            }
            check(approvedRows == 1) {
                "Pipe Scope target was not found in the selected project"
            }

            val updatedRows = stages.updateConsultantStatus(
                projectId = projectId,
                stageId = stageId,
                newConsultantStatus = STATUS_APPROVED,
                nowMillis = nowMillis
            )
            check(updatedRows == 1) { "Pipe Scope approval could not be saved" }

            logs.insertLog(
                ActivityLogEntity(
                    projectId = projectId,
                    actionType = "CONSULTANT_APPROVE",
                    affectedEntityType = "WORK_STAGE",
                    affectedEntityId = stage.id,
                    affectedCode = stage.targetCode,
                    details = "Approved Pipe Scope: ${stage.stageCode}",
                    timestampMillis = nowMillis
                )
            )
        }
    }

    private suspend fun requireValidTarget(stage: WorkStageEntity) {
        require(stage.targetId > 0L) { "Work stage target ID must be positive" }
        val project = database.projectDao().getProject(stage.projectId)
        require(project != null) { "Project not found" }
        require(project.projectCategory == stage.workCategory) {
            "Target category ${stage.workCategory} does not match project category ${project.projectCategory}"
        }
        val valid = when (stage.targetType) {
            TARGET_UNIT_FCU -> stage.workCategory == CATEGORY_RESIDENTIAL && structure.ownsUnitFcu(stage.projectId, stage.targetId)
            TARGET_UNIT -> stage.workCategory == CATEGORY_RESIDENTIAL && structure.ownsUnit(stage.projectId, stage.targetId)
            TARGET_SERVICE_ZONE -> stage.workCategory == CATEGORY_SERVICE && structure.ownsServiceZone(stage.projectId, stage.targetId)
            TARGET_SERVICE_EQUIPMENT -> stage.workCategory == CATEGORY_SERVICE && structure.ownsServiceEquipment(stage.projectId, stage.targetId)
            else -> false
        }
        require(valid) { "Work stage target ${stage.targetType}:${stage.targetId} does not exist in project ${stage.projectId} or does not match ${stage.workCategory}" }
    }
    companion object {
        private const val STATUS_COMPLETED = "COMPLETED"
        private val ALLOWED_TRANSITIONS = mapOf(
            "NOT_READY" to mapOf("READY" to "STAGE_READY"),
            "READY" to mapOf("IN_PROGRESS" to "STAGE_START"),
            "IN_PROGRESS" to mapOf("ON_HOLD" to "STAGE_HOLD", "COMPLETED" to "STAGE_COMPLETE"),
            "ON_HOLD" to mapOf("IN_PROGRESS" to "STAGE_RESUME")
        )
        private const val STATUS_SUBMITTED = "SUBMITTED"
        private const val STATUS_APPROVED = "APPROVED"
        private const val PIPE_SCOPE_STAGE_CODE = "PIPE_SCOPE"
        private const val TARGET_UNIT_FCU = "UNIT_FCU"
        private const val TARGET_SERVICE_EQUIPMENT = "SERVICE_EQUIPMENT"
        private const val TARGET_SERVICE_ZONE = "SERVICE_ZONE"
        private const val TARGET_UNIT = "UNIT"
        private const val CATEGORY_RESIDENTIAL = "RESIDENTIAL"
        private const val CATEGORY_SERVICE = "SERVICE"

        private val VALVE_PACKAGE_STAGE_CODES = setOf(
            "VALVE_PACKAGE_INSTALLATION",
            "VALVE_PACKAGE_PRESSURE_TEST"
        )
    }
}
