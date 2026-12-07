package com.example.chwtracker.data.repository

import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ActivityLogEntity
import com.example.chwtracker.data.local.entity.ProjectEntity

/** Project lifecycle boundary. Every mutation is atomic and no implicit project is created. */
class ProjectRepository(private val database: ChwAppDatabase) {
    fun observeProjects() = database.projectDao().observeAllProjects()
    fun observeProject(projectId: Long) = database.projectDao().observeProjectById(projectId)

    suspend fun create(project: ProjectEntity, nowMillis: Long = System.currentTimeMillis()): Long =
        database.withTransaction {
            require(project.id == 0L) { "New projects must not reuse an existing ID" }
            require(project.projectCode.isNotBlank()) { "Project code is required" }
            require(project.projectName.isNotBlank()) { "Project name is required" }
            require(project.projectCategory in setOf("RESIDENTIAL", "SERVICE")) { "Project category must be RESIDENTIAL or SERVICE" }
            val id = database.projectDao().insertProject(project)
            database.activityLogDao().insertLog(
                ActivityLogEntity(
                    projectId = id, actionType = "PROJECT_CREATE", affectedEntityType = "PROJECT",
                    affectedEntityId = id, affectedCode = project.projectCode,
                    details = "Project created", timestampMillis = nowMillis
                )
            )
            id
        }

    suspend fun update(
        projectId: Long, project: ProjectEntity, nowMillis: Long = System.currentTimeMillis()
    ) = database.withTransaction {
        require(projectId > 0L && project.id == projectId) { "Project ID mismatch" }
        require(database.projectDao().projectExists(projectId)) { "Project not found" }
        require(project.projectCategory in setOf("RESIDENTIAL", "SERVICE")) { "Project category must be RESIDENTIAL or SERVICE" }
        require(project.projectCode.isNotBlank() && project.projectName.isNotBlank()) {
            "Project code and name are required"
        }
        database.projectDao().updateProject(project)
        database.activityLogDao().insertLog(
            ActivityLogEntity(
                projectId = projectId, actionType = "PROJECT_UPDATE", affectedEntityType = "PROJECT",
                affectedEntityId = projectId, affectedCode = project.projectCode,
                details = "Project details updated", timestampMillis = nowMillis
            )
        )
    }

    suspend fun delete(projectId: Long, nowMillis: Long = System.currentTimeMillis()) = database.withTransaction {
        require(projectId > 0L) { "Project not found" }
        val project = database.projectDao().getProject(projectId)
            ?: throw IllegalArgumentException("Project not found")
        database.activityLogDao().insertLog(
            ActivityLogEntity(
                projectId = projectId, actionType = "PROJECT_DELETE",
                affectedEntityType = "PROJECT", affectedEntityId = projectId,
                affectedCode = project.projectCode,
                details = "Project deleted; related project data removed by cascade",
                timestampMillis = nowMillis
            )
        )
        check(database.projectDao().deleteProjectById(projectId) == 1) { "Project could not be deleted" }
    }
}
