package com.example.chwtracker.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.local.entity.WorkerAttendanceEntity
import com.example.chwtracker.data.local.entity.WorkerEntity

@Composable
fun DailyAttendanceSection(
    workers: List<WorkerEntity>,
    attendance: List<WorkerAttendanceEntity>,
    onSetStatus: (Long, String) -> Unit,
    onMarkAllPresent: () -> Unit,
    onCopyYesterday: () -> Unit
) {
    val statuses = attendance.associate { it.workerId to it.status }
    val present = workers.count { it.isActive && (statuses[it.id] ?: "PRESENT") == "PRESENT" }
    val absent = workers.count { it.isActive && statuses[it.id] == "ABSENT" }
    val leave = workers.count { it.isActive && statuses[it.id] == "LEAVE" }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Daily attendance", style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = {}, label = { Text("Present $present") })
            AssistChip(onClick = {}, label = { Text("Absent $absent") })
            AssistChip(onClick = {}, label = { Text("Leave $leave") })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onMarkAllPresent, modifier = Modifier.weight(1f)) { Text("Mark All Present") }
            OutlinedButton(onClick = onCopyYesterday, modifier = Modifier.weight(1f)) { Text("Copy yesterday") }
        }
        workers.filter { it.isActive }.forEach { worker ->
            val status = statuses[worker.id] ?: "PRESENT"
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(worker.fullName, style = MaterialTheme.typography.titleSmall)
                    Text(worker.tradeRole, style = MaterialTheme.typography.bodySmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("PRESENT", "ABSENT", "LEAVE").forEachIndexed { index, value ->
                            SegmentedButton(
                                selected = status == value,
                                onClick = { onSetStatus(worker.id, value) },
                                shape = SegmentedButtonDefaults.itemShape(index, 3)
                            ) { Text(value.lowercase().replaceFirstChar(Char::uppercase)) }
                        }
                    }
                }
            }
        }
    }
}
