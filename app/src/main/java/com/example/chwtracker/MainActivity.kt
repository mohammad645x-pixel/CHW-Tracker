package com.example.chwtracker

import android.os.Bundle
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.ActionAlertEntity
import com.example.chwtracker.data.ActivityEventEntity
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.ChwDatabaseProvider
import com.example.chwtracker.data.DashboardCounts
import com.example.chwtracker.data.CarryForwardStageRow
import com.example.chwtracker.ui.WorkforceScreen
import com.example.chwtracker.ui.ReportsScreen
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChwTrackerApp() }
    }
}

private data class AppDestination(val title: String, val icon: ImageVector, val description: String)

private val destinations = listOf(
    AppDestination("Dashboard", Icons.Default.Dashboard, "Project overview and progress"),
    AppDestination("Work", Icons.Default.Assignment, "Daily work tracking and follow-up"),
    AppDestination("People", Icons.Default.Groups, "Workers, teams and assignments"),
    AppDestination("Units", Icons.Default.Domain, "Project structure, units and equipment"),
    AppDestination("PDF", Icons.Default.PictureAsPdf, "Project import, export and reports")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChwTrackerApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingLocationId by remember { mutableStateOf<Long?>(null) }
    var workArea by remember { mutableStateOf("overview") }
    var workDetailReturnArea by remember { mutableStateOf("overview") }
    var unitsArea by remember { mutableStateOf("residential") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val projectPrefs = remember(context) {
        context.getSharedPreferences("chw_tracker_session", android.content.Context.MODE_PRIVATE)
    }
    var selectedProjectId by remember {
        mutableStateOf(projectPrefs.getLong("selected_project_id", -1L).takeIf { it > 0L })
    }
    var selectedProjectName by remember {
        mutableStateOf(projectPrefs.getString("selected_project_name", null))
    }
    val dao = remember(context) { ChwDatabaseProvider.get(context).chwDao() }

    LaunchedEffect(dao) {
        val savedId = selectedProjectId ?: return@LaunchedEffect
        val project = dao.getProjectById(savedId)
        if (project == null) {
            selectedProjectId = null
            selectedProjectName = null
            projectPrefs.edit().remove("selected_project_id").remove("selected_project_name").apply()
        } else {
            selectedProjectName = project.name
            projectPrefs.edit().putString("selected_project_name", project.name).apply()
        }
    }
    val darkTheme = isSystemInDarkTheme()
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colorScheme) {
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("CHW Tracker", fontWeight = FontWeight.Bold)
                        Text(selectedProjectName?.let { "Project: $it" } ?: "Select a project to begin", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                })
            },
            bottomBar = {
                NavigationBar {
                    destinations.forEachIndexed { index, destination ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { if (index == 1 && selectedTab == 1) workArea = "overview"; selectedTab = index },
                            icon = { Icon(destination.icon, contentDescription = destination.title) },
                            label = { Text(destination.title) }
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                item {
                    when (selectedTab) {
                        0 -> DashboardContent(dao, selectedProjectId, onProjectSelected = { project ->
                            selectedProjectId = project.id
                            selectedProjectName = project.name
                            projectPrefs.edit()
                                .putLong("selected_project_id", project.id)
                                .putString("selected_project_name", project.name)
                                .apply()
                            pendingLocationId = null
                            workArea = "overview"
                            selectedTab = 0
                        }) { alert ->
                            scope.launch {
                                val locationId = dao.getActionAlertLocationId(alert.relatedType, alert.relatedId)
                                val location = locationId?.let { dao.getLocation(it) }
                                if (location != null) {
                                    pendingLocationId = location.id
                                    workDetailReturnArea = "overview"
                                    workArea = "work-detail"
                                    selectedTab = 1
                                }
                            }
                        }
                        1 -> when (workArea) {
                            "residential-work" -> WorkAreaListScreen(
                                dao = dao,
                                projectId = selectedProjectId,
                                area = WorkAreaFilter.RESIDENTIAL,
                                onBack = { workArea = "overview" },
                                onOpenWork = { locationId ->
                                    pendingLocationId = locationId
                                    workDetailReturnArea = "residential-work"
                                    workArea = "work-detail"
                                }
                            )
                            "service-work" -> WorkAreaListScreen(
                                dao = dao,
                                projectId = selectedProjectId,
                                area = WorkAreaFilter.SERVICE,
                                onBack = { workArea = "overview" },
                                onOpenWork = { locationId ->
                                    pendingLocationId = locationId
                                    workDetailReturnArea = "service-work"
                                    workArea = "work-detail"
                                }
                            )
                            "work-detail" -> WorkExecutionScreen(
                                dao = dao,
                                projectId = selectedProjectId,
                                locationId = pendingLocationId,
                                onBack = { workArea = workDetailReturnArea },
                                onOpenUnits = { locationId ->
                                    pendingLocationId = locationId
                                    selectedTab = 3
                                    unitsArea = "residential"
                                    workArea = "overview"
                                }
                            )
                            "residential" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { workArea = "residential-work"; pendingLocationId = null }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Back to Residential Work")
                                }
                                UnitsScreen(initialLocationId = pendingLocationId, initialProjectId = selectedProjectId, onLocationConsumed = { pendingLocationId = null })
                            }
                            "service" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { workArea = "overview"; pendingLocationId = null }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Back to Work")
                                }
                                ServiceAreaScreen(initialLocationId = pendingLocationId, initialProjectId = selectedProjectId, onLocationConsumed = { pendingLocationId = null })
                            }
                            else -> WorkHubScreen(
                                dao = dao,
                                projectId = selectedProjectId,
                                onOpenLocation = { locationId ->
                                    pendingLocationId = locationId
                                    workDetailReturnArea = "overview"
                                    workArea = "work-detail"
                                },
                                onOpenArea = {
                                    workArea = if (it == "residential") "residential-work" else "service-work"
                                }
                            )
                        }
                        2 -> WorkforceScreen(selectedProjectId)
                        3 -> if (unitsArea == "service-setup") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { unitsArea = "residential" }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Back to Units")
                                }
                                ServiceAreaScreen(initialProjectId = selectedProjectId)
                            }
                        } else {
                            UnitsScreen(
                                initialLocationId = pendingLocationId,
                                initialProjectId = selectedProjectId,
                                onLocationConsumed = { pendingLocationId = null },
                                onOpenServiceSetup = { unitsArea = "service-setup" }
                            )
                        }
                        4 -> ReportsScreen(dao, selectedProjectId)
                        else -> ModulePlaceholder(destinations[selectedTab])
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun WorkHubScreen(
    dao: ChwDao,
    projectId: Long?,
    onOpenLocation: (Long) -> Unit,
    onOpenArea: (String) -> Unit
) {
    var openStages by remember { mutableStateOf<List<CarryForwardStageRow>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(dao, projectId) {
        if (projectId == null) {
            openStages = emptyList()
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            openStages = dao.getCarryForwardStagesForProject(projectId)
        } catch (failure: Exception) {
            error = failure.message ?: "Work list could not be loaded"
        } finally {
            loading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Work", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Open work stages and direct access to each work area.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(onClick = { onOpenArea("service") }, modifier = Modifier.weight(1f)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Service Work", fontWeight = FontWeight.SemiBold)
                    Text("Levels · Zones · Equipment", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(onClick = { onOpenArea("residential") }, modifier = Modifier.weight(1f)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Domain, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Residential Work", fontWeight = FontWeight.SemiBold)
                    Text("Towers · Floors · Units · FCUs", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Open Work", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            Text("${openStages.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search location, scope or stage") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val filtered = openStages.filter {
            search.isBlank() || it.locationName.contains(search, true) ||
                it.scopeName.contains(search, true) || it.stageKey.contains(search, true) ||
                it.statusSummary.contains(search, true)
        }
        if (projectId == null) {
            Text("Select a project from Dashboard to view its work.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (!loading && filtered.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(if (openStages.isEmpty()) "No open work stages found for this project." else "No work matches this search.",
                    Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            filtered.forEach { stage ->
                Card(onClick = { onOpenLocation(stage.locationId) }, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Assignment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(stage.locationName, fontWeight = FontWeight.SemiBold)
                            Text("${stage.scopeName} · ${stage.workType} · ${stage.stageKey}",
                                style = MaterialTheme.typography.bodySmall)
                            Text(stage.statusSummary, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = "Open work location")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResidentialWorkScreen(
    dao: ChwDao,
    projectId: Long?,
    onBack: () -> Unit,
    onOpenLocation: (Long) -> Unit
) {
    var stages by remember { mutableStateOf<List<CarryForwardStageRow>>(emptyList()) }
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dao, projectId) {
        if (projectId == null) {
            stages = emptyList()
            return@LaunchedEffect
        }
        loading = true
        error = null
        try {
            val allStages = dao.getCarryForwardStagesForProject(projectId)
            stages = allStages.filter { row ->
                val location = dao.getLocation(row.locationId)
                location?.type in setOf(
                    com.example.chwtracker.data.LocationType.UNIT,
                    com.example.chwtracker.data.LocationType.APARTMENT,
                    com.example.chwtracker.data.LocationType.TOWNHOUSE
                )
            }
        } catch (failure: Exception) {
            error = failure.message ?: "Residential work could not be loaded."
        } finally {
            loading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Back to Work")
        }
        Text("Residential Work", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Track open work by unit and stage. Use this page for execution follow-up; manage towers, floors and unit setup in the Units tab.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Open residential stages", modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(stages.size.toString(), color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search unit, scope or stage") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )
        if (projectId == null) {
            Text("Select a project from Dashboard to view residential work.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        val filtered = stages.filter { row ->
            search.isBlank() || row.locationName.contains(search, true) ||
                row.scopeName.contains(search, true) || row.stageKey.contains(search, true) ||
                row.statusSummary.contains(search, true)
        }
        if (projectId != null && !loading && filtered.isEmpty() && error == null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Text(
                    if (stages.isEmpty()) "No open residential work stages found."
                    else "No residential work matches this search.",
                    Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        filtered.forEach { stage ->
            Card(onClick = { onOpenLocation(stage.locationId) }, shape = RoundedCornerShape(14.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.HomeWork, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(stage.locationName, fontWeight = FontWeight.SemiBold)
                        Text("${stage.scopeName} · ${stage.workType} · ${stage.stageKey}",
                            style = MaterialTheme.typography.bodySmall)
                        Text(stage.statusSummary, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = "Open unit work")
                }
            }
        }
    }
}

@Composable
private fun DashboardContent(dao: ChwDao, projectId: Long?, onProjectSelected: (com.example.chwtracker.data.ProjectDirectoryRow) -> Unit, onAlertClick: (ActionAlertEntity) -> Unit) {
    var counts by remember { mutableStateOf<DashboardCounts?>(null) }
    var alerts by remember { mutableStateOf<List<ActionAlertEntity>>(emptyList()) }
    var events by remember { mutableStateOf<List<ActivityEventEntity>>(emptyList()) }
    var showAllActivity by remember { mutableStateOf(false) }
    var activityQuery by remember { mutableStateOf("") }
    var expandedEventIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now().toString() }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                dao.syncActionAlerts(System.currentTimeMillis())
                counts = projectId?.let { dao.getDashboardCountsForProject(it, today) }
                alerts = projectId?.let { dao.getOpenActionAlertsForProject(it, 8) }.orEmpty()
                events = projectId?.let { dao.getRecentActivityEventsForProject(it, if (showAllActivity) 100 else 8) }.orEmpty()
            } catch (failure: Exception) {
                error = failure.message ?: "Dashboard data could not be loaded"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(dao, today, showAllActivity, projectId) { refresh() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Project dashboard", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Live operational summary · $today", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { refresh() }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh dashboard")
            }
        }

        if (loading && counts == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        error?.let {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(it, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }

        counts?.let { data ->
            val progress = if (data.totalStages > 0) {
                (data.completedStages.toFloat() / data.totalStages.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Overall Project Progress", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(if (data.totalStages > 0) "${(progress * 100).toInt()}%" else "—",
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("${data.completedStages} of ${data.totalStages} work stages completed",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("Work Progress", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardMetric("Completed", data.completedStages.toString(), Modifier.weight(1f))
                DashboardMetric("In progress", data.inProgressStages.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DashboardMetric("On hold", data.onHoldStages.toString(), Modifier.weight(1f))
                DashboardMetric("Ready locations", data.readyLocations.toString(), Modifier.weight(1f))
            }
            DashboardMetric("Residential units", data.totalUnits.toString(), Modifier.fillMaxWidth())
            Text("Action required · ${data.openAlerts}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        } ?: if (!loading && error == null) {
            Text("No dashboard summary is available yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else Unit

        if (alerts.isEmpty()) {
            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("No open action alerts.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            alerts.forEach { alert ->
                Card(onClick = { onAlertClick(alert) }, shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(alert.alertType.replace('_', ' '), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(alert.message, style = MaterialTheme.typography.bodyMedium)
                        Text("Created ${formatDashboardTime(alert.createdAt)} · ${alert.relatedType} #${alert.relatedId}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Activity log", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = {
                showAllActivity = !showAllActivity
                activityQuery = ""
                expandedEventIds = emptySet()
            }, enabled = !loading) { Text(if (showAllActivity) "Show recent" else "View all (100)") }
        }
        if (showAllActivity) {
            OutlinedTextField(
                value = activityQuery,
                onValueChange = { activityQuery = it },
                label = { Text("Search activity type, note or related record") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        val visibleEvents = events.filter { event ->
            activityQuery.isBlank() ||
                event.eventType.contains(activityQuery, ignoreCase = true) ||
                event.note.orEmpty().contains(activityQuery, ignoreCase = true) ||
                event.relatedType.orEmpty().contains(activityQuery, ignoreCase = true) ||
                event.workerId?.toString()?.contains(activityQuery) == true ||
                event.teamId?.toString()?.contains(activityQuery) == true ||
                event.locationId?.toString()?.contains(activityQuery) == true
        }
        if (visibleEvents.isEmpty()) {
            Text(if (events.isEmpty()) "Activity will appear here as changes are recorded." else "No activity matches this search.",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            visibleEvents.forEach { event ->
                val expanded = event.id in expandedEventIds
                Card(
                    onClick = {
                        expandedEventIds = if (expanded) expandedEventIds - event.id else expandedEventIds + event.id
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(event.eventType.replace('_', ' '), fontWeight = FontWeight.SemiBold)
                            event.note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            Text("${formatDashboardTime(event.occurredAt)} · ${event.relatedType ?: "General"} #${event.relatedId ?: "—"}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (expanded) {
                                Divider()
                                event.workerId?.let { Text("Worker ID: $it", style = MaterialTheme.typography.bodySmall) }
                                event.teamId?.let { Text("Team ID: $it", style = MaterialTheme.typography.bodySmall) }
                                event.locationId?.let { Text("Location ID: $it", style = MaterialTheme.typography.bodySmall) }
                                event.beforeJson?.takeIf { it.isNotBlank() }?.let {
                                    Text("Before: $it", style = MaterialTheme.typography.bodySmall)
                                }
                                event.afterJson?.takeIf { it.isNotBlank() }?.let {
                                    Text("After: $it", style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                Text("Tap to view event details", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    }
                }
            }
        }
        // Keep project selection available on the dashboard.
        ProjectDirectoryPanel(dao, onProjectSelected)
    }
}

@Composable
private fun DashboardMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(15.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

private fun formatDashboardTime(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(timestamp))

@Composable
private fun ModulePlaceholder(destination: AppDestination) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(destination.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(destination.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(destination.description, style = MaterialTheme.typography.titleMedium)
                Text(
                    "This module is scaffolded. Its data fields and actions will be implemented against the project data model.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
