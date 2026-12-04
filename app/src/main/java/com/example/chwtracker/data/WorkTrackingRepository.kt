package com.example.chwtracker.data

data class UnitWorkTracking(
    val pipeStages: List<WorkStageExecutionEntity>,
    val fcuStages: Map<Long, List<WorkStageExecutionEntity>>,
    val fcuLabels: Map<Long, String>
)

/**
 * Initializes and reads the independent pipe and FCU work streams for one location.
 * Stage completion is always an explicit supervisor action.
 */
class WorkTrackingRepository(private val dao: ChwDao) {
    companion object {
        val PIPE_STAGES = listOf(
            "Support Installation",
            "Pipe Installation",
            "Pipe Painting",
            "Pipe Pressure Test",
            "Pipe Consultant Inspection / Handover",
            "Pipe Insulation"
        )

        val FCU_STAGES = listOf(
            "FCU Installation",
            "Valve Package Installation",
            "Valve Package Pressure Test",
            "FCU Painting",
            "FCU Insulation"
        )
    }

    suspend fun load(locationId: Long, now: Long): UnitWorkTracking {
        require(locationId > 0) { "A valid unit is required" }
        val configuration = checkNotNull(dao.getUnitConfiguration(locationId)) {
            "Configure the unit rooms and FCUs before starting work tracking"
        }
        val pipeWorkId = dao.ensureWorkItem(
            locationId = locationId,
            workType = WorkType.PIPE,
            fcuId = null,
            scopeKey = "PIPE_MAIN",
            stageKeys = PIPE_STAGES,
            createdAt = now
        )
        val pipeStages = dao.getWorkStages(pipeWorkId)
        val fcus = dao.getUnitFcus(configuration.id)
        val fcuStages = fcus.associate { fcu ->
            val workId = dao.ensureWorkItem(
                locationId = locationId,
                workType = WorkType.FCU,
                fcuId = fcu.id,
                scopeKey = "FCU_${fcu.id}",
                stageKeys = FCU_STAGES,
                createdAt = now
            )
            fcu.id to dao.getWorkStages(workId)
        }
        return UnitWorkTracking(pipeStages, fcuStages, fcus.associate { it.id to it.label })
    }

    suspend fun updateStage(stage: WorkStageExecutionEntity, status: ExecutionStatus, changedAt: Long) {
        require(changedAt >= 0) { "Change time cannot be negative" }
        dao.setWorkStageStatus(stage.workItemId, stage.stageKey, status, changedAt)
    }
}
