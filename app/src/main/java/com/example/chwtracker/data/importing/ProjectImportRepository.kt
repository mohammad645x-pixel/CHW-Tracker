package com.example.chwtracker.data.importing

import com.example.chwtracker.data.ChwDao

data class ProjectImportCommitResult(
    val projectId: Long,
    val projectCode: String,
    val projectName: String
)

/**
 * Coordinates validation and the single Room transaction for a new project import.
 * Update mode is intentionally not exposed until its history-safe diff workflow exists.
 */
class ProjectImportRepository(
    private val dao: ChwDao,
    private val validator: ProjectImportValidator = ProjectImportValidator()
) {
    suspend fun importNewProject(draft: ProjectImportDraft, importedAt: Long): ProjectImportCommitResult {
        val validation = validator.validate(draft)
        require(validation.isValid) {
            "Workbook contains ${validation.errors.size} blocking validation error(s); no data was written."
        }
        val projectId = dao.importNewProject(draft, importedAt)
        return ProjectImportCommitResult(
            projectId = projectId,
            projectCode = draft.projectCode.trim(),
            projectName = draft.projectName.trim()
        )
    }
}
