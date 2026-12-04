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
import kotlinx.coroutines.launch
import java.time.LocalDate

private data class WorkforceRow(
    val worker: WorkerEntity,
    val teamName: String,
    val attendance: AttendanceStatus?
)

@Composable
fun WorkforceScreen() {
    val context = LocalContext.current
    val dao = remember(context) { ChwDatabaseProvider.get(context).chwDao() }
    val scope = rememberCoroutineScope()
    var workers by remember { mutableStateOf<List<WorkforceRow>>(emptyList()) }
    var teams by remember { mutableStateOf<List<TeamEntity>>(emptyList()) }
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
            if (selectedTeamId == null || teams.none { it.id == selectedTeamId }) selectedTeamId = teams.firstOrNull()?.id
            val attendance = dao.getAttendanceForDate(today).associateBy { it.workerId }
            workers = dao.getActiveWorkers().map { worker ->
                val membership = dao.getPrimaryMembership(worker.id)
                WorkforceRow(worker, teams.firstOrNull { it.id == membership?.teamId }?.name ?: "No primary team", attendance[worker.id]?.status)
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

        Text("Workers (${workers.size})", style = MaterialTheme.typography.titleLarge)
        if (workers.isEmpty()) Text("No workers added yet. Add your real site roster to get started.")
        workers.forEach { row ->
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.worker.fullName, style = MaterialTheme.typography.titleMedium)
                    Text("${row.worker.workerCode} • ${row.worker.jobTitle.name.replace('_', ' ')} • ${row.teamName}", style = MaterialTheme.typography.bodySmall)
                    Text("Attendance: ${row.attendance?.name?.replace('_', ' ') ?: "Not recorded"}", style = MaterialTheme.typography.labelMedium)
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
        error?.let { message ->
            AlertDialog(onDismissRequest = { error = null }, title = { Text("Workforce error") },
                text = { Text(message) }, confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } })
        }
        Spacer(Modifier.height(8.dp))
    }
}
