package com.example.chwtracker.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chwtracker.BuildConfig

@Composable
fun DashboardScreen(snapshot: DashboardSnapshot) {
    val project = snapshot.project
    val stats = snapshot.stats
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Project overview", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                if (BuildConfig.BUILD_NUMBER == "LOCAL") "v${BuildConfig.VERSION_NAME} • #${BuildConfig.VERSION_CODE}"
                else "Build ${BuildConfig.BUILD_NUMBER} • v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(project?.projectCode ?: "No project selected", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (project == null) {
            SummaryCard("No active project", "Select or create a project to view its dashboard.")
            return@Column
        }
        SummaryCard("Work completion", "${stats.completedStages} of ${stats.totalStages} stages completed")
        LinearProgressIndicator(
            progress = { stats.completionPercent / 100f },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardMetricCard("Units", stats.units.toString(), Modifier.weight(1f))
            DashboardMetricCard("FCUs", stats.fcus.toString(), Modifier.weight(1f))
            DashboardMetricCard("Workers", stats.workers.toString(), Modifier.weight(1f))
        }
        Text("Work status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardMetricCard("Completed", stats.completedStages.toString(), Modifier.weight(1f))
            DashboardMetricCard("In progress", stats.inProgressStages.toString(), Modifier.weight(1f))
            DashboardMetricCard("On hold", stats.onHoldStages.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DashboardMetricCard("Ready", stats.readyStages.toString(), Modifier.weight(1f))
            DashboardMetricCard("Not ready", stats.pendingStages.toString(), Modifier.weight(1f))
        }
        Text("Project structure", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        SummaryCard("Residential", "${stats.towers} towers • ${stats.floors} floors • ${stats.units} units • ${stats.rooms} rooms")
        SummaryCard("Service", "${stats.serviceLevels} levels • ${stats.serviceZones} zones • ${stats.serviceEquipment} equipment")
        SummaryCard("Equipment", "${stats.fcus} FCUs • ${stats.serviceEquipment} service items")
        Text("People & execution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        SummaryCard("Workforce", "${stats.teams} teams • ${stats.workers} workers • ${stats.assignments} assignments")
        SummaryCard("Consultant", "${stats.submittedStages} submitted • ${stats.approvedStages} approved")
    }
}

@Composable
private fun SummaryCard(title: String, detail: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DashboardMetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
