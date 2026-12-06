package com.example.chwtracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.CarryForwardStageRow
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.ExecutionStatus
import com.example.chwtracker.data.LocationType
import com.example.chwtracker.data.WorkerEntity
import com.example.chwtracker.data.WorkerAssignmentEntity
import com.example.chwtracker.data.UnitWorkTracking
import com.example.chwtracker.data.WorkStageExecutionEntity
import com.example.chwtracker.data.WorkTrackingRepository
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

enum class WorkAreaFilter { RESIDENTIAL, SERVICE }

suspend fun initializeProjectWorkTracking(dao: ChwDao, projectId: Long) {
    val repository = WorkTrackingRepository(dao)
    val now = System.currentTimeMillis()
    dao.getAssignableLocationsForProject(projectId).forEach { location ->
        when (location.type) {
            LocationType.ZONE -> repository.loadServiceZone(location.id, now)
            LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE -> {
                if (dao.getUnitConfiguration(location.id) != null) {
                    repository.load(location.id, now)
                }
            }
            else -> Unit
        }
    }
}

@Composable
fun WorkAreaListScreen(
    dao: ChwDao,
    projectId: Long?,
    area: WorkAreaFilter,
    onBack: () -> Unit,
    onOpenWork: (Long) -> Unit
) {
    var stages by remember { mutableStateOf<List<CarryForwardStageRow>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val title = if (area == WorkAreaFilter.RESIDENTIAL) "Residential Work" else "Service Work"
    val locationType = if (area == WorkAreaFilter.RESIDENTIAL) {
        setOf(LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE)
    } else setOf(LocationType.ZONE)

    LaunchedEffect(dao, projectId, area) {
        if (projectId == null) {
            stages = emptyList()
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            initializeProjectWorkTracking(dao, projectId)
            val allStages = dao.getCarryForwardStagesForProject(projectId)
            stages = allStages.filter { row -> dao.getLocation(row.locationId)?.type in locationType }
        } catch (failure: Exception) {
            error = failure.message ?: "$title could not be loaded."
        } finally {
            loading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 2.dp))
            Text("Back to Work")
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            if (area == WorkAreaFilter.RESIDENTIAL)
                "Execution queue for units and FCUs. Unit structure and FCU configuration remain in Units."
            else "Execution queue for service Parts/Zones and their registered FCU equipment.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Open stages", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(stages.size.toString(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Search location, scope or stage") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )
        if (projectId == null) Text("Select a project from Dashboard to view its work.")
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val filtered = stages.filter { row ->
            search.isBlank() || row.locationName.contains(search, true) ||
                row.scopeName.contains(search, true) || row.stageKey.contains(search, true) ||
                row.statusSummary.contains(search, true)
        }
        if (projectId != null && !loading && filtered.isEmpty() && error == null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(if (stages.isEmpty()) "No open $title stages found." else "No work matches this search.",
                    Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        filtered.forEach { stage ->
            Card(onClick = { onOpenWork(stage.locationId) }) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (area == WorkAreaFilter.RESIDENTIAL) Icons.Default.HomeWork else Icons.Default.Build,
                        contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stage.locationName, fontWeight = FontWeight.SemiBold)
                        Text("${stage.scopeName} · ${stage.workType} · ${stage.stageKey}", style = MaterialTheme.typography.bodySmall)
                        Text(stage.statusSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    Text("Open", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun WorkExecutionScreen(
    dao: ChwDao,
    projectId: Long?,
    locationId: Long?,
    onBack: () -> Unit,
    onOpenUnits: (Long) -> Unit,
    onOpenPeople: () -> Unit
) {
    val repository = remember(dao) { WorkTrackingRepository(dao) }
    val scope = rememberCoroutineScope()
    var locationName by remember(locationId) { mutableStateOf("") }
    var locationCode by remember(locationId) { mutableStateOf("") }
    var locationType by remember(locationId) { mutableStateOf<LocationType?>(null) }
    var tracking by remember(locationId) { mutableStateOf<UnitWorkTracking?>(null) }
    var loading by remember(locationId) { mutableStateOf(false) }
    var busy by remember(locationId) { mutableStateOf(false) }
    var message by remember(locationId) { mutableStateOf("") }
    var configurationMissing by remember(locationId) { mutableStateOf(false) }
    var assignedWorkers by remember(locationId, projectId) { mutableStateOf<List<Pair<WorkerEntity, WorkerAssignmentEntity>>>(emptyList()) }

    suspend fun reload() {
        val id = locationId ?: error("Select a work location.")
        val location = checkNotNull(dao.getLocation(id)) { "This work location no longer exists." }
        val actualProjectName = dao.getProjectNameForLocation(id)
        val selectedProject = projectId?.let { dao.getProjectById(it) }
        require(selectedProject != null && actualProjectName == selectedProject.name) {
            "This work item does not belong to the selected project."
        }
        locationName = location.displayName
        locationCode = location.code
        locationType = location.type
        configurationMissing = false
        tracking = when (location.type) {
            LocationType.ZONE -> repository.loadServiceZone(id, System.currentTimeMillis())
            LocationType.UNIT, LocationType.APARTMENT, LocationType.TOWNHOUSE -> {
                if (dao.getUnitConfiguration(id) == null) {
                    configurationMissing = true
                    null
                } else repository.load(id, System.currentTimeMillis())
            }
            else -> error("Choose a unit or service Part/Zone to manage its work.")
        }
        val currentProjectId = checkNotNull(projectId)
        assignedWorkers = dao.getActiveWorkersForProject(currentProjectId).mapNotNull { worker ->
            val assignment = dao.getActiveAssignmentForProject(worker.id, currentProjectId)
            if (assignment?.locationId == id) worker to assignment else null
        }
    }

    LaunchedEffect(locationId, projectId) {
        loading = true
        message = ""
        try { reload() }
        catch (failure: Exception) { message = failure.message ?: "Work details could not be loaded." }
        finally { loading = false }
    }

    val current = tracking
    val allStages = current?.let { it.pipeStages + it.fcuStages.values.flatten() }.orEmpty()
    val completed = allStages.count { it.status == ExecutionStatus.COMPLETED }
    val progress = if (allStages.isEmpty()) 0f else completed.toFloat() / allStages.size

    fun updateStage(stage: WorkStageExecutionEntity, status: ExecutionStatus, afterUpdate: suspend () -> Unit) {
        scope.launch {
            busy = true
            try {
                repository.updateStage(stage, status, System.currentTimeMillis())
                afterUpdate()
                message = "Stage updated successfully."
            } catch (failure: Exception) {
                message = failure.message ?: "Stage could not be updated."
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Text("Back to Work")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Work Details", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(if (locationName.isBlank()) "Selected work location" else "$locationName · $locationCode",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(enabled = !loading && !busy && locationId != null, onClick = {
                scope.launch {
                    loading = true
                    try { reload(); message = "Work data refreshed." }
                    catch (failure: Exception) { message = failure.message ?: "Refresh failed." }
                    finally { loading = false }
                }
            }) { Icon(Icons.Default.Refresh, contentDescription = null); Text("Refresh") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

        if (configurationMissing && locationId != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("FCU setup required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Configure this unit's rooms and FCUs in Units first. Work stages and execution history will remain managed here.")
                    Button(onClick = { onOpenUnits(locationId) }) { Text("Open unit configuration") }
                }
            }
        }
        if (current != null) {
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Execution Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("$completed / ${allStages.size} stages complete", modifier = Modifier.weight(1f))
                        Text("${(progress * 100).toInt()}%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("Location type: ${locationType?.name?.replace('_', ' ')}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Assigned Crew · ${assignedWorkers.size}", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = onOpenPeople) { Text("Manage People") }
            }
            if (assignedWorkers.isEmpty()) {
                Text("No workers are assigned to this location yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                assignedWorkers.forEach { (worker, assignment) ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(worker.fullName, fontWeight = FontWeight.SemiBold)
                            Text("${worker.workerCode} · ${worker.jobTitle.name.replace('_', ' ')}",
                                style = MaterialTheme.typography.bodySmall)
                            Text("${assignment.workType.name} · ${assignment.stageKey}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (current.pipeStages.isNotEmpty()) {
                Text("PIPE SYSTEM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                current.pipeStages.forEach { stage ->
                    WorkExecutionStageCard(stage, busy) { status -> updateStage(stage, status) { reload() } }
                }
            }
            current.fcuStages.forEach { (id, stages) ->
                Text(current.fcuLabels[id] ?: "FCU $id", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                stages.forEach { stage ->
                    WorkExecutionStageCard(stage, busy) { status -> updateStage(stage, status) { reload() } }
                }
            }
            if (locationId != null) ConsultantHandoverPanel(locationId, current.fcuLabels, dao)
        }
        if (!loading && current == null && !configurationMissing && message.isBlank()) {
            Text("No execution details are available for this location.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WorkExecutionStageCard(
    stage: WorkStageExecutionEntity,
    busy: Boolean,
    onStatus: (ExecutionStatus) -> Unit
) {
    var confirmReopen by remember(stage.id) { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(stage.stageKey, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Status: ${stage.status.name.replace('_', ' ')}",
                color = if (stage.status == ExecutionStatus.COMPLETED) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                when (stage.status) {
                    ExecutionStatus.NOT_READY -> {
                        Button(enabled = !busy, onClick = { onStatus(ExecutionStatus.READY) }) { Text("Mark Ready") }
                    }
                    ExecutionStatus.COMPLETED -> {
                        OutlinedButton(enabled = !busy, onClick = { confirmReopen = true }) { Text("Reopen") }
                    }
                    else -> {
                        Button(enabled = !busy, onClick = { onStatus(ExecutionStatus.IN_PROGRESS) }) { Text("Start") }
                        OutlinedButton(enabled = !busy, onClick = { onStatus(ExecutionStatus.ON_HOLD) }) { Text("Hold") }
                        Button(enabled = !busy, onClick = { onStatus(ExecutionStatus.COMPLETED) }) { Text("Complete") }
                    }
                }
            }
            stage.startedAt?.let { Text("Started: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))}", style = MaterialTheme.typography.labelSmall) }
            stage.completedAt?.let { Text("Completed: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))}", style = MaterialTheme.typography.labelSmall) }
        }
    }
    if (confirmReopen) {
        AlertDialog(
            onDismissRequest = { confirmReopen = false },
            title = { Text("Reopen completed stage?") },
            text = { Text("The stage returns to In Progress. Its previous completion remains in the activity history.") },
            confirmButton = {
                TextButton(onClick = { confirmReopen = false; onStatus(ExecutionStatus.IN_PROGRESS) }) { Text("Reopen") }
            },
            dismissButton = { TextButton(onClick = { confirmReopen = false }) { Text("Cancel") } }
        )
    }
}
