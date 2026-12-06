package com.example.chwtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.presentation.ProjectWorkspaceViewModel

class MainActivity : ComponentActivity() {
    @Suppress("UNCHECKED_CAST")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProjectWorkspaceViewModel(ChwAppDatabase.getInstance(applicationContext)) as T
            }
        }
        val workspace = ViewModelProvider(this, factory)[ProjectWorkspaceViewModel::class.java]
        setContent { ChwTrackerApp(workspace) }
    }
}

private data class Destination(val title: String, val icon: ImageVector)
private val destinations = listOf(
    Destination("Dashboard", Icons.Default.Dashboard),
    Destination("Work", Icons.Default.Build),
    Destination("People", Icons.Default.Groups),
    Destination("Units", Icons.Default.Domain),
    Destination("PDF", Icons.Default.PictureAsPdf)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChwTrackerApp(workspace: ProjectWorkspaceViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val projects by workspace.projectList.collectAsState()
    val selectedId by workspace.selectedProjectId.collectAsState()
    val levels by workspace.serviceLevels.collectAsState()
    val zones by workspace.serviceZones.collectAsState()
    val towers by workspace.towers.collectAsState()
    val floors by workspace.floors.collectAsState()
    val units by workspace.units.collectAsState()
    val rooms by workspace.rooms.collectAsState()
    val fcus by workspace.fcus.collectAsState()
    val equipment by workspace.serviceEquipment.collectAsState()
    val teams by workspace.teams.collectAsState()
    val workers by workspace.workers.collectAsState()
    val assignments by workspace.assignments.collectAsState()
    val error by workspace.error.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val activeProject = projects.firstOrNull { it.id == selectedId }

    LaunchedEffect(projects, selectedId) {
        if (selectedId == null && projects.isNotEmpty()) workspace.selectProject(projects.first().id)
    }
    LaunchedEffect(error) {
        if (!error.isNullOrBlank()) snackbar.showSnackbar(error!!)
    }

    MaterialTheme {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("CHW Tracker", fontWeight = FontWeight.Bold)
                            Text(activeProject?.projectName ?: "Select or create a project",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    actions = {
                        TextButton(onClick = { showProjectPicker = true }) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Project")
                        }
                    }
                )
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Project overview", style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold)
                                    Text(activeProject?.projectCode ?: "No project selected",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Button(onClick = { dialog = "project" }) { Text("New project") }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricCard("Units", units.size.toString(), Modifier.weight(1f))
                                MetricCard("FCUs", fcus.size.toString(), Modifier.weight(1f))
                                MetricCard("Workers", workers.size.toString(), Modifier.weight(1f))
                            }
                        }
                        item { SectionHeader("Project structure") }
                        item {
                            InfoCard("Service levels", levels.size, "Zones: " + zones.size)
                            InfoCard("Residential", towers.size, "Towers • " + floors.size + " floors • " + units.size + " units")
                            InfoCard("Equipment", fcus.size + equipment.size,
                                fcus.size.toString() + " FCUs • " + equipment.size + " service items")
                        }
                        item { SectionHeader("People") }
                        item { InfoCard("Teams", teams.size,
                            "Workers: " + workers.size + " • Assignments: " + assignments.size) }
                    }
                    1 -> {
                        item { SectionHeader("Work execution") }
                        item {
                            EmptyStateCard("No work-stage data is connected yet",
                                "Work stages will appear here when execution records are connected to this project's equipment.")
                        }
                    }
                    2 -> {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("People & teams", Modifier.weight(1f),
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Button(onClick = { dialog = "team" }, enabled = selectedId != null) { Text("Add team") }
                            }
                        }
                        item {
                            OutlinedButton(onClick = { dialog = "worker" }, enabled = selectedId != null,
                                modifier = Modifier.fillMaxWidth()) { Text("Add worker") }
                        }
                        item {
                            OutlinedButton(onClick = { dialog = "assignment" },
                                enabled = selectedId != null && workers.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()) { Text("Assign worker to location") }
                        }
                        item { SectionHeader("Teams (" + teams.size + ")") }
                        if (teams.isEmpty()) item { EmptyStateCard("No teams yet", "Create a team for this project.") }
                        items(teams, key = { "team-" + it.id }) { team ->
                            DataCard(team.teamName, team.specialty.ifBlank { "No specialty set" },
                                team.foremanName.ifBlank { "No foreman assigned" })
                        }
                        item { SectionHeader("Workers (" + workers.size + ")") }
                        if (workers.isEmpty()) item { EmptyStateCard("No workers yet", "Add workers and assign them to teams.") }
                        items(workers, key = { "worker-" + it.id }) { worker ->
                            DataCard(worker.fullName, worker.tradeRole,
                                teams.firstOrNull { it.id == worker.teamId }?.teamName ?: "Unassigned team")
                        }
                        item { SectionHeader("Assignments (" + assignments.size + ")") }
                        if (assignments.isEmpty()) item { EmptyStateCard("No assignments yet", "Assignment records are isolated by project.") }
                        items(assignments, key = { "assignment-" + it.id }) { assignment ->
                            val workerName = workers.firstOrNull { it.id == assignment.workerId }?.fullName ?: "Worker"
                            DataCard(workerName, assignment.locationCode,
                                assignment.workCategory + " • " + assignment.assignedDateCode)
                        }
                    }
                    3 -> {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Units & structure", Modifier.weight(1f),
                                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Button(onClick = { dialog = "level" }, enabled = selectedId != null) { Text("Add level") }
                            }
                        }
                        item {
                            OutlinedButton(onClick = { dialog = "tower" }, enabled = selectedId != null,
                                modifier = Modifier.fillMaxWidth()) { Text("Add tower") }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { dialog = "zone" }, enabled = levels.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()) { Text("Add service zone") }
                                OutlinedButton(onClick = { dialog = "floor" }, enabled = towers.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()) { Text("Add floor") }
                                OutlinedButton(onClick = { dialog = "unit" }, enabled = floors.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()) { Text("Add unit") }
                                OutlinedButton(onClick = { dialog = "room" }, enabled = units.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()) { Text("Add room") }
                                OutlinedButton(onClick = { dialog = "fcu" }, enabled = units.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()) { Text("Add FCU") }
                                OutlinedButton(onClick = { dialog = "equipment" }, enabled = zones.isNotEmpty(),
                                    modifier = Modifier.fillMaxWidth()) { Text("Add service equipment") }
                            }
                        }
                        item { SectionHeader("Service levels (" + levels.size + ")") }
                        if (levels.isEmpty()) item {
                            EmptyStateCard("No service levels", "Add this project's own levels. No fixed count is assumed.")
                        }
                        items(levels, key = { "level-" + it.id }) {
                            DataCard(it.levelCode, it.levelName, "Sort order " + it.sortOrder)
                        }
                        item { SectionHeader("Service zones (" + zones.size + ")") }
                        items(zones, key = { "zone-" + it.id }) {
                            DataCard(it.zoneCode, it.zoneName, "Service level ID " + it.serviceLevelId)
                        }
                        item { SectionHeader("Residential structure") }
                        items(towers, key = { "tower-" + it.id }) { DataCard(it.towerCode, it.towerName, "Tower") }
                        items(floors, key = { "floor-" + it.id }) {
                            DataCard(it.floorCode, it.floorName, "Tower ID " + it.towerId)
                        }
                        items(units, key = { "unit-" + it.id }) {
                            DataCard(it.unitCode, it.unitType, "Floor ID " + it.floorId)
                        }
                        items(rooms, key = { "room-" + it.id }) {
                            DataCard(it.roomCode.ifBlank { it.roomName }, it.roomName, "Unit ID " + it.unitId)
                        }
                        item { SectionHeader("Equipment") }
                        items(fcus, key = { "fcu-" + it.id }) {
                            DataCard(it.fcuCode, it.fcuModel.ifBlank { "FCU" }, "Unit ID " + it.unitId)
                        }
                        items(equipment, key = { "equipment-" + it.id }) {
                            DataCard(it.equipmentCode, it.equipmentType, "Zone ID " + it.serviceZoneId)
                        }
                    }
                    else -> {
                        item { SectionHeader("Reports & exports") }
                        item {
                            EmptyStateCard("Reports are not connected yet",
                                "Excel export and PDF report generation will be added on top of these project-scoped records.")
                        }
                    }
                }
            }
        }
    }

    if (showProjectPicker) {
        AlertDialog(
            onDismissRequest = { showProjectPicker = false },
            title = { Text("Choose project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (projects.isEmpty()) Text("No projects created yet.")
                    projects.forEach { project ->
                        TextButton(
                            onClick = { workspace.selectProject(project.id); showProjectPicker = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(project.projectName, fontWeight = FontWeight.SemiBold)
                                Text(project.projectCode, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showProjectPicker = false }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = { showProjectPicker = false; dialog = "project" }) { Text("New project") }
            }
        )
    }

    val fields = when (dialog) {
        "project" -> listOf("Project code", "Project name")
        "level" -> listOf("Level code (e.g. GF, P01, RT)", "Level name")
        "tower" -> listOf("Tower code", "Tower name")
        "team" -> listOf("Team name", "Foreman name", "Specialty")
        "worker" -> listOf("Worker full name", "Trade / role", "Worker code (optional)", "Phone (optional)")
        else -> emptyList()
    }
    val parentDialog = dialog in setOf("zone", "floor", "unit", "room", "fcu", "equipment", "assignment")
    if (parentDialog) {
        val options = when (dialog) {
            "zone" -> levels.map { it.id to (it.levelCode + " — " + it.levelName) }
            "floor" -> towers.map { it.id to (it.towerCode + " — " + it.towerName) }
            "unit" -> floors.map { it.id to (it.floorCode + " — " + it.floorName) }
            "room", "fcu" -> units.map { it.id to (it.unitCode + " — " + it.unitType) }
            "equipment" -> zones.map { it.id to (it.zoneCode + " — " + it.zoneName) }
            else -> workers.map { it.id to it.fullName }
        }
        val relationshipFields = when (dialog) {
            "zone" -> listOf("Zone code", "Zone name")
            "floor" -> listOf("Floor code", "Floor name")
            "unit" -> listOf("Unit code", "Unit type")
            "room" -> listOf("Room code (optional)", "Room name")
            "fcu" -> listOf("FCU code", "FCU model (optional)")
            "equipment" -> listOf("Equipment code", "Equipment type", "Description (optional)")
            else -> listOf("Work category (SERVICE / RESIDENTIAL)", "Location code", "Assignment date (YYYY-MM-DD)")
        }
        RelationshipEntryDialog(
            title = when (dialog) {
                "zone" -> "Add service zone"
                "floor" -> "Add floor"
                "unit" -> "Add unit"
                "room" -> "Add room"
                "fcu" -> "Add FCU"
                "equipment" -> "Add service equipment"
                else -> "Assign worker"
            },
            parentLabel = if (dialog == "assignment") "Worker" else "Parent record",
            options = options,
            fields = relationshipFields,
            onDismiss = { dialog = null },
            onSubmit = { parentId, values ->
                when (dialog) {
                    "zone" -> workspace.addServiceZone(parentId, values[0], values[1])
                    "floor" -> workspace.addFloor(parentId, values[0], values[1])
                    "unit" -> workspace.addUnit(parentId, values[0], values[1])
                    "room" -> workspace.addRoom(parentId, values[0], values[1])
                    "fcu" -> workspace.addFcu(parentId, null, values[0], values[1])
                    "equipment" -> workspace.addServiceEquipment(parentId, values[0], values[1], values[2])
                    "assignment" -> workspace.assignWorker(parentId, null, values[0], values[1], null, dateCode = values[2])
                }
                dialog = null
            }
        )
    } else if (dialog != null) {
        EntryDialog(
            title = when (dialog) {
                "project" -> "Create project"
                "level" -> "Add service level"
                "tower" -> "Add tower"
                "team" -> "Add team"
                else -> "Add worker"
            },
            fields = fields,
            onDismiss = { dialog = null },
            onSubmit = { values ->
                when (dialog) {
                    "project" -> workspace.createProject(values[0], values[1])
                    "level" -> workspace.addServiceLevel(values[0], values[1])
                    "tower" -> workspace.addTower(values[0], values[1])
                    "team" -> workspace.addTeam(values[0], values[1], values[2])
                    "worker" -> workspace.addWorker(values[0], values[1], code = values[2], phone = values[3])
                }
                dialog = null
            }
        )
    }
}

@Composable
private fun EntryDialog(
    title: String, fields: List<String>, onDismiss: () -> Unit, onSubmit: (List<String>) -> Unit
) {
    val values = remember(fields) { fields.map { mutableStateOf("") } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = values[index].value,
                        onValueChange = { values[index].value = it },
                        label = { Text(label) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = values.take(2).all { it.value.isNotBlank() },
                onClick = { onSubmit(values.map { it.value.trim() }) }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


@Composable
private fun RelationshipEntryDialog(
    title: String,
    parentLabel: String,
    options: List<Pair<Long, String>>,
    fields: List<String>,
    onDismiss: () -> Unit,
    onSubmit: (Long, List<String>) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedId by remember(options) { mutableStateOf(options.firstOrNull()?.first) }
    val values = remember(fields) { fields.map { mutableStateOf("") } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(parentLabel, style = MaterialTheme.typography.labelMedium)
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(options.firstOrNull { it.first == selectedId }?.second ?: "Choose " + parentLabel.lowercase())
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.second) },
                                onClick = { selectedId = option.first; expanded = false }
                            )
                        }
                    }
                }
                fields.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = values[index].value,
                        onValueChange = { values[index].value = it },
                        label = { Text(label) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedId != null && values.firstOrNull()?.value?.isNotBlank() == true,
                onClick = { selectedId?.let { onSubmit(it, values.map { value -> value.value.trim() }) } }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.height(6.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

@Composable
private fun InfoCard(title: String, count: Int, detail: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun DataCard(title: String, subtitle: String, detail: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, detail: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
