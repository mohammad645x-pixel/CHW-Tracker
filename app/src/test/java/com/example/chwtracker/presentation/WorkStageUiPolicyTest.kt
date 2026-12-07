package com.example.chwtracker.presentation

import com.example.chwtracker.data.local.entity.ServiceEquipmentEntity
import com.example.chwtracker.data.local.entity.UnitFcuEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkStageUiPolicyTest {
    @Test
    fun assignmentActionIsAvailableForReadyAndInProgressOnly() {
        assertTrue(canAssignWorkersToStage("READY"))
        assertTrue(canAssignWorkersToStage("IN_PROGRESS"))
        assertFalse(canAssignWorkersToStage("NOT_READY"))
        assertFalse(canAssignWorkersToStage("ON_HOLD"))
        assertFalse(canAssignWorkersToStage("COMPLETED"))
    }

    @Test
    fun valvePackageButtonRequiresApprovalOnTheSameStructuralTarget() {
        val fcus = listOf(
            UnitFcuEntity(id = 11, projectId = 1, unitId = 4, fcuCode = "FCU-11", pipeScopeApproved = false),
            UnitFcuEntity(id = 12, projectId = 1, unitId = 4, fcuCode = "FCU-12", pipeScopeApproved = true)
        )
        val equipment = listOf(
            ServiceEquipmentEntity(id = 21, projectId = 2, serviceZoneId = 8, equipmentCode = "VP-21",
                equipmentType = "VALVE_STATION", pipeScopeApproved = false)
        )

        assertFalse(canSubmitValvePackage("UNIT_FCU", 11, fcus, equipment))
        assertFalse(canSubmitValvePackage("UNIT_FCU", 99, fcus, equipment))
        assertTrue(canSubmitValvePackage("UNIT_FCU", 12, fcus, equipment))
        assertFalse(canSubmitValvePackage("SERVICE_EQUIPMENT", 21, fcus, equipment))
        assertFalse(canSubmitValvePackage("SERVICE_ZONE", 21, fcus, equipment))
    }
}
