package com.example.chwtracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.AttendanceStatus
import com.example.chwtracker.data.ChwDatabaseProvider
import com.example.chwtracker.data.TeamEntity
import com.example.chwtracker.data.WorkerEntity
import com.example.chwtracker.data.WorkerJobTitle
import com.example.chwtracker.data.WorkType
import com.example.chwtracker.data.WorkGroupEntity
import com.example.chwtracker.data.LocationEntity
import com.example.chwtracker.data.WorkTrackingRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class WorkforceRow(
    val worker: WorkerEntity,
    val teamName: String,
    val attendance: AttendanceStatus?,
    val isAssigned: Boolean,
    val assignment: com.example.chwtracker.data.WorkerAssignmentEntity?
)

@Composable
fun WorkforceScreen() {
    val context = LocalContext.current
    val dao = remember(context) { ChwDatabaseProvider.get(context).chwDao() }
    val scope = rememberCoroutineScope()
    var workers by remember { mutableStateOf<List<WorkforceRow>>(emptyList()) }
    var teams by remember { mutableStateOf<List<TeamEntity>>(emptyList()) }
    var activeGroups by remember { mutableStateOf<List<WorkGroupEntity>>(emptyList()) }
    var transferWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var targetGroupId by remember { mutableStateOf<Long?>(null) }
    var transferGroupMenu by remember { mutableStateOf(false) }
    var groupToClose by remember { mutableStateOf<WorkGroupEntity?>(null) }
    var selectedTeamId by remember { mutableStateOf<Long?>(null) }
    var teamName by remember { mutableStateOf("") }
    var workerCode by remember { mutableStateOf("") }
    var workerName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(WorkerJobTitle.HELPER) }
    var teamMenu by remember { mutableStateOf(false) }
    var roleMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val today = remember { LocalDate.now().toString() }

    LaunchedEffect(reload) {
        try {
            teams = dao.getActiveTeams()
            activeGroups = dao.getActiveWorkGroups()
            if (selectedTeamId == null || teams.none { it.id == selectedTeamId }) selectedTeamId = teams.firstOrNull()?.id
            val attendance = dao.getAttendanceForDate(today).associateBy { it.workerId }
            workers = dao.getActiveWorkers().map { worker ->
                val membership = dao.getPrimaryMembership(worker.id)
                val assignment = dao.getActiveAssignment(worker.id)
                WorkforceRow(worker, teams.firstOrNull { it.id == membership?.teamId }?.name ?: "No primary team", attendance[worker.id]?.status, assignment != null, assignment)
            }
            error = null
        } catch (e: Exception) {
            error = e.message ?: "Unable to load workforce data"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Workforce", style = MaterialTheme.typography.headlineSmall)
        Text("Manage workers, primary teams and today's attendance", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Today: $today", style = MaterialTheme.typography.labelLarge)

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Teams", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = teamName, onValueChange = { teamName = it }, label = { Text("New team name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && teamName.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try { dao.createTeam(teamName, System.currentTimeMillis()); teamName = ""; reload++ }
                        catch (e: Exception) { error = e.message ?: "Could not create team" }
                        finally { busy = false }
                    }
                }) { Text("Add Team") }
                if (teams.isNotEmpty()) Text("Active teams: " + teams.joinToString { it.name }, style = MaterialTheme.typography.bodySmall)
            }
        }

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Worker", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = workerCode, onValueChange = { workerCode = it }, label = { Text("Worker ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = workerName, onValueChange = { workerName = it }, label = { Text("Full name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        OutlinedButton(onClick = { roleMenu = true }, modifier = Modifier.fillMaxWidth()) { Text(selectedRole.name.replace('_', ' ')) }
                        DropdownMenu(expanded = roleMenu, onDismissRequest = { roleMenu = false }) {
                            WorkerJobTitle.entries.forEach { role ->
                                DropdownMenuItem(text = { Text(role.name.replace('_', ' ')) }, onClick = { selectedRole = role; roleMenu = false })
                            }
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        OutlinedButton(onClick = { teamMenu = true }, enabled = teams.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                            Text(teams.firstOrNull { it.id == selectedTeamId }?.name ?: "Select team")
                        }
                        DropdownMenu(expanded = teamMenu, onDismissRequest = { teamMenu = false }) {
                            teams.forEach { team ->
                                DropdownMenuItem(text = { Text(team.name) }, onClick = { selectedTeamId = team.id; teamMenu = false })
                            }
                        }
                    }
                }
                Button(enabled = !busy && workerCode.isNotBlank() && workerName.isNotBlank() && selectedTeamId != null, onClick = {
                    scope.launch {
                        busy = true
                        try {
                            dao.createWorkerWithPrimaryTeam(
                                WorkerEntity(workerCode = workerCode, fullName = workerName, jobTitle = selectedRole, createdAt = System.currentTimeMillis()),
                                checkNotNull(selectedTeamId)
                            )
                            workerCode = ""
                            workerName = ""
                            reload++
                        } catch (e: Exception) { error = e.message ?: "Could not add worker" }
                        finally { busy = false }
                    }
                }) { Text("Save Worker") }
                if (teams.isEmpty()) Text("Create a team before adding workers.", color = MaterialTheme.colorScheme.error)
            }
        }

        WorkGroupAssignmentPanel(dao = dao, workers = workers, today = today, onSaved = { reload++ })
        if (activeGroups.isNotEmpty()) {
            Text("Active temporary groups", style = MaterialTheme.typography.titleMedium)
            activeGroups.forEach { group ->
                Card {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(group.name, modifier = Modifier.weight(1f))
                        OutlinedButton(enabled = !busy, onClick = { groupToClose = group }) { Text("End group") }
                    }
                }
            }
        }
        Text("Workers (${workers.size})", style = MaterialTheme.typography.titleLarge)
        if (workers.isEmpty()) Text("No workers added yet. Add your real site roster to get started.")
        workers.forEach { row ->
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.worker.fullName, style = MaterialTheme.typography.titleMedium)
                    Text("${row.worker.workerCode} • ${row.worker.jobTitle.name.replace('_', ' ')} • ${row.teamName}", style = MaterialTheme.typography.bodySmall)
                    Text("Attendance: ${row.attendance?.name?.replace('_', ' ') ?: "Not recorded"}", style = MaterialTheme.typography.labelMedium)
                    if (row.isAssigned) {
                        Text("Currently assigned", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                        row.assignment?.let { assignment ->
                            Text("Location #${assignment.locationId} • ${assignment.workType.name} • ${assignment.stageKey}", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(enabled = !busy && activeGroups.any { it.id != row.assignment?.workGroupId }, onClick = {
                            transferWorker = row.worker
                            targetGroupId = activeGroups.firstOrNull { it.id != row.assignment?.workGroupId }?.id
                        }) { Text("Move to another group") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy && row.attendance != AttendanceStatus.PRESENT, onClick = {
                            scope.launch {
                                busy = true
                                try { dao.recordAttendance(row.worker.id, today, AttendanceStatus.PRESENT, System.currentTimeMillis()); reload++ }
                                catch (e: Exception) { error = e.message ?: "Could not record attendance" }
                                finally { busy = false }
                            }
                        }) { Text("Present") }
                        OutlinedButton(enabled = !busy && row.attendance != AttendanceStatus.ABSENT, onClick = {
                            scope.launch {
                                busy = true
                                try { dao.recordAttendance(row.worker.id, today, AttendanceStatus.ABSENT, System.currentTimeMillis()); reload++ }
                                catch (e: Exception) { error = e.message ?: "Could not record attendance" }
                                finally { busy = false }
                            }
                        }) { Text("Absent") }
                    }
                }
            }
        }
        groupToClose?.let { group ->
            AlertDialog(
                onDismissRequest = { if (!busy) groupToClose = null },
                title = { Text("End temporary group?") },
                text = { Text("${group.name} will end now. Active assignments will close, but no work stage will be marked Completed.") },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try { dao.closeTemporaryWorkGroup(group.id, System.currentTimeMillis()); groupToClose = null; reload++ }
                            catch (e: Exception) { error = e.message ?: "Could not end group" }
                            finally { busy = false }
                        }
                    }) { Text("End group") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { groupToClose = null }) { Text("Cancel") } }
            )
        }
        transferWorker?.let { worker ->
            val currentGroupId = workers.firstOrNull { it.worker.id == worker.id }?.assignment?.workGroupId
            val destinationGroups = activeGroups.filter { it.id != currentGroupId }
            AlertDialog(
                onDismissRequest = { if (!busy) { transferWorker = null; targetGroupId = null } },
                title = { Text("Transfer ${worker.fullName}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("The current assignment will end immediately. The previous work stage will remain incomplete.")
                        OutlinedButton(onClick = { transferGroupMenu = true }, enabled = destinationGroups.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                            Text(destinationGroups.firstOrNull { it.id == targetGroupId }?.name ?: "Select destination group")
                        }
                        DropdownMenu(expanded = transferGroupMenu, onDismissRequest = { transferGroupMenu = false }) {
                            destinationGroups.forEach { group ->
                                DropdownMenuItem(text = { Text(group.name) }, onClick = { targetGroupId = group.id; transferGroupMenu = false })
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = !busy && targetGroupId != null, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val destination = checkNotNull(dao.getActiveAssignmentsForGroup(checkNotNull(targetGroupId)).firstOrNull()) { "Destination group has no active task" }
                                val now = System.currentTimeMillis()
                                dao.transferWorkerWithEvent(worker.id, destination.copy(id = 0, workerId = worker.id, startedAt = now, endedAt = null), now)
                                transferWorker = null
                                targetGroupId = null
                                reload++
                            } catch (e: Exception) { error = e.message ?: "Could not transfer worker" }
                            finally { busy = false }
                        }
                    }) { Text("Confirm Transfer") }
                },
                dismissButton = {
                    TextButton(enabled = !busy, onClick = { transferWorker = null; targetGroupId = null }) { Text("Cancel") }
                }
            )
        }
        error?.let { message ->
            AlertDialog(onDismissRequest = { error = null }, title = { Text("Workforce error") },
                text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } })
        }
        Spacer(Modifier.height(8.dp))
    }
}


