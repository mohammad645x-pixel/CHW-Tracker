package com.example.chwtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AssignmentTimelineRulesTest {
    @Test
    fun nextAssignmentMayStartExactlyWhenPreviousOneEnds() {
        AssignmentTimelineRules.requireValidNewStart(startedAt = 200L, previousEndedAt = 200L)
    }

    @Test
    fun nextAssignmentMayStartAfterPreviousOneEnds() {
        AssignmentTimelineRules.requireValidNewStart(startedAt = 201L, previousEndedAt = 200L)
    }

    @Test
    fun overlappingAssignmentIsRejected() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            AssignmentTimelineRules.requireValidNewStart(startedAt = 199L, previousEndedAt = 200L)
        }
        assertEquals("New assignment cannot overlap or precede the previous assignment", error.message)
    }

    @Test
    fun negativeStartTimestampIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            AssignmentTimelineRules.requireValidNewStart(startedAt = -1L, previousEndedAt = null)
        }
    }

    @Test
    fun transferCannotPrecedeCurrentAssignment() {
        assertThrows(IllegalArgumentException::class.java) {
            AssignmentTimelineRules.requireValidTransfer(previousStartedAt = 300L, transferredAt = 299L)
        }
    }

    @Test
    fun transferAtCurrentStartIsAllowed() {
        AssignmentTimelineRules.requireValidTransfer(previousStartedAt = 300L, transferredAt = 300L)
    }
}
