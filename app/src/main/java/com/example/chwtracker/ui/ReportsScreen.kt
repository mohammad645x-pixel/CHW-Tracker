package com.example.chwtracker.ui

import com.example.chwtracker.ProjectImportPreviewPanel
import com.example.chwtracker.data.importing.ProjectWorkbookExporter
import com.example.chwtracker.data.importing.ProjectExportMode

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.HandoverReportRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class ReportKind(val title: String, val filePrefix: String) {
    DAILY("Daily Report", "Daily"),
    WORKER("Worker Report", "Worker"),
    TEAM("Team Report", "Team"),
    LOCATION("Location Report", "Location"),
    HANDOVER("Consultant Handover Report", "Consultant-Handover")
}

@Composable
fun ReportsScreen(dao: ChwDao, projectId: Long?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Import & Export", style = MaterialTheme.typography.headlineSmall)
        Text("Import project structure from Excel, or export project reports as PDF.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    ProjectImportPreviewPanel()
    if (projectId == null) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Select a project first", style = MaterialTheme.typography.titleLarge)
            Text("PDF reports are generated from the currently selected project only.")
        }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reportDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var fromDate by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1).toString()) }
    var toDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var workerFilter by remember { mutableStateOf("") }
    var teamFilter by remember { mutableStateOf("") }
    var locationFilter by remember { mutableStateOf("") }
    var pendingKind by remember { mutableStateOf<ReportKind?>(null) }
    var pendingExcelMode by remember { mutableStateOf(ProjectExportMode.SIMPLE) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    val createExcel = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri == null) {
            status = "Excel export cancelled."
        } else {
            scope.launch {
                busy = true
                status = null
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
                            ProjectWorkbookExporter(dao).write(projectId, output, pendingExcelMode)
                        } ?: error("Unable to open the selected Excel file.")
                    }
                    status = "Project data and work progress exported successfully."
                } catch (failure: Exception) {
                    status = "Excel export failed: ${failure.message ?: "Unknown error"}"
                } finally {
                    busy = false
                }
            }
        }
    }

    val createPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val kind = pendingKind
        if (uri == null || kind == null) {
            status = "PDF export cancelled."
            pendingKind = null
        } else {
            scope.launch {
                busy = true
                status = null
                try {
                    val lines = withContext(Dispatchers.IO) {
                        buildReportLines(dao, projectId, kind, reportDate, fromDate, toDate, workerFilter, teamFilter, locationFilter)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
                            val dateLabel = when (kind) {
                            ReportKind.DAILY -> reportDate
                            ReportKind.LOCATION -> "Current snapshot"
                            else -> "$fromDate to $toDate"
                        }
                        renderReportPdf(kind.title, dateLabel, lines, output)
                        } ?: error("Unable to open the selected document.")
                    }
                    status = "${kind.title} exported successfully."
                } catch (failure: Exception) {
                    status = "Export failed: ${failure.message ?: "Unknown error"}"
                } finally {
                    busy = false
                    pendingKind = null
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Excel Export", style = MaterialTheme.typography.headlineSmall)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Simple Excel — Daily Tracking", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Four clear sheets: project summary, work progress, equipment & units, and consultant handover. Recommended for everyday use.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        pendingExcelMode = ProjectExportMode.SIMPLE
                        createExcel.launch("${projectId}_Simple_Progress_Report.xlsx")
                    }
                ) { Text(if (busy && pendingExcelMode == ProjectExportMode.SIMPLE) "Exporting…" else "Export Simple Excel") }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Full Excel — Backup & Re-import", style = MaterialTheme.typography.titleMedium)
                Text(
                    "All detailed project structure sheets, work progress, consultant handovers, and the technical activity log. Keep this version for backup or data migration.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    enabled = !busy,
                    onClick = {
                        pendingExcelMode = ProjectExportMode.FULL
                        createExcel.launch("${projectId}_Full_Project_Backup.xlsx")
                    }
                ) { Text(if (busy && pendingExcelMode == ProjectExportMode.FULL) "Exporting…" else "Export Full Excel Backup") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text("PDF Reports", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Generate PDF reports from saved project records. No sample or placeholder records are added. Date range applies to historical reports; Daily uses its selected date and Location shows a current snapshot.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = reportDate,
            onValueChange = { reportDate = it },
            label = { Text("Daily report date (YYYY-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = fromDate, onValueChange = { fromDate = it },
                label = { Text("From date") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = toDate, onValueChange = { toDate = it },
                label = { Text("To date") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = workerFilter, onValueChange = { workerFilter = it },
            label = { Text("Worker filter (name or ID)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = teamFilter, onValueChange = { teamFilter = it },
            label = { Text("Team filter") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = locationFilter, onValueChange = { locationFilter = it },
            label = { Text("Location filter") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ReportKind.entries.forEach { kind ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(kind.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            reportDescription(kind),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        enabled = !busy,
                        onClick = {
                            try {
                                LocalDate.parse(reportDate)
                                if (kind == ReportKind.WORKER || kind == ReportKind.TEAM || kind == ReportKind.HANDOVER) {
                                    val start = LocalDate.parse(fromDate)
                                    val end = LocalDate.parse(toDate)
                                    require(!end.isBefore(start)) { "End date must be on or after start date." }
                                }
                                pendingKind = kind
                                val fileDate = when (kind) {
                                    ReportKind.DAILY -> reportDate
                                    ReportKind.LOCATION -> "Current-Snapshot"
                                    else -> "${fromDate}_to_${toDate}"
                                }
                                createPdf.launch("${kind.filePrefix}-${fileDate}.pdf")
                            } catch (_: Exception) {
                                status = "Enter valid dates (YYYY-MM-DD) and ensure To date is not before From date."
                            }
                        }
                    ) { Text("Export PDF") }
                }
            }
        }
        if (busy) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator()
                Text("Preparing PDF from project records…")
            }
        }
        status?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
    }
}

private fun reportDescription(kind: ReportKind): String = when (kind) {
    ReportKind.DAILY -> "Attendance and work assignments for the selected date"
    ReportKind.WORKER -> "Worker identity, attendance and recorded assignment movements"
    ReportKind.TEAM -> "Team membership and recorded team movements"
    ReportKind.LOCATION -> "Open work stages by location, Pipe and individual FCU scope"
    ReportKind.HANDOVER -> "Consultant submissions, decisions and notes"
}

private suspend fun buildReportLines(
    dao: ChwDao,
    projectId: Long,
    kind: ReportKind,
    date: String,
    fromDate: String,
    toDate: String,
    workerFilter: String,
    teamFilter: String,
    locationFilter: String
): List<String> {
    val usesDateRange = kind == ReportKind.WORKER || kind == ReportKind.TEAM || kind == ReportKind.HANDOVER
    val rangeStart = if (usesDateRange) LocalDate.parse(fromDate) else LocalDate.MIN
    val rangeEnd = if (usesDateRange) LocalDate.parse(toDate) else LocalDate.MAX
    fun inRange(timestamp: Long): Boolean {
        val localDate = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
        return !localDate.isBefore(rangeStart) && !localDate.isAfter(rangeEnd)
    }
    fun overlapsRange(startedAt: Long, endedAt: Long?): Boolean {
        val start = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val end = endedAt?.let {
            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        return !start.isAfter(rangeEnd) && (end == null || !end.isBefore(rangeStart))
    }
    fun matches(value: String?, query: String): Boolean =
        query.isBlank() || value?.contains(query.trim(), ignoreCase = true) == true
    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
        timeZone = TimeZone.getDefault()
    }
    fun time(value: Long?): String = value?.let { stamp.format(Date(it)) } ?: "—"

    return when (kind) {
        ReportKind.DAILY -> {
            val workers = dao.getActiveWorkersForProject(projectId)
            val attendance = dao.getAttendanceForProjectDate(projectId, date).associateBy { it.workerId }
            val movements = dao.getAssignmentMovementHistoryForProject(projectId, Int.MAX_VALUE)
                .filter { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().toString() == date }
                .filter { matches(it.workerCode, workerFilter) || matches(it.workerName, workerFilter) }
                .filter { matches(it.locationName, locationFilter) }
            buildList {
                add("Attendance date: $date")
                add("Active workers in register: ${workers.size}")
                add("Attendance records: ${attendance.size}")
                add("")
                add("WORKER ATTENDANCE")
                workers.filter { matches(it.workerCode, workerFilter) || matches(it.fullName, workerFilter) }.forEach { worker ->
                    val status = attendance[worker.id]?.status?.name ?: "NOT RECORDED"
                    add("${worker.workerCode} | ${worker.fullName} | ${worker.jobTitle} | $status")
                }
                add("")
                add("ASSIGNMENTS STARTED ON SELECTED DATE")
                if (movements.isEmpty()) add("No assignment movements recorded for this date.")
                movements.forEach {
                    add("${it.workerCode} | ${it.workerName} | ${it.locationName} | ${it.workType} / ${it.stageKey} | Group: ${it.groupName ?: "—"} | ${time(it.startedAt)}")
                }
            }
        }
        ReportKind.WORKER -> {
            val workers = dao.getAllWorkersForProjectReport(projectId)
            val teams = dao.getTeamMovementHistoryForProject(projectId, Int.MAX_VALUE)
                .filter { overlapsRange(it.startedAt, it.endedAt) }
                .filter { matches(it.teamName, teamFilter) }
            val assignments = dao.getAssignmentMovementHistoryForProject(projectId, Int.MAX_VALUE)
                .filter { inRange(it.startedAt) || (it.endedAt?.let(::inRange) == true) }
                .filter { matches(it.locationName, locationFilter) }
            val selectedWorkerIds = workers.filter { matches(it.workerCode, workerFilter) || matches(it.fullName, workerFilter) }
                .map { it.id }.toSet()
            val teamWorkerIds = if (teamFilter.isBlank()) null else teams.map { it.workerId }.toSet()
            buildList {
                add("Worker register and movement history")
                add("Workers including archived records: ${workers.size}")
                add("")
                workers.filter { it.id in selectedWorkerIds && (teamWorkerIds == null || it.id in teamWorkerIds) }.forEach { worker ->
                    add("${worker.workerCode} | ${worker.fullName} | ${worker.jobTitle}")
                    teams.filter { it.workerId == worker.id }.forEach {
                        add("  TEAM: ${it.teamName} | ${time(it.startedAt)} to ${time(it.endedAt)}")
                    }
                    assignments.filter { it.workerId == worker.id }.forEach {
                        add("  WORK: ${it.locationName} | ${it.workType} / ${it.stageKey} | ${time(it.startedAt)} to ${time(it.endedAt)}")
                    }
                }
            }
        }
        ReportKind.TEAM -> {
            val teams = dao.getAllTeamsForProjectReport(projectId)
            val movements = dao.getTeamMovementHistoryForProject(projectId, Int.MAX_VALUE)
                .filter { inRange(it.startedAt) || (it.endedAt?.let(::inRange) == true) }
                .filter { matches(it.workerCode, workerFilter) || matches(it.workerName, workerFilter) }
            buildList {
                add("Team register and membership movement history")
                add("Teams including archived records: ${teams.size}")
                add("")
                teams.filter { matches(it.name, teamFilter) }.forEach { team ->
                    add("TEAM: ${team.name}")
                    val members = movements.filter { it.teamId == team.id }
                    if (members.isEmpty()) add("  No membership history found.")
                    members.forEach {
                        add("  ${it.workerCode} | ${it.workerName} | ${time(it.startedAt)} to ${time(it.endedAt)}")
                    }
                }
            }
        }
        ReportKind.LOCATION -> {
            val rows = dao.getCarryForwardStagesForProject(projectId)
                .filter { matches(it.locationName, locationFilter) || matches(it.scopeName, locationFilter) }
            buildList {
                add("Unfinished work by location and independent work scope")
                add("Open stages: ${rows.size}")
                add("")
                if (rows.isEmpty()) add("No In Progress or On Hold stages found.")
                rows.forEach {
                    add("${it.locationName} | ${it.workType} | Scope: ${it.scopeName} | ${it.stageKey} | ${it.statusSummary} | Work item #${it.workItemId}")
                }
            }
        }
        ReportKind.HANDOVER -> {
            val rows = dao.getHandoverReportRowsForProject(projectId)
                .filter { inRange(it.submittedAt) }
                .filter { matches(it.locationName, locationFilter) || matches(it.scopeName, locationFilter) }
            buildList {
                add("Consultant handover history")
                add("Total handover records: ${rows.size}")
                add("")
                if (rows.isEmpty()) add("No consultant handovers have been recorded.")
                rows.forEach { row: HandoverReportRow ->
                    add("#${row.handoverId} | ${row.locationName} | ${row.scopeName} | ${row.kind} | ${row.status}")
                    add("  Submitted: ${time(row.submittedAt)} | Decision: ${time(row.decidedAt)}")
                    row.notes?.takeIf { it.isNotBlank() }?.let { add("  Notes: $it") }
                }
            }
        }
    }
}

private fun renderReportPdf(
    title: String,
    date: String,
    lines: List<String>,
    output: java.io.OutputStream
) {
    val document = PdfDocument()
    val pageWidth = 595
    val pageHeight = 842
    val margin = 42f
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 9.5f
        color = android.graphics.Color.BLACK
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 19f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = android.graphics.Color.BLACK
    }
    val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 9f
        color = android.graphics.Color.DKGRAY
    }
    val maxWidth = pageWidth - margin * 2
    val wrapped = lines.flatMap { line ->
        if (line.isBlank()) listOf("") else {
            val words = line.split(Regex("\\s+"))
            val result = mutableListOf<String>()
            var current = ""
            words.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (bodyPaint.measureText(candidate) <= maxWidth) current = candidate
                else {
                    if (current.isNotEmpty()) result += current
                    current = word
                }
            }
            if (current.isNotEmpty()) result += current
            result
        }
    }
    val linesPerPage = 66
    val chunks = wrapped.chunked(linesPerPage).ifEmpty { listOf(listOf("No records available.")) }
    chunks.forEachIndexed { index, chunk ->
        val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
        val page = document.startPage(info)
        val canvas = page.canvas
        canvas.drawText("CHW TRACKER", margin, 42f, metaPaint)
        canvas.drawText(title, margin, 72f, titlePaint)
        canvas.drawText("Report date: $date    Generated: ${DateFormat.getDateTimeInstance().format(Date())}", margin, 91f, metaPaint)
        canvas.drawLine(margin, 104f, pageWidth - margin, 104f, metaPaint)
        var y = 124f
        chunk.forEach { line ->
            if (line.isNotEmpty()) canvas.drawText(line, margin, y, bodyPaint)
            y += 10.2f
        }
        canvas.drawLine(margin, pageHeight - 40f, pageWidth - margin, pageHeight - 40f, metaPaint)
        canvas.drawText("Page ${index + 1} of ${chunks.size}", margin, pageHeight - 24f, metaPaint)
        document.finishPage(page)
    }
    try {
        document.writeTo(output)
    } finally {
        document.close()
    }
}
