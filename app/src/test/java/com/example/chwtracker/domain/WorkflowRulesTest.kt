package com.example.chwtracker.domain

import com.example.chwtracker.data.local.entity.WorkStageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowRulesTest {
    private fun stage(
        id: Long,
        projectId: Long,
        status: String = "IN_PROGRESS",
        completedAt: Long? = null,
        stageCode: String = "FCU_INSTALLATION"
    ) = WorkStageEntity(
        id = id,
        projectId = projectId,
        workCategory = "SERVICE",
        targetType = "SERVICE_EQUIPMENT",
        targetId = 10,
        targetCode = "GF-PART-01",
        stageOrder = 1,
        stageCode = stageCode,
        stageTitle = "Test stage",
        workStatus = status,
        completedAtMillis = completedAt,
        updatedAtMillis = 1L
    )

    @Test
    fun stagesAreStrictlyScopedToRequestedProject() {
        val stages = listOf(stage(1, 100), stage(2, 200), stage(3, 100))
        val scoped = WorkflowRules.stagesForProject(stages, 100)

        assertEquals(listOf(1L, 3L), scoped.map { it.id })
        assertTrue(scoped.all { it.projectId == 100L })
    }

    @Test
    fun reopeningCompletedStageClearsCompletionAndCreatesProjectScopedLog() {
        val completed = stage(
            id = 55,
            projectId = 100,
            status = "COMPLETED",
            completedAt = 900L
        )

        val result = WorkflowRules.reopenCompletedStage(completed, 1_000L)

        assertEquals("IN_PROGRESS", result.updatedStage.workStatus)
        assertNull(result.updatedStage.completedAtMillis)
        assertEquals(1_000L, result.updatedStage.updatedAtMillis)
        assertEquals("STAGE_REOPEN", result.activityLog.actionType)
        assertEquals(100L, result.activityLog.projectId)
        assertEquals(55L, result.activityLog.affectedEntityId)
        assertEquals(1_000L, result.activityLog.timestampMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun reopeningNonCompletedStageIsRejected() {
        WorkflowRules.reopenCompletedStage(stage(1, 100), 1_000L)
    }

    @Test
    fun valvePackageCannotBeSubmittedBeforePipeScopeApproval() {
        assertFalse(
            WorkflowRules.canSubmitValvePackageToConsultant(
                WorkflowRules.VALVE_PACKAGE_INSTALLATION,
                pipeScopeApproved = false
            )
        )
        assertFalse(
            WorkflowRules.canSubmitValvePackageToConsultant(
                WorkflowRules.VALVE_PACKAGE_PRESSURE_TEST,
                pipeScopeApproved = false
            )
        )
        assertTrue(
            WorkflowRules.canSubmitValvePackageToConsultant(
                WorkflowRules.VALVE_PACKAGE_INSTALLATION,
                pipeScopeApproved = true
            )
        )
    }

    @Test
    fun nonValveStagesAreNotBlockedByValvePackageGate() {
        assertTrue(
            WorkflowRules.canSubmitValvePackageToConsultant(
                "PIPE_SCOPE",
                pipeScopeApproved = false
            )
        )
    }
}
