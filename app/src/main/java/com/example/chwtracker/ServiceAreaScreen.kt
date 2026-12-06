package com.example.chwtracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.AreaType
import com.example.chwtracker.data.ChwDatabaseProvider
import com.example.chwtracker.data.LocationEntity
import com.example.chwtracker.data.ServiceEquipmentEntity
import com.example.chwtracker.data.ServiceEquipmentType
import com.example.chwtracker.data.SiteStructureRepository
import kotlinx.coroutines.launch

@Composable
fun ServiceAreaScreen(initialLocationId: Long? = null, initialProjectId: Long? = null, onLocationConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember { ChwDatabaseProvider.get(context).chwDao() }
    val sites = remember(dao) { SiteStructureRepository(dao) }

    var projectName by remember { mutableStateOf("") }
    var projectId by remember { mutableStateOf<Long?>(null) }
    var levels by remember { mutableStateOf(emptyList<LocationEntity>()) }
    var selectedLevel by remember { mutableStateOf<LocationEntity?>(null) }
    var zones by remember { mutableStateOf(emptyList<LocationEntity>()) }
    var selectedZone by remember { mutableStateOf<LocationEntity?>(null) }
    var equipment by remember { mutableStateOf(emptyList<ServiceEquipmentEntity>()) }
    var equipmentName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var equipmentType by remember { mutableStateOf(ServiceEquipmentType.FCU) }
    var typeMenu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun refreshZone(zoneId: Long) {
        scope.launch {
            try {
                equipment = dao.getServiceEquipmentForZone(zoneId)
            } catch (error: Throwable) {
                message = error.message ?: "Could not load service-zone equipment."
            }
        }
    }

    LaunchedEffect(initialProjectId) {
        val id = initialProjectId ?: return@LaunchedEffect
        if (projectId == id) return@LaunchedEffect
        busy = true
        try {
            val project = dao.getProjectById(id) ?: error("Selected project is unavailable.")
            val serviceArea = sites.getAreas(id).firstOrNull { it.type == AreaType.SERVICE }
                ?: error("Service Area is missing from this project.")
            projectName = project.name
            projectId = id
            levels = sites.getAreaRoots(serviceArea.id)
            selectedLevel = null
            selectedZone = null
            zones = emptyList()
            equipment = emptyList()
            message = "Project loaded: ${project.name}"
        } catch (error: Throwable) {
            message = error.message ?: "Could not load selected project."
        } finally {
            busy = false
        }
    }

    LaunchedEffect(initialLocationId) {
        val targetId = initialLocationId ?: return@LaunchedEffect
        busy = true
        try {
            val target = sites.getLocation(targetId) ?: error("Alert location no longer exists")
            require(target.type == com.example.chwtracker.data.LocationType.ZONE) {
                "This alert belongs to a residential unit, not a Service Area Part"
            }
            val level = target.parentLocationId?.let { sites.getLocation(it) }
                ?: error("The target Service Level could not be found")
            val name = dao.getProjectNameForLocation(target.id)
                ?: error("The target project could not be found")
            val project = sites.getProjectByName(name) ?: error("The target project is unavailable")
            val serviceArea = sites.getAreas(project.id).firstOrNull { it.type == AreaType.SERVICE }
                ?: error("Service Area is missing from this project.")
            projectName = name
            projectId = project.id
            levels = sites.getAreaRoots(serviceArea.id)
            selectedLevel = level
            zones = sites.getChildren(level.id)
            selectedZone = target
            equipment = dao.getServiceEquipmentForZone(target.id)
            message = "Opened alert target in Service Area."
        } catch (error: Throwable) {
            message = error.message ?: "Could not open alert target."
        } finally {
            busy = false
            onLocationConsumed()
        }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Service Area Setup", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Manage service levels, Parts/Zones and the FCU, FAHU and AHU equipment registered at each actual location.",
            style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
            value = projectName,
            onValueChange = { projectName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Existing project name") },
            singleLine = true
        )
        Button(enabled = !busy && projectName.isNotBlank(), onClick = {
            scope.launch {
                busy = true
                try {
                    val project = sites.getProjectByName(projectName)
                        ?: error("Project not found. Create it first from the Units tab.")
                    val serviceArea = sites.getAreas(project.id).firstOrNull { it.type == AreaType.SERVICE }
                        ?: error("Service Area is missing from this project.")
                    projectId = project.id
                    levels = sites.getAreaRoots(serviceArea.id)
                    selectedLevel = null
                    selectedZone = null
                    zones = emptyList()
                    equipment = emptyList()
                    message = "Service Area loaded."
                } catch (error: Throwable) {
                    message = error.message ?: "Could not open project."
                } finally {
                    busy = false
                }
            }
        }) { Text("Open Service Area") }

        if (projectId != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Service Levels", style = MaterialTheme.typography.titleMedium)
                    levels.forEach { level ->
                        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                            scope.launch {
                                try {
                                    selectedLevel = level
                                    zones = sites.getChildren(level.id)
                                    selectedZone = null
                                    equipment = emptyList()
                                } catch (error: Throwable) {
                                    message = error.message ?: "Could not load Parts."
                                }
                            }
                        }) { Text(level.displayName) }
                    }
                }
            }
        }

        selectedLevel?.let { level ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${level.displayName} · Parts", style = MaterialTheme.typography.titleMedium)
                    zones.forEach { zone ->
                        Button(modifier = Modifier.fillMaxWidth(), enabled = !busy, onClick = {
                            selectedZone = zone
                            refreshZone(zone.id)
                        }) { Text(zone.displayName + if (selectedZone?.id == zone.id) " · Selected" else "") }
                    }
                }
            }
        }

        selectedZone?.let { zone ->
            LocationControlPanel(locationId = zone.id, dao = dao)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${selectedLevel?.displayName} · ${zone.displayName}", style = MaterialTheme.typography.titleMedium)
                    Text("Register equipment", style = MaterialTheme.typography.titleSmall)
                    Button(onClick = { typeMenu = true }, enabled = !busy) {
                        Text("Equipment type: ${equipmentType.name}")
                    }
                    DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                        ServiceEquipmentType.values().forEach { type ->
                            DropdownMenuItem(text = { Text(type.name) }, onClick = {
                                equipmentType = type
                                typeMenu = false
                            })
                        }
                    }
                    OutlinedTextField(
                        value = equipmentName,
                        onValueChange = { equipmentName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Distinctive equipment ID") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Description (optional)") }
                    )
                    Button(enabled = !busy && equipmentName.isNotBlank(), onClick = {
                        scope.launch {
                            busy = true
                            try {
                                dao.registerServiceEquipment(
                                    projectId = projectId!!,
                                    zoneLocationId = zone.id,
                                    equipmentName = equipmentName,
                                    equipmentType = equipmentType,
                                    description = description,
                                    createdAt = System.currentTimeMillis()
                                )
                                equipmentName = ""
                                description = ""
                                equipment = dao.getServiceEquipmentForZone(zone.id)
                                message = "Equipment registered."
                            } catch (error: Throwable) {
                                message = error.message ?: "Equipment could not be registered."
                            } finally {
                                busy = false
                            }
                        }
                    }) { Text("Add equipment") }

                    Text("Equipment in this Part", style = MaterialTheme.typography.titleSmall)
                    if (equipment.isEmpty()) Text("No equipment registered in this Part yet.")
                    equipment.forEach { item ->
                        Text("${item.equipmentName} · ${item.equipmentType.name}")
                        if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodySmall)
                    }

                }
            }
        }
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
