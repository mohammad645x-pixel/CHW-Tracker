package com.example.chwtracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.ProjectDirectoryRow
import java.text.DateFormat
import java.util.Date

@Composable
fun ProjectDirectoryPanel(dao: ChwDao, onProjectSelected: (ProjectDirectoryRow) -> Unit) {
    var projects by remember { mutableStateOf<List<ProjectDirectoryRow>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dao) {
        loading = true
        try {
            projects = dao.getActiveProjects()
            error = null
        } catch (failure: Exception) {
            error = failure.message ?: "Could not load projects"
        } finally {
            loading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Projects", style = MaterialTheme.typography.titleLarge)
        Text(
            "Imported projects saved on this device",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            loading -> Text("Loading projects…", style = MaterialTheme.typography.bodyMedium)
            error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            projects.isEmpty() -> Card(Modifier.fillMaxWidth()) {
                Text(
                    "No projects have been imported yet. Import a valid Excel workbook below.",
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            else -> projects.forEach { project ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onProjectSelected(project) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(project.name, style = MaterialTheme.typography.titleMedium)
                            Text("Project code: ${project.projectCode}", style = MaterialTheme.typography.bodySmall)
                            if (project.description.isNotBlank()) {
                                Text(project.description, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "Added ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(project.createdAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
