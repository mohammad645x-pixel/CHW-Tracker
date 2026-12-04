package com.example.chwtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ChwUnitEntity
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChwTrackerApp() }
    }
}

private val destinations = listOf("Dashboard", "Units", "Attendance", "Floors", "Reports")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChwTrackerApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("CHW Tracker", fontWeight = FontWeight.Bold)
                        Text("Site progress management", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                })
            },
            bottomBar = {
                NavigationBar {
                    destinations.forEachIndexed { index, title ->
                        val icon = when (index) {
                            0 -> Icons.Default.Dashboard
                            1 -> Icons.Default.Domain
                            2 -> Icons.Default.CalendarMonth
                            3 -> Icons.Default.Assignment
                            else -> Icons.Default.PictureAsPdf
                        }
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(icon, contentDescription = title) },
                            label = { Text(title) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                1 -> UnitsScreen(Modifier.fillMaxSize().padding(padding))
                0 -> DashboardScreen(Modifier.fillMaxSize().padding(padding))
                else -> PlaceholderScreen(destinations[selectedTab], Modifier.fillMaxSize().padding(padding))
            }
        }
    }
}

@Composable
private fun DashboardScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val database = remember { ChwAppDatabase.getInstance(context) }
    val count by database.chwUnitDao().observeCount().collectAsState(initial = 0)
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Project overview", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                Text("Registered CHW units", style = MaterialTheme.typography.titleMedium)
                Text(count.toString(), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            }
        }
        Text("Units are stored locally on this device. Attendance, floor matrix and PDF reporting will be connected in the next modules.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val database = remember { ChwAppDatabase.getInstance(context) }
    val dao = remember { database.chwUnitDao() }
    val units by dao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var building by remember { mutableStateOf("") }
    var floor by remember { mutableStateOf("") }
    var fcu by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("CHW Units", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${units.size} registered units", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = { code = ""; building = ""; floor = ""; fcu = ""; error = null; showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add unit")
            }
        }
        Spacer(Modifier.height(12.dp))
        if (units.isEmpty()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Domain, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("No units added yet", style = MaterialTheme.typography.titleMedium)
                    Text("Add the first CHW unit to start tracking site progress.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(units, key = { it.id }) { unit ->
                    UnitCard(
                        unit = unit,
                        onToggle = {
                            scope.launch {
                                dao.update(unit.copy(
                                    workStatus = if (unit.workStatus == "Completed") "In Progress" else "Completed",
                                    updatedAtMillis = System.currentTimeMillis()
                                ))
                            }
                        },
                        onDelete = { scope.launch { dao.delete(unit) } }
                    )
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add CHW unit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it; error = null },
                        label = { Text("Full unit code *") }, singleLine = true)
                    OutlinedTextField(value = building, onValueChange = { building = it },
                        label = { Text("Building") }, singleLine = true)
                    OutlinedTextField(value = floor, onValueChange = { floor = it },
                        label = { Text("Floor / level code") }, singleLine = true)
                    OutlinedTextField(value = fcu, onValueChange = { fcu = it },
                        label = { Text("FCU unit (optional)") }, singleLine = true)
                    if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                    Text("Unit details can be edited in a later refinement. Data is saved locally.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanCode = code.trim()
                    if (cleanCode.isBlank()) {
                        error = "Full unit code is required."
                    } else {
                        val now = System.currentTimeMillis()
                        val unit = ChwUnitEntity(
                            layerType = "CHW", trackType = "Standard",
                            building = building.trim().ifBlank { null },
                            levelType = "Floor", levelCode = floor.trim().ifBlank { "N/A" },
                            partCode = null, unitNumber = null, roomName = null, thFloorLevel = null,
                            unitType = null, combinedAptCode = null, fcuUnit = fcu.trim().ifBlank { null },
                            elementCode = null, fullCode = cleanCode,
                            step1Status = "Pending", step2Status = "Pending", step3Status = "Pending",
                            step4Status = "Pending", step5Status = "Pending", step6Status = "Pending",
                            step7Status = "Pending", workStatus = "In Progress",
                            assignedForemanOrCrew = "", workStartedAtMillis = null, targetDurationDays = 0,
                            workCompletedAtMillis = null, consultantStatus = "Pending",
                            consultantUpdatedAtMillis = null, note = "", photoUri = null,
                            createdAtMillis = now, updatedAtMillis = now
                        )
                        scope.launch {
                            try {
                                dao.insert(unit)
                                showAdd = false
                            } catch (e: Exception) {
                                error = "Could not save this unit. Check whether its code already exists."
                            }
                        }
                    }
                }) { Text("Save unit") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun UnitCard(unit: ChwUnitEntity, onToggle: () -> Unit, onDelete: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(unit.fullCode, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(listOfNotNull(unit.building, unit.levelCode.takeUnless { it == "N/A" }, unit.fcuUnit)
                        .joinToString(" • ").ifBlank { "Building / floor not specified" },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AssistChip(onClick = onToggle, label = { Text(unit.workStatus) })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Consultant: ${unit.consultantStatus}", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null)
                    Text("Delete")
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete unit?") },
            text = { Text("This will permanently delete ${unit.fullCode} and its linked checklist items.") },
            confirmButton = {
                TextButton(onClick = { onDelete(); confirmDelete = false }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PlaceholderScreen(title: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("This module is queued for implementation after the Units workflow is verified.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
