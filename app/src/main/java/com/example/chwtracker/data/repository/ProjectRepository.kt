package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ProjectEntity

/** Project-scoped project lifecycle. No implicit/default project is created. */
class ProjectRepository(private val database: ChwAppDatabase) {
    fun observeProjects() = database.projectDao().observeAllProjects()
    fun observeProject(projectId: Long) = database.projectDao().observeProjectById(projectId)

    suspend fun create(project: ProjectEntity): Long = database.withTransaction {
        require(project.id == 0L) { "New projects must not reuse an existing ID" }
        database.projectDao().insertProject(project)
    }

    suspend fun update(projectId: Long, project: ProjectEntity) = database.withTransaction {
        require(projectId > 0L && project.id == projectId) { "Project ID mismatch" }
        require(database.structureDao().projectExists(projectId)) { "Project not found" }
        database.projectDao().updateProject(project)
    }

    suspend fun delete(projectId: Long) = database.withTransaction {
        require(database.structureDao().projectExists(projectId)) { "Project not found" }
        val current = database.projectDao().observeProjectById(projectId)
        // Deletion is explicit and relies on the declared project foreign-key cascades.
        database.projectDao().deleteProject(
            ProjectEntity(id = projectId, projectCode = "", projectName = "",
                createdAtMillis = 0L, updatedAtMillis = 0L)
        )
    }
}
