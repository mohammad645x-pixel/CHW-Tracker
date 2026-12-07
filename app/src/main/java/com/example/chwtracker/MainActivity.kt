package com.example.chwtracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.FileProvider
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
import com.example.chwtracker.data.local.entity.*
import com.example.chwtracker.presentation.DashboardScreen
import com.example.chwtracker.presentation.BulkAssignmentDialog
import com.example.chwtracker.presentation.MoveAssignmentDialog
import com.example.chwtracker.presentation.DailyAttendanceSection
import com.example.chwtracker.presentation.DailyReportScreen
import com.example.chwtracker.presentation.ProjectWorkspaceViewModel
import com.example.chwtracker.presentation.WorkStageScreen

class MainActivity : ComponentActivity() {
    @Suppress("UNCHECKED_CAST")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProjectWorkspaceViewModel(ChwAppDatabase.getInstance(applicationContext), applicationContext) as T
            }
        }
        val workspace = ViewModelProvider(this, factory)[ProjectWorkspaceViewModel::class.java]
        setContent {
            ChwTrackerApp(workspace) { path ->
                val file = java.io.File(path)
                if (file.isFile) {
                    val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Export daily report"))
                }
            }
        }
    }
}

private fun buildIdentityLabel(): String =
    if (BuildConfig.BUILD_NUMBER == "LOCAL") "v${BuildConfig.VERSION_NAME} • #${BuildConfig.VERSION_CODE}"
    else "Build ${BuildConfig.BUILD_NUMBER} • v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})"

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
private fun ChwTrackerApp(workspace: ProjectWorkspaceViewModel, onShareReport: (String) -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showBulkWorkerDialog by remember { mutableStateOf(false) }
    var showBulkAssignmentDialog by remember { mutableStateOf(false) }
    var movingAssignment by remember { mutableStateOf<WorkerAssignmentEntity?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var editKind by remember { mutableStateOf<String?>(null) }
    var editId by remember { mutableLongStateOf(0L) }
    var editValues by remember { mutableStateOf(emptyList<String>()) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<Pair<String, Long>?>(null) }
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
    val attendance by workspace.attendance.collectAsState()
    val workStages by workspace.workStages.collectAsState()
    val error by workspace.error.collectAsState()
    val dashboard by workspace.dashboard.collectAsState()
    val reportFilePath by workspace.reportFilePath.collectAsState()
    val isGeneratingReport by workspace.isGeneratingReport.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val activeProject = projects.firstOrNull { it.id == selectedId }
    val readyStages = workStages.filter { it.workStatus == "READY" }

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
                            Text(buildIdentityLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary)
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
                        item { DashboardScreen(snapshot = dashboard) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { editingProject = null; dialog = "project" }, modifier = Modifier.weight(1f)) {
                                    Text("New project")
                                }
                                OutlinedButton(onClick = { selectedTab = 4 }, modifier = Modifier.weight(1f)) {
                                    Text("Daily PDF report")
                                }
                            }
                        }
                    }
                    1 -> {
                        item {
                            WorkStageScreen(
                                projectId = selectedId,
                                category = activeProject?.projectCategory,
                                stages = workStages,
                                units = units,
                                fcus = fcus,
                                zones = zones,
                                equipment = equipment,
                                onCreate = workspace::createWorkStage,
                                onTransition = workspace::transitionWorkStage,
                                onReopen = workspace::reopenWorkStage,
                                onSubmit = workspace::submitWorkStage,
                                onApprovePipeScope = workspace::approvePipeScope,
                                workers = workers,
                                attendance = attendance,
                                assignments = assignments,
                                onMoveWorker = { workerId, stage -> workspace.reassignWorker(workerId, stage.workCategory, stage.targetCode, stage.id, stage.stageTitle) },
                                onAssignWorkers = { stage, ids -> workspace.assignWorkersBulk(ids, stage.workCategory, stage.targetCode, stage.id, stage.stageTitle) }
                            )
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
                            OutlinedButton(
                                onClick = { showBulkWorkerDialog = true },
                                enabled = selectedId != null,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Quick Add / Paste worker list") }
                        }
                        item {
                            OutlinedButton(onClick = { showBulkAssignmentDialog = true }, enabled = selectedId != null && readyStages.isNotEmpty() && workers.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Assign multiple workers to READY task") }
                        }
                        item {
                            OutlinedButton(onClick = { dialog = "assignment" },
                                enabled = selectedId != null && workers.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()) { Text("Assign worker to location") }
                        }
                        item {
                            DailyAttendanceSection(
                                workers = workers, attendance = attendance,
                                onSetStatus = workspace::setAttendanceStatus,
                                onMarkAllPresent = workspace::markAllPresent,
                                onCopyYesterday = workspace::copyYesterdayAssignments
                            )
                        }
                        item { SectionHeader("Teams (" + teams.size + ")") }
                        if (teams.isEmpty()) item { EmptyStateCard("No teams yet", "Create a team for this project.") }
                        items(teams, key = { "team-" + it.id }) { team ->
                            DataCard(team.teamName, team.specialty.ifBlank { "No specialty set" },
                                team.foremanName.ifBlank { "No foreman assigned" },
                                onEdit = { editKind = "team"; editId = team.id; editValues = listOf(team.teamName, team.foremanName, team.specialty) },
                                onDelete = { pendingDelete = "team" to team.id })
                        }
                        item { SectionHeader("Workers (" + workers.size + ")") }
                        if (workers.isEmpty()) item { EmptyStateCard("No workers yet", "Add workers and assign them to teams.") }
                        items(workers, key = { "worker-" + it.id }) { worker ->
                            DataCard(worker.fullName, worker.tradeRole,
                                teams.firstOrNull { it.id == worker.teamId }?.teamName ?: "Unassigned team",
                                onEdit = { editKind = "worker"; editId = worker.id; editValues = listOf(worker.fullName, worker.tradeRole, worker.workerCode, worker.phone) },
                                onDelete = { pendingDelete = "worker" to worker.id })
                        }
                        item { SectionHeader("Assignments (" + assignments.size + ")") }
                        if (assignments.isEmpty()) item { EmptyStateCard("No assignments yet", "Assignment records are isolated by project.") }
                        items(assignments, key = { "assignment-" + it.id }) { assignment ->
                            val workerName = workers.firstOrNull { it.id == assignment.workerId }?.fullName ?: "Worker"
                            DataCard(workerName, assignment.locationCode,
                                assignment.workCategory + " • " + assignment.assignedDateCode + " • " + assignment.status,
                                onEdit = { editKind = "assignment"; editId = assignment.id; editValues = listOf(assignment.workCategory, assignment.locationCode, assignment.assignedDateCode, assignment.status, assignment.notes) },
                                onDelete = { pendingDelete = "assignment" to assignment.id },
                                onMove = { if (assignment.status == "ACTIVE") movingAssignment = assignment })
                        }
                    }
                    3 -> {
                        item {
                            OutlinedButton(onClick = { showBulkAssignmentDialog = true }, enabled = selectedId != null && readyStages.isNotEmpty() && workers.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Assign workers to a Unit / Equipment task") }
                        }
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
                        items(levels, key = { "level-" + it.id }) { item ->
                            DataCard(item.levelCode, item.levelName, "Sort order " + item.sortOrder,
                                onEdit = { editKind = "level"; editId = item.id; editValues = listOf(item.levelCode, item.levelName) },
                                onDelete = { pendingDelete = "level" to item.id })
                        }
                        item { SectionHeader("Service zones (" + zones.size + ")") }
                        items(zones, key = { "zone-" + it.id }) { item ->
                            DataCard(item.zoneCode, item.zoneName, "Service level ID " + item.serviceLevelId,
                                onEdit = { editKind = "zone"; editId = item.id; editValues = listOf(item.zoneCode, item.zoneName) },
                                onDelete = { pendingDelete = "zone" to item.id })
                        }
                        item { SectionHeader("Residential structure") }
                        items(towers, key = { "tower-" + it.id }) { item ->
                            DataCard(item.towerCode, item.towerName, "Tower",
                                onEdit = { editKind = "tower"; editId = item.id; editValues = listOf(item.towerCode, item.towerName) },
                                onDelete = { pendingDelete = "tower" to item.id })
                        }
                        items(floors, key = { "floor-" + it.id }) { item ->
                            DataCard(item.floorCode, item.floorName, "Tower ID " + item.towerId,
                                onEdit = { editKind = "floor"; editId = item.id; editValues = listOf(item.floorCode, item.floorName) },
                                onDelete = { pendingDelete = "floor" to item.id })
                        }
                        items(units, key = { "unit-" + it.id }) { item ->
                            DataCard(item.unitCode, item.unitType, "Floor ID " + item.floorId,
                                onEdit = { editKind = "unit"; editId = item.id; editValues = listOf(item.unitCode, item.unitType) },
                                onDelete = { pendingDelete = "unit" to item.id })
                        }
                        items(rooms, key = { "room-" + it.id }) { item ->
                            DataCard(item.roomCode.ifBlank { item.roomName }, item.roomName, "Unit ID " + item.unitId,
                                onEdit = { editKind = "room"; editId = item.id; editValues = listOf(item.roomCode, item.roomName) },
                                onDelete = { pendingDelete = "room" to item.id })
                        }
                        item { SectionHeader("Equipment") }
                        items(fcus, key = { "fcu-" + it.id }) { item ->
                            DataCard(item.fcuCode, item.fcuModel.ifBlank { "FCU" }, "Unit ID " + item.unitId,
                                onEdit = { editKind = "fcu"; editId = item.id; editValues = listOf(item.fcuCode, item.fcuModel) },
                                onDelete = { pendingDelete = "fcu" to item.id })
                        }
                        items(equipment, key = { "equipment-" + it.id }) { item ->
                            DataCard(item.equipmentCode, item.equipmentType, "Zone ID " + item.serviceZoneId,
                                onEdit = { editKind = "equipment"; editId = item.id; editValues = listOf(item.equipmentCode, item.equipmentType, item.description) },
                                onDelete = { pendingDelete = "equipment" to item.id })
                        }
                    }
                    else -> {
                        item {
                            DailyReportScreen(
                                projectName = activeProject?.projectName,
                                reportPath = reportFilePath,
                                isGenerating = isGeneratingReport,
                                onGenerate = workspace::generateDailyReport,
                                onShare = onShareReport
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBulkWorkerDialog) {
        BulkWorkerEntryDialog(
            onDismiss = { showBulkWorkerDialog = false },
            onSubmit = { names, role ->
                workspace.addWorkersBulk(names, role)
                showBulkWorkerDialog = false
            }
        )
    }

    if (editKind != null) {
        val kind = editKind!!
        val editFields = when (kind) {
            "level" -> listOf("Level code", "Level name")
            "zone" -> listOf("Zone code", "Zone name")
            "tower" -> listOf("Tower code", "Tower name")
            "floor" -> listOf("Floor code", "Floor name")
            "unit" -> listOf("Unit code", "Unit type")
            "room" -> listOf("Room code (optional)", "Room name")
            "fcu" -> listOf("FCU code", "FCU model")
            "team" -> listOf("Team name", "Foreman name", "Specialty")
            "worker" -> listOf("Worker full name", "Trade / role", "Worker code", "Phone")
            "assignment" -> listOf("Work category", "Location code", "Assignment date (YYYY-MM-DD)", "Status", "Notes")
            else -> listOf("Equipment code", "Equipment type", "Description")
        }
        EntryDialog(
            title = "Edit " + kind, fields = editFields, initialValues = editValues,
            onDismiss = { editKind = null },
            onSubmit = { values ->
                when (kind) {
                    "level" -> levels.firstOrNull { it.id == editId }?.let { workspace.updateServiceLevel(it.copy(levelCode = values[0], levelName = values[1])) }
                    "zone" -> zones.firstOrNull { it.id == editId }?.let { workspace.updateServiceZone(it.copy(zoneCode = values[0], zoneName = values[1])) }
                    "tower" -> towers.firstOrNull { it.id == editId }?.let { workspace.updateTower(it.copy(towerCode = values[0], towerName = values[1])) }
                    "floor" -> floors.firstOrNull { it.id == editId }?.let { workspace.updateFloor(it.copy(floorCode = values[0], floorName = values[1])) }
                    "unit" -> units.firstOrNull { it.id == editId }?.let { workspace.updateUnit(it.copy(unitCode = values[0], unitType = values[1])) }
                    "room" -> rooms.firstOrNull { it.id == editId }?.let { workspace.updateRoom(it.copy(roomCode = values[0], roomName = values[1])) }
                    "fcu" -> fcus.firstOrNull { it.id == editId }?.let { workspace.updateFcu(it.copy(fcuCode = values[0], fcuModel = values[1])) }
                    "equipment" -> equipment.firstOrNull { it.id == editId }?.let { workspace.updateServiceEquipment(it.copy(equipmentCode = values[0], equipmentType = values[1], description = values[2])) }
                    "team" -> teams.firstOrNull { it.id == editId }?.let { workspace.updateTeam(it.copy(teamName = values[0], foremanName = values[1], specialty = values[2])) }
                    "worker" -> workers.firstOrNull { it.id == editId }?.let { workspace.updateWorker(it.copy(fullName = values[0], tradeRole = values[1], workerCode = values[2], phone = values[3])) }
                    "assignment" -> assignments.firstOrNull { it.id == editId }?.let { workspace.updateAssignment(it.copy(workCategory = values[0], locationCode = values[1], assignedDateCode = values[2], status = values[3], notes = values[4])) }
                }
                editKind = null
            }
        )
    }

    pendingDelete?.let { (kind, id) ->
        val label = when (kind) {
            "level" -> "service level"
            "zone" -> "service zone"
            "tower" -> "tower"
            "floor" -> "floor"
            "unit" -> "unit"
            "room" -> "room"
            "fcu" -> "FCU"
            "team" -> "team"
            "worker" -> "worker"
            "assignment" -> "worker assignment"
            else -> "service equipment"
        }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete " + label + "?") },
            text = {
                val warning = when (kind) {
                    "team" -> {
                        val workerCount = workers.count { it.teamId == id }
                        val assignmentCount = assignments.count { it.teamId == id }
                        "Deleting this team will keep its $workerCount workers and $assignmentCount assignments, but detach their team links. Their records will remain in this project."
                    }
                    "worker" -> {
                        val count = assignments.count { it.workerId == id }
                        "Deleting this worker will also permanently delete $count assignment records belonging to this worker."
                    }
                    "assignment" -> "This permanently deletes the selected assignment record."
                    else -> "This permanently deletes the selected " + label + ". Dependent records may also be removed by database relationships."
                }
                Text(warning + " The action and related changes will be recorded in this project's activity log.")
            },
            confirmButton = {
                TextButton(onClick = {
                    when (kind) {
                        "level" -> workspace.deleteServiceLevel(id)
                        "zone" -> workspace.deleteServiceZone(id)
                        "tower" -> workspace.deleteTower(id)
                        "floor" -> workspace.deleteFloor(id)
                        "unit" -> workspace.deleteUnit(id)
                        "room" -> workspace.deleteRoom(id)
                        "fcu" -> workspace.deleteFcu(id)
                        "equipment" -> workspace.deleteServiceEquipment(id)
                        "team" -> workspace.deleteTeam(id)
                        "worker" -> workspace.deleteWorker(id)
                        "assignment" -> workspace.deleteAssignment(id)
                    }
                    pendingDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }

    if (showProjectPicker) {
        AlertDialog(
            onDismissRequest = { showProjectPicker = false },
            title = { Text("Choose project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (projects.isEmpty()) Text("No projects created yet.")
                    projects.forEach { project ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { workspace.selectProject(project.id); showProjectPicker = false }, modifier = Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(project.projectName, fontWeight = FontWeight.SemiBold)
                                    Text(project.projectCode + " • " + project.projectCategory, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            TextButton(onClick = {
                                workspace.selectProject(project.id)
                                editingProject = project
                                showProjectPicker = false
                                dialog = "project"
                            }) { Text("Edit") }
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

    if (showBulkAssignmentDialog) {
        BulkAssignmentDialog(workers = workers, attendance = attendance, readyStages = readyStages,
            onDismiss = { showBulkAssignmentDialog = false },
            onConfirm = { stage, ids ->
                workspace.assignWorkersBulk(ids, stage.workCategory, stage.targetCode, stage.id, stage.stageTitle)
                showBulkAssignmentDialog = false
            })
    }
    if (movingAssignment != null) {
        val assignment = movingAssignment!!
        MoveAssignmentDialog(assignment = assignment, readyStages = readyStages,
            workerName = workers.firstOrNull { it.id == assignment.workerId }?.fullName ?: "Worker",
            onDismiss = { movingAssignment = null },
            onConfirm = { stage ->
                workspace.reassignWorker(assignment.workerId, stage.workCategory, stage.targetCode, stage.id, stage.stageTitle)
                movingAssignment = null
            })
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
            else -> workers.filter { worker -> attendance.any { it.workerId == worker.id && it.status == "PRESENT" } }.map { it.id to it.fullName }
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
    } else if (dialog == "project") {
        ProjectEntryDialog(initialProject = editingProject,
            onDismiss = { dialog = null; editingProject = null },
            onSubmit = { code, name, category ->
                val existing = editingProject
                if (existing == null) workspace.createProject(code, name, category)
                else workspace.updateProject(existing.copy(projectCode = code, projectName = name, projectCategory = category))
                dialog = null
                editingProject = null
            })
    } else if (dialog != null) {
        EntryDialog(
            title = when (dialog) {
                "level" -> "Add service level"
                "tower" -> "Add tower"
                "team" -> "Add team"
                else -> "Add worker"
            },
            fields = fields,
            onDismiss = { dialog = null },
            onSubmit = { values ->
                when (dialog) {
                    "level" -> workspace.addServiceLevel(values[0], values[1])
                    "tower" -> workspace.addTower(values[0], values[1])
                    "team" -> workspace.addTeam(values[0], values[1], values[2])
                    "worker" -> workspace.addWorker(values[0], values[1], code = values[2], phone = values[3])
                }
                dialog = null
            })
    }
}

@Composable
private fun BulkWorkerEntryDialog(
    onDismiss: () -> Unit,
    onSubmit: (List<String>, String) -> Unit
) {
    var pastedNames by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("Pipe Fitter") }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    val roles = listOf(
        "Pipe Fitter", "Welder", "Insulator", "Chargehand",
        "Helper", "Electrician", "Plumber", "HVAC Technician"
    )
    val names = remember(pastedNames) {
        pastedNames.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }
    val uniqueNames = names.distinctBy { it.lowercase() }
    val hasDuplicateNames = uniqueNames.size != names.size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Add Workers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Paste one worker name per line. The selected role will be applied to every name.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pastedNames,
                    onValueChange = { pastedNames = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 5,
                    maxLines = 9,
                    label = { Text("Worker names") },
                    placeholder = { Text("Ahmed Ali\nMohammed Hassan\nOmar Khaled") }
                )
                Text(
                    "${uniqueNames.size} unique names detected",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (hasDuplicateNames) {
                    Text(
                        "Duplicate names found. Remove repeated lines before adding.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text("Role for all workers", style = MaterialTheme.typography.labelMedium)
                Box {
                    OutlinedButton(
                        onClick = { roleMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(selectedRole) }
                    DropdownMenu(
                        expanded = roleMenuExpanded,
                        onDismissRequest = { roleMenuExpanded = false }
                    ) {
                        roles.forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role) },
                                onClick = {
                                    selectedRole = role
                                    roleMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = names.isNotEmpty() && !hasDuplicateNames,
                onClick = { onSubmit(names, selectedRole) }
            ) { Text("Add ${uniqueNames.size} workers") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EntryDialog(
    title: String, fields: List<String>, initialValues: List<String> = emptyList(),
    onDismiss: () -> Unit, onSubmit: (List<String>) -> Unit
) {
    val values = remember(fields, initialValues) {
        fields.mapIndexed { index, _ -> mutableStateOf(initialValues.getOrNull(index).orEmpty()) }
    }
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
private fun DataCard(
    title: String, subtitle: String, detail: String,
    onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null, onMove: (() -> Unit)? = null
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (onEdit != null || onDelete != null || onMove != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (onEdit != null) TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Edit")
                    }
                    if (onMove != null) TextButton(onClick = onMove) { Text("Move") }
                    if (onDelete != null) TextButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = null,
                            tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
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

@Composable
private fun ProjectEntryDialog(initialProject: ProjectEntity?, onDismiss: () -> Unit, onSubmit: (String, String, String) -> Unit) {
    var code by remember(initialProject?.id) { mutableStateOf(initialProject?.projectCode.orEmpty()) }
    var name by remember(initialProject?.id) { mutableStateOf(initialProject?.projectName.orEmpty()) }
    var category by remember(initialProject?.id) { mutableStateOf(initialProject?.projectCategory ?: "RESIDENTIAL") }
    var expanded by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (initialProject == null) "Create project" else "Edit project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(code, { code = it }, label = { Text("Project code") }, singleLine = true)
                OutlinedTextField(name, { name = it }, label = { Text("Project name") }, singleLine = true)
                Text("Project category", style = MaterialTheme.typography.labelMedium)
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(category) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        listOf("RESIDENTIAL", "SERVICE").forEach { value ->
                            DropdownMenuItem(text = { Text(value) }, onClick = { category = value; expanded = false })
                        }
                    }
                }
                Text(if (category == "RESIDENTIAL") "Work targets: Units and Unit FCUs." else "Work targets: Service Zones and Service Equipment.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = code.isNotBlank() && name.isNotBlank(), onClick = { onSubmit(code.trim(), name.trim(), category) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
