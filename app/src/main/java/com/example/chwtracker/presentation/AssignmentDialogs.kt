package com.example.chwtracker.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.local.entity.WorkerAssignmentEntity
import com.example.chwtracker.data.local.entity.WorkerAttendanceEntity
import com.example.chwtracker.data.local.entity.WorkerEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity

@Composable
fun BulkAssignmentDialog(
    workers: List<WorkerEntity>,
    attendance: List<WorkerAttendanceEntity>,
    readyStages: List<WorkStageEntity>,
    onDismiss: () -> Unit,
    onConfirm: (WorkStageEntity, List<Long>) -> Unit
) {
    var stageId by remember(readyStages) { mutableStateOf(readyStages.firstOrNull()?.id) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var expanded by remember { mutableStateOf(false) }
    var selectedTrade by remember { mutableStateOf("All") }
    val statuses = attendance.associate { it.workerId to it.status }
    val selectedStage = readyStages.firstOrNull { it.id == stageId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign workers to READY task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(selectedStage?.let { it.targetCode + " • " + it.stageTitle } ?: "Select READY task")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        readyStages.forEach { stage ->
                            DropdownMenuItem(text = { Text(stage.targetCode + " • " + stage.stageTitle) },
                                onClick = { stageId = stage.id; expanded = false })
                        }
                    }
                }
                Text("Absent and leave workers are excluded. Workers already assigned elsewhere must be moved explicitly.",
                    style = MaterialTheme.typography.bodySmall)
                val presentWorkers = workers.filter { it.isActive && statuses[it.id] == "PRESENT" }
                val trades = listOf("All") + presentWorkers.map { it.tradeRole.trim() }.filter { it.isNotBlank() }.distinct().sorted()
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    trades.forEach { trade ->
                        FilterChip(selected = selectedTrade == trade, onClick = { selectedTrade = trade },
                            label = { Text(trade) })
                    }
                }
                presentWorkers.filter { selectedTrade == "All" || it.tradeRole.trim() == selectedTrade }.forEach { worker ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = worker.id in selectedIds, onCheckedChange = { checked ->
                            selectedIds = if (checked) selectedIds + worker.id else selectedIds - worker.id
                        })
                        Column {
                            Text(worker.fullName)
                            Text(worker.tradeRole, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selectedStage != null && selectedIds.isNotEmpty(), onClick = {
                selectedStage?.let { onConfirm(it, selectedIds.toList()) }
            }) { Text("Assign " + selectedIds.size) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun MoveAssignmentDialog(
    assignment: WorkerAssignmentEntity,
    readyStages: List<WorkStageEntity>,
    workerName: String,
    onDismiss: () -> Unit,
    onConfirm: (WorkStageEntity) -> Unit
) {
    val validStages = readyStages.filter { it.workCategory == assignment.workCategory }
    var stageId by remember(validStages) { mutableStateOf(validStages.firstOrNull()?.id) }
    var expanded by remember { mutableStateOf(false) }
    val stage = validStages.firstOrNull { it.id == stageId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move worker") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(workerName + " is currently assigned to " + assignment.locationCode + ".")
                Text("Confirm a new READY task to end the current assignment and create the replacement.")
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(stage?.let { it.targetCode + " • " + it.stageTitle } ?: "Select destination")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        validStages.forEach { option ->
                            DropdownMenuItem(text = { Text(option.targetCode + " • " + option.stageTitle) },
                                onClick = { stageId = option.id; expanded = false })
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = stage != null, onClick = { stage?.let(onConfirm) }) { Text("Confirm Move") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
