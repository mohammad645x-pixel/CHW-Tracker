package com.example.chwtracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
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
import com.example.chwtracker.data.importing.ProjectImportUpdatePreview
import com.example.chwtracker.data.importing.XlsxProjectWorkbookReader
import com.example.chwtracker.data.importing.XlsxProjectWorkbookTemplateWriter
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
    var importMode by remember { mutableStateOf("NEW") }
    var updatePreview by remember { mutableStateOf<ProjectImportUpdatePreview?>(null) }
    var confirmMoves by remember { mutableStateOf(false) }

    val templateSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                errorMessage = ""
                successMessage = ""
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Could not create the selected template file.")
                        output.use { XlsxProjectWorkbookTemplateWriter().write(it) }
                    }
                    successMessage = "Blank CHW Tracker Excel template saved successfully."
                } catch (error: Throwable) {
                    errorMessage = error.message ?: "Could not generate the Excel template."
                } finally {
                    busy = false
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                errorMessage = ""
                successMessage = ""
                updatePreview = null
                confirmMoves = false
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
                "Select a CHW Tracker .xlsx workbook to validate it, preview changes, then explicitly import a new project or update an existing one.",
                style = MaterialTheme.typography.bodySmall
            )
            Button(
                enabled = !busy,
                onClick = {
                    picker.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                }
            ) { Text(if (busy) "Reading workbook…" else "Choose .xlsx workbook") }
            Button(
                enabled = !busy,
                onClick = { templateSaver.launch("CHW_Tracker_Project_Template.xlsx") }
            ) { Text(if (busy) "Working…" else "Download Blank Excel Template") }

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
                    Text("Choose how this workbook should be applied:", style = MaterialTheme.typography.bodySmall)
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = importMode == "NEW", onClick = { importMode = "NEW"; updatePreview = null; confirmMoves = false })
                        Text("New Project")
                        RadioButton(selected = importMode == "UPDATE", onClick = { importMode = "UPDATE"; updatePreview = null; confirmMoves = false })
                        Text("Update Existing")
                    }
                    if (importMode == "NEW") {
                        Text(
                            "Creates a new project in one database transaction. Existing records are not modified.",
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
                    } else {
                        Text(
                            "Update matches the existing project by ProjectCode. Missing workbook rows are preserved and never deleted.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    errorMessage = ""
                                    updatePreview = null
                                    confirmMoves = false
                                    try {
                                        updatePreview = withContext(Dispatchers.IO) {
                                            val dao = ChwDatabaseProvider.get(context).chwDao()
                                            ProjectImportRepository(dao).previewUpdate(draft)
                                        }
                                    } catch (error: Throwable) {
                                        errorMessage = error.message ?: "Could not prepare update preview."
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        ) { Text(if (busy) "Preparing preview…" else "Preview Existing Project Update") }

                        updatePreview?.let { diff ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("Update preview · " + diff.existingProjectName + " → " + diff.incomingProjectName, style = MaterialTheme.typography.titleSmall)
                                    Text("New levels: " + diff.newServiceLevels + " · New Parts: " + diff.newServiceZones + " · New towers: " + diff.newTowers + " · New floors: " + diff.newFloors, style = MaterialTheme.typography.bodySmall)
                                    Text("New units: " + diff.newUnits + " · New FCUs: " + diff.newUnitFcus + " · New service equipment: " + diff.newServiceEquipment, style = MaterialTheme.typography.bodySmall)
                                    if (diff.equipmentMoves.isNotEmpty()) {
                                        Text("Equipment location changes:", style = MaterialTheme.typography.labelLarge)
                                        diff.equipmentMoves.forEach { Text("• " + it, style = MaterialTheme.typography.bodySmall) }
                                        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                            Checkbox(checked = confirmMoves, onCheckedChange = { confirmMoves = it })
                                            Text("I confirm these equipment moves and their history will be retained.")
                                        }
                                    } else {
                                        Text("No equipment moves detected.", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "Existing FCU identities are retained; FCU additions are blocked when that unit has execution history. Omitted rows are never deleted. Equipment type changes with execution history are blocked.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Button(
                                        enabled = !busy && (diff.equipmentMoves.isEmpty() || confirmMoves),
                                        onClick = {
                                            scope.launch {
                                                busy = true
                                                errorMessage = ""
                                                successMessage = ""
                                                try {
                                                    val result = withContext(Dispatchers.IO) {
                                                        val dao = ChwDatabaseProvider.get(context).chwDao()
                                                        ProjectImportRepository(dao).updateExistingProject(draft, System.currentTimeMillis(), diff.equipmentMoves)
                                                    }
                                                    successMessage = "Project " + result.projectName + " (" + result.projectCode + ") updated successfully."
                                                    updatePreview = null
                                                } catch (error: Throwable) {
                                                    errorMessage = error.message ?: "Project update failed. No partial changes were committed."
                                                } finally {
                                                    busy = false
                                                }
                                            }
                                        }
                                    ) { Text(if (busy) "Updating…" else "Apply Project Update") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
