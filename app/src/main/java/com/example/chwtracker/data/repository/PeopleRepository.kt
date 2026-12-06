package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*

/** People and assignment operations cannot cross project boundaries. */
class PeopleRepository(private val database: ChwAppDatabase) {
    private val people get() = database.peopleDao()
    private val structure get() = database.structureDao()

    fun observeTeams(projectId: Long) = people.observeTeams(projectId)
    fun observeWorkers(projectId: Long) = people.observeWorkers(projectId)
    fun observeAssignments(projectId: Long) = people.observeAssignments(projectId)
    fun observeAssignmentsForWorker(projectId: Long, workerId: Long) =
        people.observeAssignmentsForWorker(projectId, workerId)

    private suspend fun requireProject(projectId: Long) {
        require(projectId > 0L && database.projectDao().projectExists(projectId)) { "Project not found" }
    }

    suspend fun addTeam(projectId: Long, team: TeamEntity): Long = database.withTransaction {
        requireProject(projectId); require(team.projectId == projectId)
        people.insertTeam(team)
    }

    suspend fun addWorker(projectId: Long, worker: WorkerEntity): Long = database.withTransaction {
        requireProject(projectId); require(worker.projectId == projectId)
        worker.teamId?.let { require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" } }
        people.insertWorker(worker)
    }

    suspend fun updateWorker(projectId: Long, worker: WorkerEntity) = database.withTransaction {
        requireProject(projectId); require(worker.projectId == projectId)
        require(people.ownsWorker(projectId, worker.id)) { "Worker belongs to another project or does not exist" }
        worker.teamId?.let { require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" } }
        people.updateWorker(worker)
    }

    suspend fun assignWorker(projectId: Long, assignment: WorkerAssignmentEntity): Long = database.withTransaction {
        requireProject(projectId); require(assignment.projectId == projectId)
        require(people.ownsWorker(projectId, assignment.workerId)) { "Worker belongs to another project or does not exist" }
        assignment.teamId?.let { require(people.ownsTeam(projectId, it)) { "Team belongs to another project or does not exist" } }
        assignment.workStageId?.let { require(people.ownsWorkStage(projectId, it)) { "Work stage belongs to another project or does not exist" } }
        people.insertAssignment(assignment)
    }
}