@Composable
private fun WorkGroupAssignmentPanel(
    dao: com.example.chwtracker.data.ChwDao,
    workers: List<WorkforceRow>,
    today: String,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var locations by remember { mutableStateOf<List<LocationEntity>>(emptyList()) }
    var selectedLocationId by remember { mutableStateOf<Long?>(null) }
    var selectedWorkerIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var groupName by remember { mutableStateOf("") }
    var workType by remember { mutableStateOf(WorkType.PIPE) }
    var stageKey by remember { mutableStateOf(WorkTrackingRepository.PIPE_STAGES.first()) }
    var locationMenu by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    var stageMenu by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            locations = dao.getAssignableLocations()
            if (selectedLocationId == null) selectedLocationId = locations.firstOrNull()?.id
        } catch (e: Exception) { error = e.message ?: "Unable to load work locations" }
    }

    val stages = if (workType == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES else WorkTrackingRepository.FCU_STAGES
    val availableWorkers = workers.filter { it.attendance == AttendanceStatus.PRESENT && !it.isAssigned }

    Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Create temporary work group", style = MaterialTheme.typography.titleMedium)
            Text("Only workers marked Present and not currently assigned can be selected.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = groupName, onValueChange = { groupName = it }, label = { Text("Group name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { locationMenu = true }, enabled = locations.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                val selected = locations.firstOrNull { it.id == selectedLocationId }
                Text(selected?.let { "${it.displayName} (${it.code})" } ?: "Select work location")
            }
            DropdownMenu(expanded = locationMenu, onDismissRequest = { locationMenu = false }) {
                locations.forEach { location ->
                    DropdownMenuItem(text = { Text("${location.displayName} (${location.code})") }, onClick = { selectedLocationId = location.id; locationMenu = false })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.weight(1f)) { Text(workType.name) }
                DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                    WorkType.entries.forEach { type ->
                        DropdownMenuItem(text = { Text(type.name) }, onClick = {
                            workType = type
                            stageKey = if (type == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES.first() else WorkTrackingRepository.FCU_STAGES.first()
                            typeMenu = false
                        })
                    }
                }
                OutlinedButton(onClick = { stageMenu = true }, modifier = Modifier.weight(1f)) { Text(stageKey) }
                DropdownMenu(expanded = stageMenu, onDismissRequest = { stageMenu = false }) {
                    stages.forEach { stage ->
                        DropdownMenuItem(text = { Text(stage) }, onClick = { stageKey = stage; stageMenu = false })
                    }
                }
            }
            Text("Available workers (${availableWorkers.size})", style = MaterialTheme.typography.labelLarge)
            if (availableWorkers.isEmpty()) Text("Mark workers Present before assigning them.", style = MaterialTheme.typography.bodySmall)
            availableWorkers.forEach { row ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = row.worker.id in selectedWorkerIds, onCheckedChange = { checked ->
                        selectedWorkerIds = if (checked) selectedWorkerIds + row.worker.id else selectedWorkerIds - row.worker.id
                    })
                    Column {
                        Text(row.worker.fullName)
                        Text(row.worker.workerCode, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Button(enabled = !busy && groupName.isNotBlank() && selectedLocationId != null && selectedWorkerIds.isNotEmpty(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        dao.createAndAssignWorkGroup(
                            name = groupName,
                            workerIds = selectedWorkerIds.toList(),
                            locationId = checkNotNull(selectedLocationId),
                            workType = workType,
                            stageKey = stageKey,
                            workDate = today,
                            startedAt = System.currentTimeMillis()
                        )
                        groupName = ""
                        selectedWorkerIds = emptySet()
                        error = null
                        onSaved()
                    } catch (e: Exception) { error = e.message ?: "Could not create work group" }
                    finally { busy = false }
                }
            }) { Text("Create Group & Assign") }
            if (locations.isEmpty()) Text("Import a project first to create assignable locations.", style = MaterialTheme.typography.bodySmall)
            error?.let { message ->
                AlertDialog(onDismissRequest = { error = null }, title = { Text("Assignment error") },
                    text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } })
            }
        }
    }
}
