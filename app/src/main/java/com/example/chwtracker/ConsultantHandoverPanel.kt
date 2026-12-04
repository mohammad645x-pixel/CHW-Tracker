package com.example.chwtracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.ConsultantHandoverEntity
import com.example.chwtracker.data.ConsultantHandoverRepository
import com.example.chwtracker.data.HandoverKind
import com.example.chwtracker.data.HandoverStatus
import com.example.chwtracker.data.UnitHandoverTracking
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ConsultantHandoverPanel(
    locationId: Long,
    fcuLabels: Map<Long, String>,
    dao: ChwDao
) {
    val repository = remember(dao) { ConsultantHandoverRepository(dao) }
    val scope = rememberCoroutineScope()
    var tracking by remember(locationId) { mutableStateOf<UnitHandoverTracking?>(null) }
    var busy by remember(locationId) { mutableStateOf(false) }
    var message by remember(locationId) { mutableStateOf("") }

    suspend fun reload() {
        tracking = repository.load(locationId)
    }

    LaunchedEffect(locationId, fcuLabels.keys) {
        try {
            reload()
            message = ""
        } catch (error: Throwable) {
            message = error.message ?: "Could not load consultant handovers."
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("CONSULTANT HANDOVERS", style = MaterialTheme.typography.titleMedium)
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        val current = tracking
        if (current != null) {
            HandoverScopeCard(
                title = "PIPE SCOPE",
                history = current.pipeHistory,
                busy = busy,
                onSubmit = {
                    scope.launch {
                        busy = true
                        try {
                            repository.submit(current.pipeWorkItemId, HandoverKind.PIPE_SCOPE, System.currentTimeMillis())
                            reload()
                            message = "Pipe scope submitted to consultant."
                        } catch (error: Throwable) {
                            message = error.message ?: "Could not submit pipe handover."
                        } finally {
                            busy = false
                        }
                    }
                },
                onDecision = { handoverId, approved ->
                    scope.launch {
                        busy = true
                        try {
                            repository.decide(handoverId, approved, System.currentTimeMillis())
                            reload()
                            message = if (approved) "Handover approved." else "Handover rejected."
                        } catch (error: Throwable) {
                            message = error.message ?: "Could not save consultant decision."
                        } finally {
                            busy = false
                        }
                    }
                }
            )

            current.fcuWorkItemIds.forEach { (fcuId, workItemId) ->
                val history = current.fcuHistory[fcuId].orEmpty()
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(fcuLabels[fcuId] ?: "FCU $fcuId", style = MaterialTheme.typography.titleSmall)
                        HandoverKind.values().filter { it != HandoverKind.PIPE_SCOPE }.forEach { kind ->
                            val kindHistory = history.filter { it.kind == kind }
                            Text(kind.displayLabel(), style = MaterialTheme.typography.bodyMedium)
                            val pending = kindHistory.any { it.status == HandoverStatus.PENDING }
                            if (!pending) {
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            try {
                                                repository.submit(workItemId, kind, System.currentTimeMillis())
                                                reload()
                                                message = "${kind.displayLabel()} submitted."
                                            } catch (error: Throwable) {
                                                message = error.message ?: "Could not submit handover."
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    }
                                ) { Text("Submit for consultant review") }
                            }
                            kindHistory.forEach { item ->
                                HandoverHistoryRow(
                                    item = item,
                                    busy = busy,
                                    onDecision = { approved ->
                                        scope.launch {
                                            busy = true
                                            try {
                                                repository.decide(item.id, approved, System.currentTimeMillis())
                                                reload()
                                                message = if (approved) "Handover approved." else "Handover rejected."
                                            } catch (error: Throwable) {
                                                message = error.message ?: "Could not save consultant decision."
                                            } finally {
                                                busy = false
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else if (message.isBlank()) {
            Text("Loading handover history…", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HandoverScopeCard(
    title: String,
    history: List<ConsultantHandoverEntity>,
    busy: Boolean,
    onSubmit: () -> Unit,
    onDecision: (Long, Boolean) -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (history.none { it.status == HandoverStatus.PENDING }) {
                OutlinedButton(enabled = !busy, onClick = onSubmit) {
                    Text("Submit for consultant review")
                }
            }
            history.forEach { item ->
                HandoverHistoryRow(item, busy) { approved -> onDecision(item.id, approved) }
            }
        }
    }
}

@Composable
private fun HandoverHistoryRow(
    item: ConsultantHandoverEntity,
    busy: Boolean,
    onDecision: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "${item.status.name.replace('_', ' ')} · submitted ${formatHandoverTime(item.submittedAt)}",
            style = MaterialTheme.typography.bodySmall
        )
        item.decidedAt?.let {
            Text("Decision: ${formatHandoverTime(it)}", style = MaterialTheme.typography.bodySmall)
        }
        item.notes?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall)
        }
        if (item.status == HandoverStatus.PENDING) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = { onDecision(true) }) { Text("Approve") }
                OutlinedButton(enabled = !busy, onClick = { onDecision(false) }) { Text("Reject") }
            }
        }
    }
}

private fun HandoverKind.displayLabel(): String = when (this) {
    HandoverKind.PIPE_SCOPE -> "Pipe Scope"
    HandoverKind.FCU_INSTALLATION -> "FCU Installation"
    HandoverKind.VALVE_PACKAGE -> "Valve Package"
    HandoverKind.FCU_INSULATION -> "FCU Insulation"
}

private fun formatHandoverTime(timestamp: Long): String =
    DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestamp))
