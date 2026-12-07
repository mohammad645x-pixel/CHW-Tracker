package com.example.chwtracker.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun DailyReportScreen(
    projectName: String?,
    reportPath: String?,
    isGenerating: Boolean,
    onGenerate: () -> Unit,
    onShare: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Reports & exports", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(projectName ?: "Select a project first", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Daily project report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Generate an English PDF containing project details, live project-scoped dashboard totals, work-stage progress and the selected project's activity for today.")
                Button(
                    onClick = onGenerate,
                    enabled = projectName != null && !isGenerating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isGenerating) "Generating report…" else "Generate daily PDF")
                }
                if (!reportPath.isNullOrBlank()) {
                    val file = File(reportPath)
                    Text(
                        if (file.exists()) "Saved locally: ${file.name}" else "The previous report file is no longer available",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = { onShare(reportPath) },
                        enabled = file.exists(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export / share PDF") }
                }
            }
        }
        Text(
            "Reports are generated and stored on this device. No cloud service or network connection is used.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
