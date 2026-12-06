package com.example.chwtracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.AreaType
import com.example.chwtracker.data.ChwDatabaseProvider
import com.example.chwtracker.data.LocationEntity
import com.example.chwtracker.data.LocationType
import com.example.chwtracker.data.ExecutionStatus
import com.example.chwtracker.data.WorkStageExecutionEntity
import com.example.chwtracker.data.UnitWorkTracking
import com.example.chwtracker.data.WorkTrackingRepository
import com.example.chwtracker.data.SiteStructureRepository
import com.example.chwtracker.data.UnitConfigurationRepository
import kotlinx.coroutines.launch

@Composable
fun UnitsScreen(initialLocationId: Long? = null, initialProjectId: Long? = null, onLocationConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { ChwDatabaseProvider.get(context).chwDao() }
    val siteRepository = remember(dao) { SiteStructureRepository(dao) }
    val unitRepository = remember(dao) { UnitConfigurationRepository(dao) }
    val workRepository = remember(dao) { WorkTrackingRepository(dao) }

    var projectName by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<Long?>(null) }
    var residentialAreaId by remember { mutableStateOf<Long?>(null) }
    var towers by remember { mutableStateOf(emptyList<LocationEntity>()) }
    var selectedTower by remember { mutableStateOf<LocationEntity?>(null) }
    var floors by remember { mutableStateOf(emptyList<LocationEntity>()) }
    var selectedFloor by remember { mutableStateOf<LocationEntity?>(null) }
    var units by remember { mutableStateOf(emptyList<LocationEntity>()) }
    var configuredUnits by remember { mutableStateOf(emptyList<LocationEntity>()) }
    var copySourceUnit by remember { mutableStateOf<LocationEntity?>(null) }
    var copyMenuExpanded by remember { mutableStateOf(false) }
    var selectedUnit by remember { mutableStateOf<LocationEntity?>(null) }
    var unitRooms by remember { mutableStateOf(emptyList<String>()) }
    var unitConfigured by remember { mutableStateOf(false) }
    var workTracking by remember { mutableStateOf<UnitWorkTracking?>(null) }
    var unitCode by remember { mutableStateOf("") }
    var unitTypeName by remember { mutableStateOf("APARTMENT") }
    var selectedUnitType by remember { mutableStateOf("APARTMENT") }
    var roomNameInput by remember { mutableStateOf("") }
    val configuredRoomNames = remember { mutableStateListOf<String>() }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun showError(error: Throwable) {
        message = error.message ?: "Operation failed. Please try again."
    }

    LaunchedEffect(initialLocationId) {
        val targetId = initialLocationId ?: return@LaunchedEffect
        busy = true
        try {
            val target = siteRepository.getLocation(targetId) ?: error("Alert location no longer exists")
            require(target.type in setOf(LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)) {
                "This alert belongs to a service location, not a residential unit"
            }
            val floor = target.parentLocationId?.let { siteRepository.getLocation(it) }
                ?: error("The target unit's floor could not be found")
            val tower = floor.parentLocationId?.let { siteRepository.getLocation(it) }
                ?: error("The target unit's tower could not be found")
            val name = dao.getProjectNameForLocation(target.id)
                ?: error("The target project could not be found")
            val project = siteRepository.getProjectByName(name) ?: error("The target project is unavailable")
            val residential = siteRepository.getAreas(project.id).firstOrNull { it.type == AreaType.RESIDENTIAL }
                ?: error("Residential Area was not found")
            projectName = name
            projectId = project.id
            residentialAreaId = residential.id
            towers = siteRepository.getAreaRoots(residential.id)
            selectedTower = tower
            floors = siteRepository.getChildren(tower.id)
            selectedFloor = floor
            units = siteRepository.getChildren(floor.id)
            configuredUnits = units.filter { dao.getUnitConfiguration(it.id) != null }
            selectedUnit = target
            copySourceUnit = null
            val config = dao.getUnitConfiguration(target.id)
            selectedUnitType = config?.unitType ?: unitTypeName
            unitConfigured = config != null
            unitRooms = if (config == null) emptyList() else dao.getUnitRooms(config.id).map { it.displayName }
            workTracking = if (config == null) null else workRepository.load(target.id, System.currentTimeMillis())
            message = "Opened alert target in residential tracker."
        } catch (error: Throwable) {
            showError(error)
        } finally {
            busy = false
            onLocationConsumed()
        }
    }

    fun loadProject(id: Long) {
        scope.launch {
            busy = true
            try {
                val areas = siteRepository.getAreas(id)
                val residential = areas.firstOrNull { it.type == AreaType.RESIDENTIAL }
                    ?: error("Residential Area was not found")
                projectId = id
                residentialAreaId = residential.id
                towers = siteRepository.getAreaRoots(residential.id)
                selectedTower = null
                selectedFloor = null
                selectedUnit = null
                message = "Project structure loaded."
            } catch (error: Throwable) {
                showError(error)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(initialProjectId) {
        val id = initialProjectId ?: return@LaunchedEffect
        if (projectId != id) loadProject(id)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        ProjectImportPreviewPanel()
        Text("Site & Unit Setup", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Create the confirmed tower/floor structure, then enter unit identifiers exactly as shown on the drawings.",
            style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
            value = projectName,
            onValueChange = { projectName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Project name") },
            singleLine = true
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy && projectName.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        val id = siteRepository.createProject(projectName, System.currentTimeMillis())
                        loadProject(id)
                        message = "Project and site structure created."
                    } catch (error: Throwable) {
                        showError(error)
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Create project") }
            Button(enabled = !busy && projectName.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        val project = siteRepository.getProjectByName(projectName)
                            ?: error("Project not found. Check the name or create it first.")
                        loadProject(project.id)
                    } catch (error: Throwable) {
                        showError(error)
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Open project") }
        }
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
        if (projectId != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Residential Area", style = MaterialTheme.typography.titleMedium)
                    Text("6 towers · 13 floors per tower · actual unit counts entered manually")
                    towers.forEach { tower ->
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    try {
                                        selectedTower = tower
                                        floors = siteRepository.getChildren(tower.id)
                                        selectedFloor = null
                                        selectedUnit = null
                                        units = emptyList()
                                    } catch (error: Throwable) { showError(error) }
                                }
                            }
                        ) { Text(tower.displayName) }
                    }
                }
            }
        }
        if (selectedTower != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(selectedTower!!.displayName, style = MaterialTheme.typography.titleMedium)
                    floors.forEach { floor ->
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    try {
                                        selectedFloor = floor
                                        units = siteRepository.getChildren(floor.id)
                                        configuredUnits = units.filter { dao.getUnitConfiguration(it.id) != null }
                                        selectedUnit = null
                                        copySourceUnit = null
                                    } catch (error: Throwable) { showError(error) }
                                }
                            }
                        ) {
                            Text("${floor.displayName} · Units")
                        }
                    }
                }
            }
        }
        if (selectedFloor != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${selectedTower!!.displayName} · ${selectedFloor!!.displayName}", style = MaterialTheme.typography.titleMedium)
                    Text("Units · enter the type used by this project")
                    OutlinedTextField(value = unitTypeName, onValueChange = { unitTypeName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Unit type (e.g. APARTMENT, VILLA, STUDIO)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = unitCode,
                            onValueChange = { unitCode = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Drawing unit ID") },
                            singleLine = true
                        )
                        Button(enabled = !busy && unitCode.isNotBlank(), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    siteRepository.addUnit(selectedFloor!!.id, unitTypeName, unitCode, System.currentTimeMillis())
                                    units = siteRepository.getChildren(selectedFloor!!.id)
                                    unitCode = ""
                                    message = "Unit added."
                                } catch (error: Throwable) { showError(error) }
                                finally { busy = false }
                            }
                        }) { Text("Add") }
                    }
                    if (units.isEmpty()) Text("No units entered on this floor yet.")
                    units.forEach { unit ->
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    try {
                                        selectedUnit = unit
                                        copySourceUnit = null
                                        val config = dao.getUnitConfiguration(unit.id)
                                        unitConfigured = config != null
                                        unitRooms = if (config == null) emptyList() else
                                            dao.getUnitRooms(config.id).map { it.displayName }
                                        workTracking = if (config == null) null else workRepository.load(unit.id, System.currentTimeMillis())
                                        selectedUnitType = config?.unitType ?: unitTypeName
                                        configuredRoomNames.clear()
                                        roomNameInput = ""
                                        message = "Selected ${unit.displayName}"
                                    } catch (error: Throwable) { showError(error) }
                                }
                            }
                        ) { Text(unit.displayName + if (selectedUnit?.id == unit.id) " · Selected" else "") }
                    }
                }
            }
        }
        if (selectedUnit != null) {
            LocationControlPanel(locationId = selectedUnit!!.id, dao = dao)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FCU setup · ${selectedUnit!!.displayName}", style = MaterialTheme.typography.titleMedium)
                    if (!unitConfigured && configuredUnits.any { it.id != selectedUnit!!.id }) {
                        Text("Copy an existing room and FCU setup")
                        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = { copyMenuExpanded = true }) {
                            Text(copySourceUnit?.let { "Copy from ${it.displayName}" } ?: "Choose source unit")
                        }
                        DropdownMenu(expanded = copyMenuExpanded, onDismissRequest = { copyMenuExpanded = false }) {
                            configuredUnits.filter { it.id != selectedUnit!!.id }.forEach { source ->
                                DropdownMenuItem(text = { Text(source.displayName) }, onClick = {
                                    copySourceUnit = source
                                    copyMenuExpanded = false
                                })
                            }
                        }
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !busy && copySourceUnit != null,
                            onClick = {
                                val source = copySourceUnit ?: return@Button
                                scope.launch {
                                    busy = true
                                    try {
                                        unitRepository.copyUnit(source.id, selectedUnit!!.id, System.currentTimeMillis())
                                        val config = dao.getUnitConfiguration(selectedUnit!!.id)
                                            ?: error("Copied configuration could not be loaded")
                                        unitRooms = dao.getUnitRooms(config.id).map { it.displayName }
                                        unitConfigured = true
                                        workTracking = workRepository.load(selectedUnit!!.id, System.currentTimeMillis())
                                        configuredUnits = configuredUnits + selectedUnit!!
                                        copySourceUnit = null
                                        message = "Room and FCU setup copied. Work history and assignments were not copied."
                                    } catch (error: Throwable) {
                                        showError(error)
                                    } finally {
                                        busy = false
                                    }
                                }
                            }
                        ) { Text("Copy configuration") }
                    }
                    if (unitConfigured) {
                        Text("Configuration saved")
                        unitRooms.forEach { room -> Text("• $room FCU") }
                        Spacer(Modifier.height(8.dp))
                        Text("Work Progress", style = MaterialTheme.typography.titleMedium)
                        Text("Pipe and FCU work are tracked independently. Mark each stage manually when its status changes.")
                        Button(
                            enabled = !busy,
                            onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        workTracking = workRepository.load(selectedUnit!!.id, System.currentTimeMillis())
                                    } catch (error: Throwable) { showError(error) }
                                    finally { busy = false }
                                }
                            }
                        ) { Text("Refresh work progress") }
                        workTracking?.let { tracking ->
                            Text("PIPE SYSTEM", style = MaterialTheme.typography.titleSmall)
                            tracking.pipeStages.forEach { stage ->
                                WorkStageRow(
                                    stage = stage,
                                    busy = busy,
                                    onStatus = { status ->
                                        scope.launch {
                                            busy = true
                                            try {
                                                workRepository.updateStage(stage, status, System.currentTimeMillis())
                                                workTracking = workRepository.load(selectedUnit!!.id, System.currentTimeMillis())
                                            } catch (error: Throwable) { showError(error) }
                                            finally { busy = false }
                                        }
                                    }
                                )
                            }
                            tracking.fcuStages.forEach { (fcuId, stages) ->
                                Text(tracking.fcuLabels[fcuId] ?: "FCU $fcuId", style = MaterialTheme.typography.titleSmall)
                                stages.forEach { stage ->
                                    WorkStageRow(
                                        stage = stage,
                                        busy = busy,
                                        onStatus = { status ->
                                            scope.launch {
                                                busy = true
                                                try {
                                                    workRepository.updateStage(stage, status, System.currentTimeMillis())
                                                    workTracking = workRepository.load(selectedUnit!!.id, System.currentTimeMillis())
                                                } catch (error: Throwable) { showError(error) }
                                                finally { busy = false }
                                            }
                                        }
                                    )
                                }
                            }
                            ConsultantHandoverPanel(
                                locationId = selectedUnit!!.id,
                                fcuLabels = tracking.fcuLabels,
                                dao = dao
                            )
                        }
                    } else {
                        Text("Add the rooms that exist in this unit. Room lists are independent of unit type.")
                        OutlinedTextField(value = roomNameInput, onValueChange = { roomNameInput = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Room name") }, singleLine = true)
                        Button(enabled = roomNameInput.isNotBlank(), onClick = {
                            val name = roomNameInput.trim()
                            if (configuredRoomNames.none { it.equals(name, ignoreCase = true) }) configuredRoomNames.add(name)
                            roomNameInput = ""
                        }) { Text("Add room") }
                        configuredRoomNames.forEach { Text("• $it") }
                        Button(enabled = !busy && selectedUnitType.isNotBlank() && configuredRoomNames.isNotEmpty(), onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    unitRepository.createUnit(selectedUnit!!.id, selectedUnitType, configuredRoomNames.toList(), System.currentTimeMillis())
                                    unitConfigured = true
                                    unitRooms = configuredRoomNames.toList()
                                    workTracking = workRepository.load(selectedUnit!!.id, System.currentTimeMillis())
                                    message = "FCU configuration saved for $selectedUnitType."
                                } catch (error: Throwable) { showError(error) }
                                finally { busy = false }
                            }
                        }) { Text("Save FCU setup") }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}


