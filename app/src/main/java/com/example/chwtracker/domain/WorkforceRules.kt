package com.example.chwtracker.domain

/**
 * Pure validation rules for the single-operator workforce workflow.
 * IDs are normalized before persistence; timestamps are epoch milliseconds.
 */
object WorkforceRules {
    fun normalizeWorkerCode(value: String): String {
        val normalized = value.trim().uppercase(java.util.Locale.ROOT)
        require(normalized.isNotEmpty()) { "Worker ID is required" }
        require(normalized.length <= 40) { "Worker ID must be 40 characters or fewer" }
        require(normalized.all { it.isLetterOrDigit() || it in "-_." }) {
            "Worker ID may contain letters, numbers, hyphens, underscores and periods only"
        }
        return normalized
    }

    fun validateWorkerName(value: String): String {
        val name = value.trim().replace(Regex("\\s+"), " ")
        require(name.isNotEmpty()) { "Worker name is required" }
        require(name.length <= 120) { "Worker name must be 120 characters or fewer" }
        return name
    }

    fun validateTeamName(value: String): String {
        val name = value.trim().replace(Regex("\\s+"), " ")
        require(name.isNotEmpty()) { "Team name is required" }
        require(name.length <= 80) { "Team name must be 80 characters or fewer" }
        return name
    }

    fun validateTimestamp(timestamp: Long) {
        require(timestamp >= 0) { "Timestamp cannot be negative" }
    }

    fun validateAttendanceDate(date: String) {
        require(Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(date)) {
            "Work date must use yyyy-MM-dd format"
        }
        try {
            java.time.LocalDate.parse(date)
        } catch (_: java.time.DateTimeException) {
            throw IllegalArgumentException("Work date is not a valid calendar date")
        }
    }

    fun requireUniqueWorkerIds(workerIds: List<Long>) {
        require(workerIds.all { it > 0 }) { "Worker IDs must be valid" }
        require(workerIds.distinct().size == workerIds.size) { "A worker can appear only once in a work group" }
    }

    fun requireGroupMembersNotEmpty(workerIds: List<Long>) {
        requireUniqueWorkerIds(workerIds)
        require(workerIds.isNotEmpty()) { "A temporary work group must contain at least one worker" }
    }
}
