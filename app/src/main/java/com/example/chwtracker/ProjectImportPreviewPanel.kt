package com.example.chwtracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.importing.ImportIssueSeverity
import com.example.chwtracker.data.importing.ProjectImportDraft
import com.example.chwtracker.data.importing.ProjectImportValidationResult
import com.example.chwtracker.data.ChwDatabaseProvider
import com.example.chwtracker.data.importing.ProjectImportRepository
import com.example.chwtracker.data.importing.ProjectImportValidator
import com.example.chwtracker.data.importing.XlsxProjectWorkbookReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ProjectImportPreview(
    val draft: ProjectImportDraft,
    val validation: ProjectImportValidationResult
)

@Composable
fun ProjectImportPreviewPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<ProjectImportPreview?>(null) }
    var errorMessage by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                errorMessage = ""
                successMessage = ""
                try {
                    val result = withContext(Dispatchers.IO) {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: error("Could not open the selected workbook.")
                        stream.use {
                            val draft = XlsxProjectWorkbookReader().read(it)
                            ProjectImportPreview(draft, ProjectImportValidator().validate(draft))
                        }
                    }
                    preview = result
                } catch (error: Throwable) {
                    preview = null
                    errorMessage = error.message ?: "Workbook could not be read."
                } finally {
                    busy = false
                }
            }
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Excel Project Workbook", style = MaterialTheme.typography.titleMedium)
            Text(
                "Select a CHW Tracker .xlsx workbook to read it safely and preview row validation. This step does not write to the project database.",
                style = MaterialTheme.typography.bodySmall
            )
            Button(
                enabled = !busy,
                onClick = {
                    picker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                }
            ) { Text(if (busy) "Reading workbook…" else "Choose .xlsx workbook") }

            if (successMessage.isNotBlank()) {
                Text(successMessage, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }

            if (errorMessage.isNotBlank()) {
                Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            preview?.let { result ->
                val draft = result.draft
                val validation = result.validation
                Text(draft.projectName + " · " + draft.projectCode, style = MaterialTheme.typography.titleSmall)
                Text(
                    "Service levels: " + draft.serviceLevels.size +
                        " · Parts: " + draft.serviceZones.size +
                        " · Towers: " + draft.towers.size +
                        " · Floors: " + draft.floors.size +
                        " · Units: " + draft.units.size +
                        " · Unit FCUs: " + draft.unitFcus.size +
                        " · Service equipment: " + draft.serviceEquipment.size,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Validation: " + validation.errors.size + " errors · " + validation.warnings.size + " warnings",
                    color = if (validation.isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge
                )
                validation.issues.take(20).forEach { issue ->
                    val rowText = issue.excelRow?.let { " · row " + it }.orEmpty()
                    Text(
                        issue.severity.name + " · " + issue.sheet + rowText + " · " + issue.message,
                        color = if (issue.severity == ImportIssueSeverity.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (validation.issues.size > 20) {
                    Text("Showing first 20 of " + validation.issues.size + " validation issues.", style = MaterialTheme.typography.bodySmall)
                }
                if (validation.isValid) {
                    Text(
                        "Validation passed. Import New Project will create the complete project in one database transaction. Existing-project update is not enabled until its history-safe preview is implemented.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                errorMessage = ""
                                successMessage = ""
                                try {
                                    val result = withContext(Dispatchers.IO) {
                                        val dao = ChwDatabaseProvider.get(context).chwDao()
                                        ProjectImportRepository(dao).importNewProject(draft, System.currentTimeMillis())
                                    }
                                    successMessage = "Project " + result.projectName + " (" + result.projectCode + ") imported successfully."
                                } catch (error: Throwable) {
                                    errorMessage = error.message ?: "Project import failed. No partial import was committed."
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    ) { Text(if (busy) "Importing…" else "Import New Project") }
                }
            }
        }
    }
}
