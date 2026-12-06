package com.example.chwtracker.domain

import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity

/**
 * Pure business rules shared by UI/repository code and JVM tests.
 * Persistence must execute the returned stage update and log insert in one Room transaction.
 */
object WorkflowRules {
    const val VALVE_PACKAGE_INSTALLATION = "VALVE_PACKAGE_INSTALLATION"
    const val VALVE_PACKAGE_PRESSURE_TEST = "VALVE_PACKAGE_PRESSURE_TEST"

    fun stagesForProject(
        allStages: List<WorkStageEntity>,
        projectId: Long
    ): List<WorkStageEntity> = allStages.filter { it.projectId == projectId }

    data class ReopenResult(
        val updatedStage: WorkStageEntity,
        val activityLog: ActivityLogEntity
    )

    fun reopenCompletedStage(
        stage: WorkStageEntity,
        nowMillis: Long
    ): ReopenResult {
        require(stage.workStatus == "COMPLETED") {
            "Only a completed stage can be reopened"
        }

        val updated = stage.copy(
            workStatus = "IN_PROGRESS",
            completedAtMillis = null,
            updatedAtMillis = nowMillis
        )
        val log = ActivityLogEntity(
            projectId = stage.projectId,
            actionType = "STAGE_REOPEN",
            affectedEntityType = "WORK_STAGE",
            affectedEntityId = stage.id,
            affectedCode = stage.targetCode,
            details = "Reopened stage: ${stage.stageCode}",
            timestampMillis = nowMillis
        )
        return ReopenResult(updated, log)
    }

    fun canSubmitValvePackageToConsultant(
        stageCode: String,
        pipeScopeApproved: Boolean
    ): Boolean {
        val isValvePackage = stageCode == VALVE_PACKAGE_INSTALLATION ||
            stageCode == VALVE_PACKAGE_PRESSURE_TEST
        return !isValvePackage || pipeScopeApproved
    }
}
