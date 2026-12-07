package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*
import kotlinx.coroutines.flow.first

/** People and assignments are isolated by projectId at every read and write boundary. */
class PeopleRepository(private val database: ChwAppDatabase) {
    private val people get() = database.peopleDao()
    private val logs get() = database.activityLogDao()

    fun observeTeams(projectId: Long) = people.observeTeams(projectId)
    fun observeWorkers(projectId: Long) = people.observeWorkers(projectId)
    fun observeAssignments(projectId: Long) = people.observeAssignments(projectId)
    fun observeAttendance(projectId: Long, dateCode: String) = database.attendanceDao().observeForDate(projectId, dateCode)
    fun observeAssignmentsForWorker(projectId: Long, workerId: Long) =
        people.observeAssignmentsForWorker(projectId, workerId)

    private suspend fun requireProject(projectId: Long) {
        require(projectId > 0L && database.projectDao().projectExists(projectId)) { "Project not found" }
    }

    private suspend fun record(
        projectId: Long, action: String, type: String, id: Long, code: String, now: Long, details: String
    ) {
        logs.insertLog(
            ActivityLogEntity(
                projectId = projectId, actionType = action, affectedEntityType = type,
                affectedEntityId = id, affectedCode = code, details = details,
                timestampMillis = now
            )
        )
    }

