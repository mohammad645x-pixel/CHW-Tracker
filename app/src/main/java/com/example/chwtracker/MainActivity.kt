package com.example.chwtracker

import com.example.chwtracker.ui.WorkforceScreen

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChwTrackerApp() }
    }
}

private data class AppDestination(val title: String, val icon: ImageVector, val description: String)

private val destinations = listOf(
    AppDestination("Dashboard", Icons.Default.Dashboard, "Project overview and progress"),
    AppDestination("Units", Icons.Default.Domain, "Residential apartments and townhouses"),
    AppDestination("Service", Icons.Default.Build, "Service equipment and Part/Zone tracking"),
    AppDestination("Workforce", Icons.Default.Groups, "Workers, teams and daily attendance"),
    AppDestination("Floors", Icons.Default.Assignment, "Floor and apartment matrix"),
    AppDestination("Reports", Icons.Default.PictureAsPdf, "PDF report preparation")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChwTrackerApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("CHW Tracker", fontWeight = FontWeight.Bold)
                        Text("Site progress management", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                })
            },
            bottomBar = {
                NavigationBar {
                    destinations.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(destination.icon, contentDescription = destination.title) },
                            label = { Text(destination.title) }
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                item {
                    when (selectedTab) {
                        0 -> DashboardContent()
                        1 -> UnitsScreen()
                        2 -> ServiceAreaScreen()
                        3 -> WorkforceScreen()
                        else -> ModulePlaceholder(destinations[selectedTab])
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun DashboardContent() {
    Text("Overview", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("CHW Units", "—", Modifier.weight(1f))
        MetricCard("Completed", "—", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("Workers", "—", Modifier.weight(1f))
        MetricCard("Today", "—", Modifier.weight(1f))
    }
    Spacer(Modifier.height(18.dp))
    Text("Project modules", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    destinations.drop(1).forEach { destination ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(destination.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(destination.title, fontWeight = FontWeight.SemiBold)
                    Text(destination.description, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "Reconstruction build: dashboard structure only. Live counts and workflows will be connected after the original data schema and screen behavior are recovered.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun ModulePlaceholder(destination: AppDestination) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(destination.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(destination.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(destination.description, style = MaterialTheme.typography.titleMedium)
                Text(
                    "This module is scaffolded. Its data fields and actions will be implemented against recovered APK behavior rather than guessed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
