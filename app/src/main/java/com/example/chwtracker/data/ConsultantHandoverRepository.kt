package com.example.chwtracker.data

data class UnitHandoverTracking(
    val pipeWorkItemId: Long,
    val pipeHistory: List<ConsultantHandoverEntity>,
    val fcuWorkItemIds: Map<Long, Long>,
    val fcuHistory: Map<Long, List<ConsultantHandoverEntity>>
)

/** Consultant handovers are immutable history entries; rejected items can be resubmitted. */
class ConsultantHandoverRepository(private val dao: ChwDao) {
    suspend fun load(locationId: Long): UnitHandoverTracking {
        val pipe = checkNotNull(dao.getPipeWorkItem(locationId)) {
            "Pipe work has not been initialized for this unit"
        }
        val fcuItems = dao.getWorkItemsForLocation(locationId)
            .filter { it.workType == WorkType.FCU && (it.fcuId != null || it.serviceEquipmentId != null) }
        val ids = fcuItems.associate { (it.fcuId ?: it.serviceEquipmentId!!) to it.id }
        return UnitHandoverTracking(
            pipeWorkItemId = pipe.id,
            pipeHistory = dao.getHandoversForWorkItem(pipe.id),
            fcuWorkItemIds = ids,
            fcuHistory = fcuItems.associate { item ->
                (item.fcuId ?: item.serviceEquipmentId!!) to dao.getHandoversForWorkItem(item.id)
            }
        )
    }

    suspend fun submit(workItemId: Long, kind: HandoverKind, at: Long, notes: String? = null) {
        dao.submitConsultantHandover(workItemId, kind, at, notes)
    }

    suspend fun decide(handoverId: Long, approved: Boolean, at: Long, notes: String? = null) {
        dao.decideConsultantHandover(handoverId, approved, at, notes)
    }
}