    suspend fun addTeam(projectId: Long, team: TeamEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId)
            require(team.id == 0L && team.projectId == projectId)
            require(team.teamName.isNotBlank()) { "Team name is required" }
            val id = people.insertTeam(team)
            record(projectId, "TEAM_ADD", "TEAM", id, team.teamName, nowMillis, "Team created")
            id
        }

    suspend fun updateTeam(projectId: Long, team: TeamEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(team.projectId == projectId && people.ownsTeam(projectId, team.id)) {
                "Team belongs to another project or does not exist"
            }
            require(team.teamName.isNotBlank()) { "Team name is required" }
            people.updateTeam(team)
            record(projectId, "TEAM_EDIT", "TEAM", team.id, team.teamName, nowMillis, "Team details updated")
        }

    suspend fun addWorker(projectId: Long, worker: WorkerEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            requireProject(projectId)
            require(worker.id == 0L && worker.projectId == projectId)
            require(worker.fullName.isNotBlank() && worker.tradeRole.isNotBlank()) {
                "Worker name and trade role are required"
            }
            worker.teamId?.let {
                require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
            }
            val id = people.insertWorker(worker)
            record(projectId, "WORKER_ADD", "WORKER", id,
                worker.workerCode.ifBlank { worker.fullName }, nowMillis, "Worker added")
            id
        }

    /** Adds a validated worker batch atomically and writes one project-scoped audit event. */
    suspend fun addWorkersBulk(
        projectId: Long,
        names: List<String>,
        tradeRole: String,
        teamId: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = database.withTransaction {
        requireProject(projectId)
        val normalizedNames = names.map(String::trim).filter(String::isNotEmpty)
        require(normalizedNames.isNotEmpty()) { "Enter at least one worker name" }
        require(tradeRole.isNotBlank()) { "Worker role is required" }
        require(normalizedNames.size == normalizedNames.distinctBy { it.lowercase() }.size) {
            "The pasted list contains duplicate worker names"
        }
        val existingNames = people.findExistingWorkerNames(projectId, normalizedNames)
        require(existingNames.isEmpty()) {
            "These workers already exist in this project: ${existingNames.joinToString()}"
        }
        teamId?.let {
            require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
        }
        val now = nowMillis
        normalizedNames.forEach { name ->
            people.insertWorker(
                WorkerEntity(
                    projectId = projectId,
                    teamId = teamId,
                    fullName = name,
                    tradeRole = tradeRole.trim(),
                    createdAtMillis = now
                )
            )
        }
        logs.insertLog(
            ActivityLogEntity(
                projectId = projectId,
                actionType = "WORKERS_BULK_ADD",
                affectedEntityType = "WORKER",
                affectedEntityId = null,
                affectedCode = "${normalizedNames.size} workers",
                details = "Bulk added ${normalizedNames.size} workers; role: ${tradeRole.trim()}",
                timestampMillis = nowMillis
            )
        )
        normalizedNames.size
    }

    suspend fun updateWorker(projectId: Long, worker: WorkerEntity, nowMillis: Long = System.currentTimeMillis()) =
        database.withTransaction {
            requireProject(projectId)
            require(worker.projectId == projectId && people.ownsWorker(projectId, worker.id)) {
                "Worker belongs to another project or does not exist"
            }
            require(worker.fullName.isNotBlank() && worker.tradeRole.isNotBlank()) {
                "Worker name and trade role are required"
            }
            worker.teamId?.let {
                require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
            }
            people.updateWorker(worker)
            record(projectId, "WORKER_EDIT", "WORKER", worker.id,
                worker.workerCode.ifBlank { worker.fullName }, nowMillis, "Worker details updated")
        }

    suspend fun assignWorker(
        projectId: Long,
        assignment: WorkerAssignmentEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Long = database.withTransaction {
        requireProject(projectId)
        require(assignment.id == 0L && assignment.projectId == projectId)
        require(people.getWorker(projectId, assignment.workerId)?.isActive == true) {
            "Worker is inactive or belongs to another project"
        }
        assignment.teamId?.let {
            require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
        }
        assignment.workStageId?.let {
            require(people.ownsWorkStage(projectId, it)) { "Work stage belongs to another project or does not exist" }
        }
        require(database.attendanceDao().get(projectId, assignment.workerId, assignment.assignedDateCode)?.status !in setOf("ABSENT", "LEAVE")) {
            "Worker is marked absent or on leave for ${assignment.assignedDateCode}"
        }
        val current = people.getActiveAssignmentForDate(projectId, assignment.workerId, assignment.assignedDateCode)
        require(current == null) {
            "Worker is already assigned to ${current?.locationCode}. Use Reassign/Move to transfer the worker."
        }
        require(assignment.locationCode.isNotBlank() && assignment.assignedDateCode.isNotBlank()) {
            "Assignment location and date are required"
        }
        val id = people.insertAssignment(assignment)
        record(projectId, "WORKER_ASSIGN", "WORKER_ASSIGNMENT", id,
            assignment.locationCode, nowMillis, "Worker assignment created")
        id
    }

    /** Atomic multi-worker assignment through the single shared assignment table. */
    suspend fun assignWorkersBulk(
        projectId: Long, workerIds: List<Long>, teamId: Long?, category: String,
        location: String, stageId: Long, stageTitle: String, dateCode: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = database.withTransaction {
        requireProject(projectId)
        require(workerIds.isNotEmpty() && workerIds.distinct().size == workerIds.size) { "Select unique workers" }
        require(category.isNotBlank() && location.isNotBlank() && dateCode.isNotBlank()) { "Assignment details are required" }
        val destinationStage = database.workStageDao().getStage(projectId, stageId)
        require(destinationStage?.workCategory == category && destinationStage.targetCode == location) { "Assignment destination does not match the selected READY task" }
        require(people.ownsWorkStage(projectId, stageId)) { "Work stage belongs to another project" }
        require(destinationStage?.workStatus in setOf("READY", "IN_PROGRESS")) {
            "Workers can only be assigned to a READY or IN_PROGRESS task"
        }
        teamId?.let { require(people.ownsTeam(projectId, it)) { "Team belongs to another project" } }
        workerIds.forEach { workerId ->
            require(people.getWorker(projectId, workerId)?.isActive == true) { "Worker is inactive or belongs to another project" }
            require(database.attendanceDao().get(projectId, workerId, dateCode)?.status !in setOf("ABSENT", "LEAVE")) {
                "A selected worker is absent or on leave"
            }
            val current = people.getActiveAssignmentForDate(projectId, workerId, dateCode)
            require(current == null) {
                "Worker $workerId is already assigned to ${current?.locationCode}; move explicitly first"
            }
        }
        workerIds.forEach { workerId ->
            val id = people.insertAssignment(WorkerAssignmentEntity(
                projectId = projectId, workerId = workerId, teamId = teamId,
                workCategory = category, locationCode = location.trim(), workStageId = stageId,
                stageTitle = stageTitle, assignedDateCode = dateCode, status = "ACTIVE",
                createdAtMillis = nowMillis
            ))
            record(projectId, "WORKER_ASSIGN", "WORKER_ASSIGNMENT", id, location.trim(), nowMillis,
                "Assigned worker $workerId to $stageTitle")
        }
        workerIds.size
    }

    /** Explicitly moves an active same-day assignment, preserving its audit trail. */
    suspend fun reassignWorker(
        projectId: Long, workerId: Long, newAssignment: WorkerAssignmentEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): Long = database.withTransaction {
        requireProject(projectId)
        require(newAssignment.projectId == projectId && newAssignment.workerId == workerId)
        require(people.getWorker(projectId, workerId)?.isActive == true) { "Worker is inactive or belongs to another project" }
        require(newAssignment.locationCode.isNotBlank() && newAssignment.assignedDateCode.isNotBlank()) { "Move destination and date are required" }
        require(newAssignment.workStageId != null && people.ownsWorkStage(projectId, newAssignment.workStageId)) {
            "Select a READY or IN_PROGRESS task in the current project"
        }
        val destinationStage = database.workStageDao().getStage(projectId, newAssignment.workStageId)
        require(destinationStage != null &&
            destinationStage.workStatus in setOf("READY", "IN_PROGRESS") &&
            destinationStage.workCategory == newAssignment.workCategory &&
            destinationStage.targetCode == newAssignment.locationCode) {
            "Worker can only be moved to a READY or IN_PROGRESS task in the same work category"
        }
        require(database.attendanceDao().get(projectId, workerId, newAssignment.assignedDateCode)?.status !in setOf("ABSENT", "LEAVE")) {
            "Worker is absent or on leave"
        }
        val current = people.getActiveAssignmentForDate(projectId, workerId, newAssignment.assignedDateCode)
        current?.let {
            people.updateAssignment(it.copy(status = "REASSIGNED",
                notes = listOf(it.notes, "Moved to ${newAssignment.locationCode}").filter(String::isNotBlank).joinToString(" • ")))
        }
        val id = people.insertAssignment(newAssignment.copy(id = 0, status = "ACTIVE", createdAtMillis = nowMillis))
        record(projectId, "WORKER_REASSIGN", "WORKER_ASSIGNMENT", id, newAssignment.locationCode, nowMillis,
            "Moved worker $workerId from ${current?.locationCode ?: "unassigned"} to ${newAssignment.locationCode}")
        id
    }

    /** Yesterday's assignments are copied only for workers not marked ABSENT/LEAVE today. */
    suspend fun copyYesterdayAssignments(
        projectId: Long, yesterday: String, today: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = database.withTransaction {
        requireProject(projectId)
        val records = people.observeAssignments(projectId).first()
            .filter { it.assignedDateCode == yesterday && it.status == "ACTIVE" }
        val eligible = records.distinctBy { it.workerId }.filter { assignment ->
            people.getWorker(projectId, assignment.workerId)?.isActive == true &&
                database.attendanceDao().get(projectId, assignment.workerId, today)?.status !in setOf("ABSENT", "LEAVE") &&
                people.getActiveAssignmentForDate(projectId, assignment.workerId, today) == null
        }
        eligible.forEach { old ->
            val id = people.insertAssignment(old.copy(id = 0, assignedDateCode = today, createdAtMillis = nowMillis))
            record(projectId, "WORKER_ASSIGN", "WORKER_ASSIGNMENT", id, old.locationCode, nowMillis,
                "Copied yesterday assignment for worker ${old.workerId}")
        }
        eligible.size
    }

    suspend fun updateAssignment(
        projectId: Long,
        assignment: WorkerAssignmentEntity,
        nowMillis: Long = System.currentTimeMillis()
    ) = database.withTransaction {
        requireProject(projectId)
        val existing = people.getAssignment(projectId, assignment.id)
            ?: throw IllegalArgumentException("Assignment not found")
        require(assignment.projectId == projectId && assignment.id == existing.id) {
            "Assignment belongs to another project or does not exist"
        }
        require(existing.status != "ACTIVE" || assignment.status != "ACTIVE" ||
            (assignment.locationCode == existing.locationCode && assignment.assignedDateCode == existing.assignedDateCode)) {
            "Use Reassign/Move to change an active worker's location or date"
        }
        require(people.ownsWorker(projectId, assignment.workerId)) {
            "Worker belongs to another project or does not exist"
        }
        assignment.teamId?.let {
            require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
        }
        assignment.workStageId?.let {
            require(people.ownsWorkStage(projectId, it)) { "Work stage belongs to another project or does not exist" }
        }
        require(database.attendanceDao().get(projectId, assignment.workerId, assignment.assignedDateCode)?.status !in setOf("ABSENT", "LEAVE")) { "Worker is absent or on leave" }
        val conflict = people.getActiveAssignmentForDate(projectId, assignment.workerId, assignment.assignedDateCode)
        require(conflict == null || conflict.id == assignment.id) { "Worker is already assigned to ${conflict?.locationCode}; use Reassign/Move" }
        require(assignment.workCategory.isNotBlank() && assignment.locationCode.isNotBlank() &&
            assignment.assignedDateCode.isNotBlank() && assignment.status.isNotBlank()) {
            "Assignment category, location, date and status are required"
        }
        people.updateAssignment(assignment)
        record(projectId, "WORKER_ASSIGNMENT_EDIT", "WORKER_ASSIGNMENT", assignment.id,
            assignment.locationCode, nowMillis, "Worker assignment updated")
    }

    suspend fun deleteTeam(projectId: Long, teamId: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val team = people.getTeam(projectId, teamId) ?: throw IllegalArgumentException("Team not found")
        val detachedWorkers = people.clearWorkersTeam(projectId, teamId)
        val detachedAssignments = people.clearAssignmentsTeam(projectId, teamId)
        check(people.deleteTeam(projectId, teamId) == 1)
        record(projectId, "TEAM_DELETE", "TEAM", teamId, team.teamName, nowMillis, "Team deleted; detached $detachedWorkers workers and $detachedAssignments assignments")
    }

    suspend fun deleteWorker(projectId: Long, workerId: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val worker = people.getWorker(projectId, workerId) ?: throw IllegalArgumentException("Worker not found")
        val assignments = people.getAssignmentsForWorker(projectId, workerId)
        assignments.forEach { assignment ->
            record(projectId, "WORKER_ASSIGNMENT_DELETE", "WORKER_ASSIGNMENT", assignment.id, assignment.locationCode, nowMillis, "Assignment removed with worker ${worker.fullName}")
        }
        check(people.deleteWorker(projectId, workerId) == 1)
        record(projectId, "WORKER_DELETE", "WORKER", workerId, worker.workerCode.ifBlank { worker.fullName }, nowMillis, "Worker deleted; ${assignments.size} assignments removed")
    }

    suspend fun deleteAssignment(projectId: Long, assignmentId: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        requireProject(projectId); val assignment = people.getAssignment(projectId, assignmentId) ?: throw IllegalArgumentException("Assignment not found")
        check(people.deleteAssignment(projectId, assignmentId) == 1)
        record(projectId, "WORKER_ASSIGNMENT_DELETE", "WORKER_ASSIGNMENT", assignmentId, assignment.locationCode, nowMillis, "Worker assignment deleted")
    }
}