@Composable
private fun WorkStageRow(
    stage: WorkStageExecutionEntity,
    busy: Boolean,
    onStatus: (ExecutionStatus) -> Unit
) {
    var confirmReopen by remember(stage.id) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stage.stageKey, style = MaterialTheme.typography.bodyMedium)
            Text(
                "Status: ${stage.status.name.replace('_', ' ')}",
                style = MaterialTheme.typography.bodySmall,
                color = if (stage.status == ExecutionStatus.COMPLETED) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stage.status != ExecutionStatus.COMPLETED) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(enabled = !busy, onClick = { onStatus(ExecutionStatus.IN_PROGRESS) }) { Text("Start") }
                    Button(enabled = !busy, onClick = { onStatus(ExecutionStatus.ON_HOLD) }) { Text("Hold") }
                    Button(enabled = !busy, onClick = { onStatus(ExecutionStatus.COMPLETED) }) { Text("Complete") }
                }
            } else {
                Button(enabled = !busy, onClick = { confirmReopen = true }) { Text("Reopen") }
            }
            stage.completedAt?.let { Text("Completed at: $it", style = MaterialTheme.typography.labelSmall) }
        }
    }
    if (confirmReopen) {
        AlertDialog(
            onDismissRequest = { confirmReopen = false },
            title = { Text("Reopen completed stage?") },
            text = { Text("The stage will return to In Progress. Its previous completion remains in the activity history.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReopen = false
                    onStatus(ExecutionStatus.IN_PROGRESS)
                }) { Text("Reopen") }
            },
            dismissButton = { TextButton(onClick = { confirmReopen = false }) { Text("Cancel") } }
        )
    }
}
