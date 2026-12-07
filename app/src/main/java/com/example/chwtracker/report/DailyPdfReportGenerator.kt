package com.example.chwtracker.report

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.chwtracker.presentation.DailyReportData
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Creates a self-contained English PDF on local storage; no network or cloud APIs. */
object DailyPdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val LEFT = 44f
    private const val RIGHT = 551f
    private const val TOP = 54f
    private const val BOTTOM = 790f

    fun contentLines(data: DailyReportData): List<String> = buildList {
        add("CHW TRACKER")
        add("DAILY PROJECT REPORT")
        add("Report date: ${data.reportDate}")
        add("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(data.generatedAtMillis))}")
        add("")
        add("PROJECT DETAILS")
        add("Project: ${data.project.projectName}")
        add("Project code: ${data.project.projectCode}")
        add("Category: ${data.project.projectCategory}")
        add("Client: ${data.project.clientName.ifBlank { "Not specified" }}")
        add("Consultant: ${data.project.consultantName.ifBlank { "Not specified" }}")
        add("Contractor: ${data.project.contractorName.ifBlank { "Not specified" }}")
        add("Location: ${data.project.location.ifBlank { "Not specified" }}")
        add("")
        add("PROJECT DASHBOARD")
        add("Service levels: ${data.stats.serviceLevels}")
        add("Service zones: ${data.stats.serviceZones}")
        add("Towers: ${data.stats.towers}")
        add("Floors: ${data.stats.floors}")
        add("Units: ${data.stats.units}")
        add("Rooms: ${data.stats.rooms}")
        add("FCUs: ${data.stats.fcus}")
        add("Service equipment: ${data.stats.serviceEquipment}")
        add("Teams: ${data.stats.teams}")
        add("Workers: ${data.stats.workers}")
        add("Assignments: ${data.stats.assignments}")
        add("")
        add("DAILY WORKER ASSIGNMENTS")
        if (data.workerAssignments.isEmpty()) {
            add("No active worker assignments for present workers on this date.")
        } else {
            data.workerAssignments.forEach { assignment ->
                add(assignment.workerName + " | " + assignment.tradeRole + " | " + assignment.locationCode)
                if (assignment.stageTitle.isNotBlank()) add("  " + assignment.stageTitle)
            }
        }
        add("")
        add("WORK PROGRESS")
        add("Total stages: ${data.stats.totalStages}")
        add("Completed: ${data.stats.completedStages}")
        add("In progress: ${data.stats.inProgressStages}")
        add("Ready: ${data.stats.readyStages}")
        add("On hold: ${data.stats.onHoldStages}")
        add("Not ready: ${data.stats.pendingStages}")
        add("Consultant submissions: ${data.stats.submittedStages}")
        add("Consultant approvals: ${data.stats.approvedStages}")
        add("Completion: ${data.stats.completionPercent}%")
        add("")
        add("DAILY ACTIVITY LOG")
        if (data.activity.isEmpty()) {
            add("No recorded activity for this project on the report date.")
        } else {
            data.activity.sortedBy { it.timestampMillis }.forEach { event ->
                val time = SimpleDateFormat("HH:mm", Locale.US).format(Date(event.timestampMillis))
                add("$time | ${event.actionType} | ${event.affectedCode}")
                if (event.details.isNotBlank()) add("  ${event.details}")
            }
        }
        add("")
        add("This report was generated locally by CHW Tracker.")
    }

    fun generate(data: DailyReportData, outputDirectory: File): File {
        require(data.project.id > 0L) { "A saved project is required for report generation" }
        require(outputDirectory.exists() || outputDirectory.mkdirs()) {
            "Could not create the local reports directory"
        }
        val safeCode = data.project.projectCode.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "project" }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(data.generatedAtMillis))
        val output = File(outputDirectory, "${safeCode}_daily_report_$timestamp.pdf")
        val document = PdfDocument()
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(40, 48, 58)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val heading = Paint(body).apply {
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val title = Paint(body).apply {
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        try {
            var pageNumber = 0
            var page: PdfDocument.Page? = null
            var canvas: android.graphics.Canvas? = null
            var y = TOP
            fun startPage() {
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page!!.canvas
                y = TOP
                canvas!!.drawText("CHW Tracker", LEFT, 28f, heading)
                canvas!!.drawText("Page $pageNumber", RIGHT - 42f, 28f, body)
                canvas!!.drawLine(LEFT, 38f, RIGHT, 38f, body)
            }
            fun finishPage() {
                page?.let { document.finishPage(it) }
                page = null
                canvas = null
            }
            startPage()
            contentLines(data).forEachIndexed { index, line ->
                if (y > BOTTOM) {
                    finishPage()
                    startPage()
                }
                val paint = when {
                    index == 0 -> title
                    line in setOf("DAILY PROJECT REPORT", "PROJECT DETAILS", "PROJECT DASHBOARD", "WORK PROGRESS", "DAILY WORKER ASSIGNMENTS", "DAILY ACTIVITY LOG") -> heading
                    else -> body
                }
                if (line.isBlank()) {
                    y += 9f
                } else {
                    canvas!!.drawText(line.take(110), LEFT, y, paint)
                    y += if (paint === heading || paint === title) 23f else 17f
                }
            }
            finishPage()
            FileOutputStream(output).use { stream -> document.writeTo(stream) }
        } catch (failure: Exception) {
            output.delete()
            throw failure
        } finally {
            document.close()
        }
        check(output.isFile && output.length() > 0L) { "The PDF report was not saved" }
        return output
    }
}
