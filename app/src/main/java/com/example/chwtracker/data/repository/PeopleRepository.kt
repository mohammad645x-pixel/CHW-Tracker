package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*

/** People and assignments are isolated by projectId at every read and write boundary. */
class PeopleRepository(private val database: ChwAppDatabase) {
    private val people get() = database.peopleDao()
    private val logs get() = database.activityLogDao()

    fun observeTeams(projectId: Long) = people.observeTeams(projectId)
    fun observeWorkers(projectId: Long) = people.observeWorkers(projectId)
    fun observeAssignments(projectId: Long) = people.observeAssignments(projectId)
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
        require(people.ownsWorker(projectId, assignment.workerId)) {
            "Worker belongs to another project or does not exist"
        }
        assignment.teamId?.let {
            require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
        }
        assignment.workStageId?.let {
            require(people.ownsWorkStage(projectId, it)) { "Work stage belongs to another project or does not exist" }
        }
        require(assignment.locationCode.isNotBlank() && assignment.assignedDateCode.isNotBlank()) {
            "Assignment location and date are required"
        }
        val id = people.insertAssignment(assignment)
        record(projectId, "WORKER_ASSIGN", "WORKER_ASSIGNMENT", id,
            assignment.locationCode, nowMillis, "Worker assignment created")
        id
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
        require(people.ownsWorker(projectId, assignment.workerId)) {
            "Worker belongs to another project or does not exist"
        }
        assignment.teamId?.let {
            require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" }
        }
        assignment.workStageId?.let {
            require(people.ownsWorkStage(projectId, it)) { "Work stage belongs to another project or does not exist" }
        }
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

