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
import com.example.chwtracker.data.PlanKind
import com.example.chwtracker.data.DailyPlanEntity
import com.example.chwtracker.data.PlannedAssignmentDraft
import com.example.chwtracker.data.PlannedAssignmentEntity
import com.example.chwtracker.data.PlannedWorkerPosition
import com.example.chwtracker.data.CarryForwardStageRow
import com.example.chwtracker.data.WorkTrackingRepository
import com.example.chwtracker.data.TeamMovementHistoryRow
import com.example.chwtracker.data.AssignmentMovementHistoryRow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.text.DateFormat
import java.util.Date

private data class WorkforceRow(
    val worker: WorkerEntity,
    val teamName: String,
    val teamId: Long?,
    val attendance: AttendanceStatus?,
    val isAssigned: Boolean,
    val assignment: com.example.chwtracker.data.WorkerAssignmentEntity?
)

@Composable
fun WorkforceScreen(projectId: Long?) {
    if (projectId == null) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Select a project first", style = MaterialTheme.typography.titleLarge)
            Text("Workforce, attendance and daily plans are kept separately for each project.")
        }
        return
    }
    val context = LocalContext.current
    val dao = remember(context) { ChwDatabaseProvider.get(context).chwDao() }
    val scope = rememberCoroutineScope()
    var workers by remember { mutableStateOf<List<WorkforceRow>>(emptyList()) }
    var teams by remember { mutableStateOf<List<TeamEntity>>(emptyList()) }
    var activeGroups by remember { mutableStateOf<List<WorkGroupEntity>>(emptyList()) }
    var teamMovementHistory by remember { mutableStateOf<List<TeamMovementHistoryRow>>(emptyList()) }
    var assignmentMovementHistory by remember { mutableStateOf<List<AssignmentMovementHistoryRow>>(emptyList()) }
    var transferWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var targetGroupId by remember { mutableStateOf<Long?>(null) }
    var transferGroupMenu by remember { mutableStateOf(false) }
    var renamingTeam by remember { mutableStateOf<TeamEntity?>(null) }
    var renamedTeamName by remember { mutableStateOf("") }
    var archivingTeam by remember { mutableStateOf<TeamEntity?>(null) }
    var editingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var editedWorkerName by remember { mutableStateOf("") }
    var editedWorkerRole by remember { mutableStateOf(WorkerJobTitle.HELPER) }
    var editRoleMenu by remember { mutableStateOf(false) }
    var changingTeamWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var newPrimaryTeamId by remember { mutableStateOf<Long?>(null) }
    var changeTeamMenu by remember { mutableStateOf(false) }
    var archivingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var groupToClose by remember { mutableStateOf<WorkGroupEntity?>(null) }
    var confirmEndWorkday by remember { mutableStateOf(false) }
    var endWorkdayResult by remember { mutableStateOf<Int?>(null) }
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

    LaunchedEffect(projectId, reload) {
        try {
            teams = dao.getActiveTeamsForProject(projectId)
            activeGroups = dao.getActiveWorkGroupsForProject(projectId)
            teamMovementHistory = dao.getTeamMovementHistoryForProject(projectId, 30)
            assignmentMovementHistory = dao.getAssignmentMovementHistoryForProject(projectId, 30)
            if (selectedTeamId == null || teams.none { it.id == selectedTeamId }) selectedTeamId = teams.firstOrNull()?.id
            val attendance = dao.getAttendanceForProjectDate(projectId, today).associateBy { it.workerId }
            workers = dao.getActiveWorkersForProject(projectId).map { worker ->
                val membership = dao.getPrimaryMembershipForProject(worker.id, projectId)
                val assignment = dao.getActiveAssignmentForProject(worker.id, projectId)
                WorkforceRow(worker, teams.firstOrNull { it.id == membership?.teamId }?.name ?: "No primary team", membership?.teamId, attendance[worker.id]?.status, assignment != null, assignment)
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
                Text("End of workday", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Close today's active worker assignments and temporary groups. Unfinished work stages remain In Progress or On Hold and are never marked Completed automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(enabled = !busy, onClick = { confirmEndWorkday = true }) {
                    Text("End today's workday")
                }
                endWorkdayResult?.let { count ->
                    Text("Workday closed. $count worker assignment(s) were ended; unfinished stages were preserved.",
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Card {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Teams", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(value = teamName, onValueChange = { teamName = it }, label = { Text("New team name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && teamName.isNotBlank(), onClick = {
                    scope.launch {
                        busy = true
                        try { dao.createTeamForProject(projectId, teamName, System.currentTimeMillis()); teamName = ""; reload++ }
                        catch (e: Exception) { error = e.message ?: "Could not create team" }
                        finally { busy = false }
                    }
                }) { Text("Add Team") }
                if (teams.isNotEmpty()) {
                    Text("Active teams", style = MaterialTheme.typography.labelLarge)
                    teams.forEach { team ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text(team.name, modifier = Modifier.weight(1f))
                            OutlinedButton(enabled = !busy, onClick = { renamingTeam = team; renamedTeamName = team.name }) { Text("Rename") }
                            TextButton(enabled = !busy, onClick = { archivingTeam = team }) { Text("Archive") }
                        }
                    }
                }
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

        WorkGroupAssignmentPanel(dao = dao, projectId = projectId, workers = workers, today = today, onSaved = { reload++ })
        DailyPlanningPanel(dao = dao, projectId = projectId, workers = workers, refreshKey = reload, onSaved = { reload++ })
        Text("Team membership history", style = MaterialTheme.typography.titleLarge)
        if (teamMovementHistory.isEmpty()) {
            Text("Team changes will appear here as workers move between primary teams.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            teamMovementHistory.forEach { item ->
                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${item.workerName} · ${item.workerCode}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${item.previousTeamName ?: "Initial team"} → ${item.teamName}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.startedAt))} · ${if (item.endedAt == null) "Current team" else "Ended ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.endedAt))}"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Text("Work assignment history", style = MaterialTheme.typography.titleLarge)
        if (assignmentMovementHistory.isEmpty()) {
            Text("Work assignment transfers will appear here as workers move between tasks.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            assignmentMovementHistory.forEach { item ->
                Card {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${item.workerName} · ${item.workerCode}", style = MaterialTheme.typography.titleSmall)
                        val previous = item.previousLocationName?.let { name ->
                            "$name · ${item.previousWorkType?.name ?: ""} · ${item.previousStageKey ?: ""}"
                        } ?: "Initial assignment"
                        Text(
                            "$previous → ${item.locationName} · ${item.workType.name} · ${item.stageKey}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.startedAt))} · ${if (item.endedAt == null) "Active assignment" else "Ended ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.endedAt))}"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(enabled = !busy, onClick = {
                            editingWorker = row.worker
                            editedWorkerName = row.worker.fullName
                            editedWorkerRole = row.worker.jobTitle
                        }) { Text("Edit") }
                        OutlinedButton(enabled = !busy && teams.any { it.id != row.teamId }, onClick = {
                            changingTeamWorker = row.worker
                            newPrimaryTeamId = teams.firstOrNull { it.id != row.teamId }?.id
                        }) { Text("Change team") }
                        TextButton(enabled = !busy, onClick = { archivingWorker = row.worker }) { Text("Archive") }
                    }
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
                                try { dao.recordAttendanceForProject(projectId, row.worker.id, today, AttendanceStatus.PRESENT, System.currentTimeMillis()); reload++ }
                                catch (e: Exception) { error = e.message ?: "Could not record attendance" }
                                finally { busy = false }
                            }
                        }) { Text("Present") }
                        OutlinedButton(enabled = !busy && row.attendance != AttendanceStatus.ABSENT, onClick = {
                            scope.launch {
                                busy = true
                                try { dao.recordAttendanceForProject(projectId, row.worker.id, today, AttendanceStatus.ABSENT, System.currentTimeMillis()); reload++ }
                                catch (e: Exception) { error = e.message ?: "Could not record attendance" }
                                finally { busy = false }
                            }
                        }) { Text("Absent") }
                    }
                }
            }
        }

        Text("Worker Movement History", style = MaterialTheme.typography.titleLarge)
        Text("Primary-team changes and work-location transfers are retained as separate timelines.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (teamMovementHistory.isEmpty() && assignmentMovementHistory.isEmpty()) {
            Text("No worker movements have been recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (teamMovementHistory.isNotEmpty()) {
            Text("Primary Team History", style = MaterialTheme.typography.titleMedium)
            teamMovementHistory.forEach { movement ->
                Card {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${movement.workerName} · ${movement.workerCode}", style = MaterialTheme.typography.titleSmall)
                        Text("${movement.previousTeamName ?: "Initial team"} → ${movement.teamName}")
                        Text("Started ${formatMovementTime(movement.startedAt)}" +
                            (movement.endedAt?.let { " · Ended ${formatMovementTime(it)}" } ?: " · Current membership"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (assignmentMovementHistory.isNotEmpty()) {
            Text("Work Assignment History", style = MaterialTheme.typography.titleMedium)
            assignmentMovementHistory.forEach { movement ->
                Card {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${movement.workerName} · ${movement.workerCode}", style = MaterialTheme.typography.titleSmall)
                        Text("${movement.previousLocationName ?: "No previous assignment"} → ${movement.locationName}")
                        Text("${movement.workType.name} · ${movement.stageKey}" +
                            (movement.groupName?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall)
                        Text("Started ${formatMovementTime(movement.startedAt)}" +
                            (movement.endedAt?.let { " · Ended ${formatMovementTime(it)}" } ?: " · Current assignment"),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (movement.previousLocationName != null) {
                            Text("Previous task: ${movement.previousWorkType?.name ?: "—"} · ${movement.previousStageKey ?: "—"}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        renamingTeam?.let { team ->
            AlertDialog(
                onDismissRequest = { if (!busy) renamingTeam = null },
                title = { Text("Rename team") },
                text = { OutlinedTextField(value = renamedTeamName, onValueChange = { renamedTeamName = it }, label = { Text("Team name") }, singleLine = true) },
                confirmButton = {
                    Button(enabled = !busy && renamedTeamName.isNotBlank(), onClick = {
                        scope.launch {
                            busy = true
                            try { dao.renameTeam(team.id, renamedTeamName, System.currentTimeMillis()); renamingTeam = null; reload++ }
                            catch (e: Exception) { error = e.message ?: "Could not rename team" }
                            finally { busy = false }
                        }
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { renamingTeam = null }) { Text("Cancel") } }
            )
        }
        archivingTeam?.let { team ->
            AlertDialog(
                onDismissRequest = { if (!busy) archivingTeam = null },
                title = { Text("Archive team?") },
                text = { Text("Archive ${team.name}? Move all workers to another primary team first. Historical records will be preserved.") },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try { dao.archiveTeam(team.id, System.currentTimeMillis()); archivingTeam = null; reload++ }
                            catch (e: Exception) { error = e.message ?: "Could not archive team" }
                            finally { busy = false }
                        }
                    }) { Text("Archive") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { archivingTeam = null }) { Text("Cancel") } }
            )
        }
        editingWorker?.let { worker ->
            AlertDialog(
                onDismissRequest = { if (!busy) editingWorker = null },
                title = { Text("Edit worker") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Worker ID: ${worker.workerCode}", style = MaterialTheme.typography.labelMedium)
                        OutlinedTextField(value = editedWorkerName, onValueChange = { editedWorkerName = it }, label = { Text("Full name") }, singleLine = true)
                        OutlinedButton(onClick = { editRoleMenu = true }) { Text(editedWorkerRole.name.replace('_', ' ')) }
                        DropdownMenu(expanded = editRoleMenu, onDismissRequest = { editRoleMenu = false }) {
                            WorkerJobTitle.entries.forEach { role ->
                                DropdownMenuItem(text = { Text(role.name.replace('_', ' ')) }, onClick = { editedWorkerRole = role; editRoleMenu = false })
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = !busy && editedWorkerName.isNotBlank(), onClick = {
                        scope.launch {
                            busy = true
                            try { dao.updateWorkerProfile(worker.id, editedWorkerName, editedWorkerRole, System.currentTimeMillis()); editingWorker = null; reload++ }
                            catch (e: Exception) { error = e.message ?: "Could not update worker" }
                            finally { busy = false }
                        }
                    }) { Text("Save changes") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { editingWorker = null }) { Text("Cancel") } }
            )
        }
        changingTeamWorker?.let { worker ->
            val options = teams.filter { it.id != workers.firstOrNull { row -> row.worker.id == worker.id }?.teamId }
            AlertDialog(
                onDismissRequest = { if (!busy) changingTeamWorker = null },
                title = { Text("Change primary team") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("The worker's current team membership will end at the transfer time.")
                        OutlinedButton(onClick = { changeTeamMenu = true }, enabled = options.isNotEmpty()) {
                            Text(options.firstOrNull { it.id == newPrimaryTeamId }?.name ?: "Select team")
                        }
                        DropdownMenu(expanded = changeTeamMenu, onDismissRequest = { changeTeamMenu = false }) {
                            options.forEach { team ->
                                DropdownMenuItem(text = { Text(team.name) }, onClick = { newPrimaryTeamId = team.id; changeTeamMenu = false })
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = !busy && newPrimaryTeamId != null, onClick = {
                        scope.launch {
                            busy = true
                            try { dao.moveWorkerToTeamWithEvent(worker.id, checkNotNull(newPrimaryTeamId), System.currentTimeMillis()); changingTeamWorker = null; reload++ }
                            catch (e: Exception) { error = e.message ?: "Could not change team" }
                            finally { busy = false }
                        }
                    }) { Text("Confirm team change") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { changingTeamWorker = null }) { Text("Cancel") } }
            )
        }
        archivingWorker?.let { worker ->
            AlertDialog(
                onDismissRequest = { if (!busy) archivingWorker = null },
                title = { Text("Archive worker?") },
                text = { Text("Archive ${worker.fullName}? Their history will remain. Active assignments and temporary-group membership must be closed first.") },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try { dao.archiveWorker(worker.id, System.currentTimeMillis()); archivingWorker = null; reload++ }
                            catch (e: Exception) { error = e.message ?: "Could not archive worker" }
                            finally { busy = false }
                        }
                    }) { Text("Archive") }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { archivingWorker = null }) { Text("Cancel") } }
            )
        }
        if (confirmEndWorkday) {
            AlertDialog(
                onDismissRequest = { if (!busy) confirmEndWorkday = false },
                title = { Text("End today's workday?") },
                text = {
                    Text("All active assignments and temporary groups will be closed at the current time. No Pipe or FCU stage will be marked Completed. Workers can be assigned again on the next workday, and the full movement history will remain.")
                },
                confirmButton = {
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try {
                                endWorkdayResult = dao.endWorkday(projectId, today, System.currentTimeMillis())
                                confirmEndWorkday = false
                                reload++
                            } catch (e: Exception) {
                                error = e.message ?: "Could not end today's workday"
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text(if (busy) "Closing…" else "Confirm end of day") }
                },
                dismissButton = {
                    TextButton(enabled = !busy, onClick = { confirmEndWorkday = false }) { Text("Cancel") }
                }
            )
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


private fun formatMovementTime(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))


@Composable
private fun WorkGroupAssignmentPanel(
    dao: com.example.chwtracker.data.ChwDao,
    projectId: Long,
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

    LaunchedEffect(projectId) {
        try {
            locations = dao.getAssignableLocationsForProject(projectId)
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


@Composable
private fun DailyPlanningPanel(
    dao: com.example.chwtracker.data.ChwDao,
    projectId: Long,
    workers: List<WorkforceRow>,
    refreshKey: Int,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var planDate by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var kind by remember { mutableStateOf(PlanKind.ORIGINAL) }
    var locations by remember { mutableStateOf<List<LocationEntity>>(emptyList()) }
    var attendance by remember { mutableStateOf<Map<Long, AttendanceStatus>>(emptyMap()) }
    var plan by remember { mutableStateOf<DailyPlanEntity?>(null) }
    var drafts by remember { mutableStateOf<List<PlannedAssignmentDraft>>(emptyList()) }
    var storedAssignments by remember { mutableStateOf<List<PlannedAssignmentEntity>>(emptyList()) }
    var carryForwardStages by remember { mutableStateOf<List<CarryForwardStageRow>>(emptyList()) }
    var selectedLocationId by remember { mutableStateOf<Long?>(null) }
    var workType by remember { mutableStateOf(WorkType.PIPE) }
    var stageKey by remember { mutableStateOf(WorkTrackingRepository.PIPE_STAGES.first()) }
    var selectedWorkerIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var locationMenu by remember { mutableStateOf(false) }
    var typeMenu by remember { mutableStateOf(false) }
    var stageMenu by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableStateOf(0) }

    LaunchedEffect(projectId, planDate, kind, revision, refreshKey) {
        loading = true
        try {
            locations = dao.getAssignableLocationsForProject(projectId)
            carryForwardStages = dao.getCarryForwardStagesForProject(projectId)
            attendance = dao.getAttendanceForProjectDate(projectId, planDate).associate { it.workerId to it.status }
            plan = dao.getDailyPlan(projectId, planDate, kind)
            val existing = plan
            storedAssignments = if (existing == null) emptyList() else dao.getPlannedAssignments(existing.id)
            drafts = storedAssignments.map { assignment ->
                PlannedAssignmentDraft(
                    locationId = assignment.locationId,
                    workType = assignment.workType,
                    stageKey = assignment.stageKey,
                    workers = dao.getPlannedWorkers(assignment.id).map { PlannedWorkerPosition(it.workerId, it.isVacantPosition) },
                    workItemId = assignment.workItemId
                )
            }
            selectedLocationId = selectedLocationId?.takeIf { id -> locations.any { it.id == id } } ?: locations.firstOrNull()?.id
            selectedWorkerIds = emptySet()
            error = null
        } catch (e: Exception) {
            error = e.message ?: "Unable to load daily plan"
        } finally {
            loading = false
        }
    }

    val usedWorkerIds = drafts.flatMap { it.workers }.map { it.workerId }.toSet()
    val eligibleWorkers = workers.filter { row ->
        row.worker.id !in usedWorkerIds && (kind == PlanKind.ORIGINAL || attendance[row.worker.id] == AttendanceStatus.PRESENT)
    }

    Card {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Daily planning", style = MaterialTheme.typography.titleLarge)
            Text("Save the original plan first. On the work date, record attendance and prepare the actual execution plan. Absent workers remain visible as vacant positions until you choose replacements.")
            OutlinedTextField(
                value = planDate,
                onValueChange = { planDate = it.trim() },
                label = { Text("Plan date (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !loading, onClick = { kind = PlanKind.ORIGINAL; revision++ }) {
                    Text(if (kind == PlanKind.ORIGINAL) "✓ Original plan" else "Original plan")
                }
                OutlinedButton(enabled = !loading, onClick = { kind = PlanKind.ACTUAL; revision++ }) {
                    Text(if (kind == PlanKind.ACTUAL) "✓ Actual plan" else "Actual plan")
                }
            }
            Text(
                when (kind) {
                    PlanKind.ORIGINAL -> "Planned workforce before attendance is known."
                    PlanKind.ACTUAL -> "Only workers with attendance recorded for this date can be included. Present workers are assigned; absent workers are retained as vacant positions."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            plan?.let {
                Text(
                    if (it.finalizedAt == null) "Saved draft • editable" else "Finalized • read-only",
                    color = if (it.finalizedAt == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.labelLarge
                )
            } ?: Text("Not saved yet", style = MaterialTheme.typography.labelMedium)

            if (kind == PlanKind.ACTUAL && plan == null && drafts.isEmpty()) {
                OutlinedButton(
                    enabled = !loading,
                    onClick = {
                        scope.launch {
                            loading = true
                            try {
                                val original = checkNotNull(dao.getDailyPlan(projectId, planDate, PlanKind.ORIGINAL)) {
                                    "Save the original plan for this date first"
                                }
                                val originalDrafts = dao.getPlannedAssignments(original.id).map { assignment ->
                                    val positions = dao.getPlannedWorkers(assignment.id).map { position ->
                                        val status = checkNotNull(attendance[position.workerId]) {
                                            "Record attendance for every worker in the original plan before creating the actual plan"
                                        }
                                        PlannedWorkerPosition(position.workerId, status == AttendanceStatus.ABSENT)
                                    }
                                    PlannedAssignmentDraft(assignment.locationId, assignment.workType, assignment.stageKey, positions, assignment.workItemId)
                                }
                                drafts = originalDrafts
                            } catch (e: Exception) {
                                error = e.message ?: "Could not prepare the actual plan"
                            } finally {
                                loading = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Load original plan and reconcile attendance") }
            }

            if (kind == PlanKind.ORIGINAL && carryForwardStages.isNotEmpty()) {
                Text("Unfinished work to carry forward", style = MaterialTheme.typography.titleMedium)
                Text("These stages remain In Progress or On Hold. Add them to this plan, then choose workers manually.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                carryForwardStages.forEach { stage ->
                    val alreadyAdded = drafts.any { it.workItemId == stage.workItemId && it.stageKey == stage.stageKey }
                    Card {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stage.locationName, style = MaterialTheme.typography.titleSmall)
                            Text("${stage.scopeName} • ${stage.workType.name} • ${stage.stageKey}", style = MaterialTheme.typography.bodySmall)
                            Text("Current status: ${stage.statusSummary.replace(",", " / ").replace("_", " ")}", color = if ("ON_HOLD" in stage.statusSummary) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            OutlinedButton(
                                enabled = !loading && plan?.finalizedAt == null && !alreadyAdded,
                                onClick = {
                                    drafts = drafts + PlannedAssignmentDraft(stage.locationId, stage.workType, stage.stageKey, emptyList(), stage.workItemId)
                                    selectedLocationId = stage.locationId
                                    workType = stage.workType
                                    stageKey = stage.stageKey
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (alreadyAdded) "Already in this plan" else "Add to plan — assign workers later") }
                        }
                    }
                }
            }

            Text("Add a planned task", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { locationMenu = true }, enabled = !loading && locations.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Text(locations.firstOrNull { it.id == selectedLocationId }?.let { "${it.displayName} (${it.code})" } ?: "Select location")
            }
            DropdownMenu(expanded = locationMenu, onDismissRequest = { locationMenu = false }) {
                locations.forEach { location ->
                    DropdownMenuItem(text = { Text("${location.displayName} (${location.code})") }, onClick = { selectedLocationId = location.id; locationMenu = false })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { typeMenu = true }, modifier = Modifier.weight(1f)) { Text(workType.name) }
                OutlinedButton(onClick = { stageMenu = true }, modifier = Modifier.weight(2f)) { Text(stageKey) }
            }
            DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                WorkType.entries.forEach { type ->
                    DropdownMenuItem(text = { Text(type.name) }, onClick = {
                        workType = type
                        stageKey = if (type == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES.first() else WorkTrackingRepository.FCU_STAGES.first()
                        typeMenu = false
                    })
                }
            }
            DropdownMenu(expanded = stageMenu, onDismissRequest = { stageMenu = false }) {
                (if (workType == WorkType.PIPE) WorkTrackingRepository.PIPE_STAGES else WorkTrackingRepository.FCU_STAGES).forEach { stage ->
                    DropdownMenuItem(text = { Text(stage) }, onClick = { stageKey = stage; stageMenu = false })
                }
            }
            Text("Select workers", style = MaterialTheme.typography.labelLarge)
            if (eligibleWorkers.isEmpty()) {
                Text(if (kind == PlanKind.ACTUAL) "No workers have attendance recorded for this date, or all are already included." else "No unassigned workers remain in this plan.")
            }
            eligibleWorkers.forEach { row ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(
                        checked = row.worker.id in selectedWorkerIds,
                        onCheckedChange = { checked ->
                            selectedWorkerIds = if (checked) selectedWorkerIds + row.worker.id else selectedWorkerIds - row.worker.id
                        },
                        enabled = plan?.finalizedAt == null
                    )
                    Column(Modifier.weight(1f)) {
                        Text(row.worker.fullName)
                        Text(
                            if (kind == PlanKind.ORIGINAL) "${row.worker.workerCode} • ${row.teamName}"
                            else "${row.worker.workerCode} • ${attendance[row.worker.id]?.name ?: "No attendance"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (kind == PlanKind.ACTUAL && attendance[row.worker.id] == AttendanceStatus.ABSENT) {
                        Text("VACANT", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Button(
                enabled = !loading && plan?.finalizedAt == null && selectedLocationId != null && selectedWorkerIds.isNotEmpty(),
                onClick = {
                    val positions = selectedWorkerIds.map { id ->
                        PlannedWorkerPosition(id, kind == PlanKind.ACTUAL && attendance[id] == AttendanceStatus.ABSENT)
                    }
                    drafts = drafts + PlannedAssignmentDraft(checkNotNull(selectedLocationId), workType, stageKey, positions)
                    selectedWorkerIds = emptySet()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add task to plan") }

            if (drafts.isNotEmpty()) {
                Text("Plan tasks (${drafts.size})", style = MaterialTheme.typography.titleMedium)
                drafts.forEachIndexed { index, draft ->
                    val location = locations.firstOrNull { it.id == draft.locationId }
                    Card {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${index + 1}. ${location?.displayName ?: "Location"} • ${draft.workType.name}", style = MaterialTheme.typography.titleSmall)
                            Text(draft.stageKey, style = MaterialTheme.typography.bodySmall)
                            Text("${draft.workers.count { !it.isVacantPosition }} assigned • ${draft.workers.count { it.isVacantPosition }} vacant", style = MaterialTheme.typography.bodySmall)
                            val stored = storedAssignments.getOrNull(index)
                            if (stored?.workGroupId != null) {
                                Text("Started • Work group #${stored.workGroupId}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            } else if (kind == PlanKind.ACTUAL && plan?.finalizedAt != null && stored != null) {
                                Button(
                                    enabled = !loading && draft.workers.any { !it.isVacantPosition },
                                    onClick = {
                                        scope.launch {
                                            loading = true
                                            try {
                                                dao.startPlannedAssignment(stored.id, "PLAN-${planDate}-${index + 1}", System.currentTimeMillis())
                                                revision++
                                                onSaved()
                                            } catch (e: Exception) {
                                                error = e.message ?: "Could not start planned task"
                                            } finally {
                                                loading = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Start this planned task") }
                            }
                            if (selectedWorkerIds.isNotEmpty()) {
                                OutlinedButton(
                                    enabled = plan?.finalizedAt == null,
                                    onClick = {
                                        val additions = selectedWorkerIds.map { PlannedWorkerPosition(it, false) }
                                        drafts = drafts.mapIndexed { i, item ->
                                            if (i == index) item.copy(workers = item.workers + additions) else item
                                        }
                                        selectedWorkerIds = emptySet()
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Add selected workers to this task") }
                            }
                            TextButton(enabled = plan?.finalizedAt == null, onClick = { drafts = drafts.filterIndexed { i, _ -> i != index } }) { Text("Remove task") }
                        }
                    }
                }
            }
            Button(
                enabled = !loading && plan?.finalizedAt == null && drafts.isNotEmpty(),
                onClick = {
                    scope.launch {
                        loading = true
                        try {
                            dao.saveDailyPlanSnapshot(projectId, planDate, kind, drafts, System.currentTimeMillis())
                            revision++
                            onSaved()
                        } catch (e: Exception) {
                            error = e.message ?: "Could not save daily plan"
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (plan == null) "Save plan snapshot" else "Update plan draft") }
            Button(
                enabled = !loading && plan != null && plan?.finalizedAt == null,
                onClick = {
                    scope.launch {
                        loading = true
                        try {
                            dao.finalizeDailyPlan(projectId, planDate, kind, System.currentTimeMillis())
                            revision++
                        } catch (e: Exception) {
                            error = e.message ?: "Could not finalize plan"
                        } finally {
                            loading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Finalize plan") }
        }
    }
    error?.let { message ->
        AlertDialog(onDismissRequest = { error = null }, title = { Text("Daily planning") },
            text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } })
    }
}
