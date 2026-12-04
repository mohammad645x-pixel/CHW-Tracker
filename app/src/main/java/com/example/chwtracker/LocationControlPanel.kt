package com.example.chwtracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.ExecutionStatus
import com.example.chwtracker.data.Priority
import kotlinx.coroutines.launch

@Composable
fun LocationControlPanel(locationId: Long, dao: ChwDao) {
    val scope = rememberCoroutineScope()
    var ready by remember(locationId) { mutableStateOf(false) }
    var priority by remember(locationId) { mutableStateOf(Priority.MEDIUM) }
    var executionOrder by remember(locationId) { mutableStateOf("1") }
    var status by remember(locationId) { mutableStateOf<ExecutionStatus?>(null) }
    var priorityMenu by remember { mutableStateOf(false) }
    var statusMenu by remember { mutableStateOf(false) }
    var loading by remember(locationId) { mutableStateOf(true) }
    var loadSucceeded by remember(locationId) { mutableStateOf(false) }
    var loadAttempt by remember(locationId) { mutableStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var message by remember(locationId) { mutableStateOf("") }

    LaunchedEffect(locationId, loadAttempt) {
        loading = true
        loadSucceeded = false
        message = ""
        try {
            dao.getLocationControl(locationId)?.let { saved ->
                ready = saved.isReady
                priority = saved.priority
                executionOrder = saved.executionOrder.toString()
                status = saved.status
            }
            loadSucceeded = true
        } catch (error: Exception) {
            message = error.message ?: "Could not load location controls"
        } finally {
            loading = false
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Location control", style = MaterialTheme.typography.titleMedium)
            Text("Readiness, priority and execution status are independent controls.", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !loading && loadSucceeded && !saving, onClick = { ready = !ready }) {
                    Text(if (ready) "Ready" else "Not Ready")
                }
                OutlinedButton(enabled = !loading && loadSucceeded && !saving, onClick = { priorityMenu = true }) {
                    Text("Priority: ${priority.name}")
                }
                DropdownMenu(expanded = priorityMenu, onDismissRequest = { priorityMenu = false }) {
                    Priority.values().forEach { value ->
                        DropdownMenuItem(text = { Text(value.name) }, onClick = {
                            priority = value
                            priorityMenu = false
                        })
                    }
                }
            }
            OutlinedTextField(
                value = executionOrder,
                onValueChange = { value -> if (value.all(Char::isDigit)) executionOrder = value },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Execution order (number)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            OutlinedButton(enabled = !loading && loadSucceeded && !saving, onClick = { statusMenu = true }) {
                Text("Execution status: ${status?.name?.replace('_', ' ') ?: "Not set"}")
            }
            DropdownMenu(expanded = statusMenu, onDismissRequest = { statusMenu = false }) {
                DropdownMenuItem(text = { Text("Not set") }, onClick = { status = null; statusMenu = false })
                ExecutionStatus.values().forEach { value ->
                    DropdownMenuItem(text = { Text(value.name.replace('_', ' ')) }, onClick = {
                        status = value
                        statusMenu = false
                    })
                }
            }
            Button(
                enabled = !loading && loadSucceeded && !saving && (executionOrder.toIntOrNull() ?: 0) >= 1,
                onClick = {
                    scope.launch {
                        saving = true
                        try {
                            dao.saveLocationControl(
                                locationId = locationId,
                                isReady = ready,
                                priority = priority,
                                executionOrder = executionOrder.toInt(),
                                status = status,
                                updatedAt = System.currentTimeMillis()
                            )
                            message = "Location controls saved."
                        } catch (error: Throwable) {
                            message = error.message ?: "Could not save location controls."
                        } finally {
                            saving = false
                        }
                    }
                }
            ) { Text(if (saving) "Saving…" else "Save controls") }
            if (message.isNotBlank()) {
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (!loading && !loadSucceeded) {
                OutlinedButton(enabled = !saving, onClick = { loadAttempt++ }) { Text("Retry loading controls") }
            }
        }
    }
}
