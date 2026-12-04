package com.example.chwtracker.data.importing

import com.example.chwtracker.data.ChwDao

data class ProjectImportCommitResult(
    val projectId: Long,
    val projectCode: String,
    val projectName: String
)

/**
 * Coordinates validation, preview, and atomic project import/update transactions.
 */
class ProjectImportRepository(
    private val dao: ChwDao,
    private val validator: ProjectImportValidator = ProjectImportValidator()
) {

    suspend fun previewUpdate(draft: ProjectImportDraft): ProjectImportUpdatePreview {
        val validation = validator.validate(draft)
        require(validation.isValid) { "Workbook contains " + validation.errors.size + " blocking validation error(s)." }
        return dao.previewExistingProjectUpdate(draft)
    }

    suspend fun updateExistingProject(
        draft: ProjectImportDraft,
        updatedAt: Long,
        confirmedEquipmentMoves: List<String>
    ): ProjectImportCommitResult {
        val validation = validator.validate(draft)
        require(validation.isValid) { "Workbook contains " + validation.errors.size + " blocking validation error(s); no data was written." }
        val projectId = dao.updateExistingProjectFromWorkbook(draft, updatedAt, confirmedEquipmentMoves)
        return ProjectImportCommitResult(projectId, draft.projectCode.trim(), draft.projectName.trim())
    }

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
