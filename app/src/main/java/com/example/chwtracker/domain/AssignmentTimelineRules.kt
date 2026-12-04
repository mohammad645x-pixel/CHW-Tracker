package com.example.chwtracker.domain

/**
 * Enforces non-overlapping, half-open worker intervals: the next interval may
 * start exactly when the previous interval ends, but never before it.
 */
object AssignmentTimelineRules {
    fun requireValidNewStart(startedAt: Long, previousEndedAt: Long?) {
        require(startedAt >= 0) { "Assignment start time cannot be negative" }
        require(previousEndedAt == null || startedAt >= previousEndedAt) {
            "New assignment cannot overlap or precede the previous assignment"
        }
    }

    fun requireValidTransfer(previousStartedAt: Long, transferredAt: Long) {
        require(previousStartedAt >= 0 && transferredAt >= 0) { "Assignment timestamps cannot be negative" }
        require(transferredAt >= previousStartedAt) {
            "Transfer time cannot precede the active assignment"
        }
    }
}
