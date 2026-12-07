package com.example.chwtracker.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.local.entity.*
import java.time.LocalDate

internal fun canSubmitValvePackage(targetType: String, targetId: Long, fcus: List<UnitFcuEntity>, equipment: List<ServiceEquipmentEntity>): Boolean = when (targetType) {
    "UNIT_FCU" -> fcus.any { it.id == targetId && it.pipeScopeApproved }
    "SERVICE_EQUIPMENT" -> equipment.any { it.id == targetId && it.pipeScopeApproved }
    else -> false
}

internal fun canAssignWorkersToStage(workStatus: String): Boolean =
    workStatus == "READY" || workStatus == "IN_PROGRESS"

private data class WorkTargetOption(val type: String, val id: Long, val code: String, val label: String)

@Composable
fun WorkStageScreen(
    projectId: Long?,
    category: String?,
    stages: List<WorkStageEntity>,
    units: List<UnitEntity>,
    fcus: List<UnitFcuEntity>,
    zones: List<ServiceZoneEntity>,
    equipment: List<ServiceEquipmentEntity>,
    onCreate: (String, Long, String, String, String, Int) -> Unit,
    onTransition: (Long, String) -> Unit,
    onReopen: (Long) -> Unit,
    onSubmit: (Long) -> Unit,
    onApprovePipeScope: (Long) -> Unit,
    workers: List<WorkerEntity> = emptyList(),
    attendance: List<WorkerAttendanceEntity> = emptyList(),
    assignments: List<WorkerAssignmentEntity> = emptyList(),
    onAssignWorkers: (WorkStageEntity, List<Long>) -> Unit = { _, _ -> },
    onMoveWorker: (Long, WorkStageEntity) -> Unit = { _, _ -> }
) {
    var showCreate by remember { mutableStateOf(false) }
    var assignmentStage by remember { mutableStateOf<WorkStageEntity?>(null) }
    var selectedWorkerIds by remember { mutableStateOf(setOf<Long>()) }
    val normalizedCategory = category?.uppercase()
    val targets = remember(normalizedCategory, units, fcus, zones, equipment) {
        when (normalizedCategory) {
            "RESIDENTIAL" -> units.map { WorkTargetOption("UNIT", it.id, it.unitCode, "Unit • ${it.unitCode}") } +
                fcus.map { WorkTargetOption("UNIT_FCU", it.id, it.fcuCode, "FCU • ${it.fcuCode}") }
            "SERVICE" -> zones.map { WorkTargetOption("SERVICE_ZONE", it.id, it.zoneCode, "Zone • ${it.zoneCode}") } +
                equipment.map { WorkTargetOption("SERVICE_EQUIPMENT", it.id, it.equipmentCode, "Equipment • ${it.equipmentCode}") }
            else -> emptyList()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Work execution", style = MaterialTheme.typography.headlineSmall)
                Text("Project category: ${normalizedCategory ?: "Not selected"}", style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { showCreate = true }, enabled = projectId != null && targets.isNotEmpty()) { Text("Add stage") }
        }
        if (projectId == null) {
            Text("Select a project to view its work stages.")
        } else if (targets.isEmpty()) {
            Text(if (normalizedCategory == "RESIDENTIAL") "Add a Unit or FCU first." else "Add a Service Zone or Service Equipment first.")
        }
        if (stages.isEmpty()) {
            Text("No work stages have been created for this project.")
        } else {
            stages.groupBy { "${it.targetType} • ${it.targetCode}" }.forEach { (target, targetStages) ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(target, style = MaterialTheme.typography.titleMedium)
                        targetStages.sortedBy { it.stageOrder }.forEach { stage ->
                            HorizontalDivider()
                            Text("${stage.stageOrder}. ${stage.stageTitle}", style = MaterialTheme.typography.titleSmall)
                            Text("${stage.stageCode} • ${stage.workStatus} • Consultant: ${stage.consultantStatus}",
                                style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                when (stage.workStatus) {
                                    "NOT_READY" -> TextButton(onClick = { onTransition(stage.id, "READY") }) { Text("Ready") }
                                    "READY" -> TextButton(onClick = { onTransition(stage.id, "IN_PROGRESS") }) { Text("Start") }
                                    "IN_PROGRESS" -> {
                                        TextButton(onClick = { onTransition(stage.id, "ON_HOLD") }) { Text("Hold") }
                                        TextButton(onClick = { onTransition(stage.id, "COMPLETED") }) { Text("Complete") }
                                    }
                                    "ON_HOLD" -> TextButton(onClick = { onTransition(stage.id, "IN_PROGRESS") }) { Text("Resume") }
                                    "COMPLETED" -> TextButton(onClick = { onReopen(stage.id) }) { Text("Reopen") }
                                }
                                val valveNeedsApproval = stage.stageCode.startsWith("VALVE_PACKAGE")
                                val pipeScopeApproved = canSubmitValvePackage(stage.targetType, stage.targetId, fcus, equipment)
                                if (stage.consultantStatus == "NOT_SUBMITTED" || stage.consultantStatus == "REJECTED") {
                                    TextButton(
                                        enabled = !valveNeedsApproval || pipeScopeApproved,
                                        onClick = { onSubmit(stage.id) }
                                    ) { Text("Submit") }
                                }
                                if (stage.stageCode == "PIPE_SCOPE" && stage.consultantStatus == "SUBMITTED") {
                                    TextButton(onClick = { onApprovePipeScope(stage.id) }) { Text("Approve Pipe Scope") }
                                }
                            }
                            if (canAssignWorkersToStage(stage.workStatus)) {
                                Button(
                                    onClick = { assignmentStage = stage; selectedWorkerIds = emptySet() },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Assign workers") }
                            }
                            if (stage.stageCode.startsWith("VALVE_PACKAGE") &&
                                stage.targetType in setOf("UNIT_FCU", "SERVICE_EQUIPMENT") &&
                                !canSubmitValvePackage(stage.targetType, stage.targetId, fcus, equipment)) {
                                Text("Submission blocked: Pipe Scope must be approved for this exact target first.",
                                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
    if (assignmentStage != null) {
        val stage = assignmentStage!!
        val attendanceByWorker = attendance.associate { it.workerId to it.status }
        val presentWorkers = workers.filter { it.isActive && attendanceByWorker[it.id] == "PRESENT" }
        var selectedTrade by remember(stage.id) { mutableStateOf("All") }
        val trades = listOf("All") + presentWorkers.map { it.tradeRole.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        val today = LocalDate.now().toString()
        AlertDialog(
            onDismissRequest = { assignmentStage = null },
            title = { Text("Assign workers") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("${stage.targetCode} • ${stage.stageTitle} (${stage.stageCode})",
                        style = MaterialTheme.typography.titleSmall)
                    Text("Date: $today • ${stage.workCategory}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text("Select PRESENT workers. Workers assigned elsewhere can be moved here directly.")
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        trades.forEach { trade ->
                            FilterChip(selected = selectedTrade == trade, onClick = { selectedTrade = trade },
                                label = { Text(trade) })
                        }
                    }
                    val visibleWorkers = presentWorkers.filter { selectedTrade == "All" || it.tradeRole.trim() == selectedTrade }
                    if (visibleWorkers.isEmpty()) Text("No PRESENT workers in this specialty.")
                    visibleWorkers.forEach { worker ->
                        val current = assignments.firstOrNull {
                            it.workerId == worker.id && it.assignedDateCode == today && it.status == "ACTIVE"
                        }
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (current == null) {
                                Checkbox(checked = worker.id in selectedWorkerIds, onCheckedChange = { checked ->
                                    selectedWorkerIds = if (checked) selectedWorkerIds + worker.id else selectedWorkerIds - worker.id
                                })
                                Column(Modifier.weight(1f)) {
                                    Text(worker.fullName)
                                    Text(worker.tradeRole, style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                Column(Modifier.weight(1f)) {
                                    Text(worker.fullName)
                                    Text("Currently: " + current.locationCode, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error)
                                }
                                if (current.workStageId == stage.id) {
                                    Text("Already here", style = MaterialTheme.typography.labelSmall)
                                } else {
                                    TextButton(onClick = {
                                        onMoveWorker(worker.id, stage)
                                        assignmentStage = null
                                    }) { Text("Move here") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = selectedWorkerIds.isNotEmpty(), onClick = {
                    onAssignWorkers(stage, selectedWorkerIds.toList())
                    assignmentStage = null
                }) { Text("Assign " + selectedWorkerIds.size) }
            },
            dismissButton = { TextButton(onClick = { assignmentStage = null }) { Text("Cancel") } }
        )
    }
    if (showCreate) {
        var targetIndex by remember(targets) { mutableIntStateOf(0) }
        var expanded by remember { mutableStateOf(false) }
        var stageCode by remember { mutableStateOf("") }
        var stageTitle by remember { mutableStateOf("") }
        var stageOrder by remember { mutableStateOf("1") }
        val target = targets.getOrNull(targetIndex)
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create work stage") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(target?.label ?: "Select target")
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            targets.forEachIndexed { index, option ->
                                DropdownMenuItem(text = { Text(option.label) }, onClick = { targetIndex = index; expanded = false })
                            }
                        }
                    }
                    OutlinedTextField(stageCode, { stageCode = it }, label = { Text("Stage code") }, singleLine = true)
                    OutlinedTextField(stageTitle, { stageTitle = it }, label = { Text("Stage title") }, singleLine = true)
                    OutlinedTextField(stageOrder, { stageOrder = it.filter(Char::isDigit) }, label = { Text("Stage order") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = target != null && stageCode.isNotBlank() && stageTitle.isNotBlank() && (stageOrder.toIntOrNull() ?: 0) > 0,
                    onClick = {
                        target?.let { onCreate(it.type, it.id, it.code, stageCode, stageTitle, stageOrder.toInt()) }
                        showCreate = false
                    }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
