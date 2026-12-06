package com.example.chwtracker.data.importing

import com.example.chwtracker.data.AreaType
import com.example.chwtracker.data.ChwDao
import com.example.chwtracker.data.LocationEntity
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ProjectExportMode { SIMPLE, FULL }

/** Exports one selected project, including its live work-stage progress and handover history. */
class ProjectWorkbookExporter(private val dao: ChwDao) {
    private data class Sheet(val name: String, val rows: List<List<String?>>)

    suspend fun write(projectId: Long, output: OutputStream, mode: ProjectExportMode = ProjectExportMode.FULL) {
        val project = checkNotNull(dao.getProjectById(projectId)) { "Selected project is unavailable." }
        val identity = dao.getProjectImportIdentity(projectId)
        val areas = dao.getSiteAreas(projectId)
        val serviceArea = areas.firstOrNull { it.type == AreaType.SERVICE }
        val residentialArea = areas.firstOrNull { it.type == AreaType.RESIDENTIAL }
        val serviceRoots = serviceArea?.let { dao.getAreaRoots(it.id) }.orEmpty()
        val residentialRoots = residentialArea?.let { dao.getAreaRoots(it.id) }.orEmpty()

        val levels = mutableListOf(listOf("ServiceLevelCode", "ServiceLevelName"))
        val zones = mutableListOf(listOf("ServiceLevelCode", "ZoneCode", "ZoneName"))
        val towers = mutableListOf(listOf("TowerCode", "TowerName"))
        val floors = mutableListOf(listOf("TowerCode", "FloorNumber", "FloorName"))
        val units = mutableListOf(listOf("TowerCode", "FloorNumber", "UnitCode", "UnitType"))
        val fcus = mutableListOf(listOf("TowerCode", "FloorNumber", "UnitCode", "RoomKey", "RoomName", "FcuLabel"))
        val equipment = mutableListOf(listOf("EquipmentName", "EquipmentType", "ServiceLevelCode", "ZoneCode", "Description"))
        val progress = mutableListOf<List<String?>>(listOf("LocationType", "LocationCode", "LocationName", "WorkType", "Scope", "Stage", "Status", "ScopeProgressPercent", "StartedAt", "CompletedAt", "LastUpdatedAt"))
        val handovers = mutableListOf<List<String?>>(listOf("HandoverID", "Location", "Scope", "HandoverType", "Status", "SubmittedAt", "DecidedAt", "Notes"))
        val activity = mutableListOf(listOf("EventType", "OccurredAt", "RelatedType", "RelatedID", "LocationID", "WorkerID", "TeamID", "BeforeJSON", "AfterJSON", "Note"))

        val allLocations = mutableListOf<LocationEntity>()
        suspend fun collect(parent: LocationEntity) {
            allLocations += parent
            dao.getLocationChildren(parent.id).forEach { child -> collect(child) }
        }
        serviceRoots.forEach { collect(it) }
        residentialRoots.forEach { collect(it) }

        serviceRoots.forEach { level ->
            levels += listOf(level.code, level.displayName)
            dao.getLocationChildren(level.id).forEach { zone ->
                zones += listOf(level.code, zone.code, zone.displayName)
                dao.getServiceEquipmentForZone(zone.id).forEach { item ->
                    equipment += listOf(item.equipmentName, item.equipmentType.name, level.code, zone.code, item.description)
                }
            }
        }

        residentialRoots.forEach { tower ->
            towers += listOf(tower.code, tower.displayName)
            dao.getLocationChildren(tower.id).forEach { floor ->
                val floorNumber = floor.code.removePrefix("F").toIntOrNull()?.toString() ?: floor.code
                floors += listOf(tower.code, floorNumber, floor.displayName)
                dao.getLocationChildren(floor.id).forEach { unit ->
                    val config = dao.getUnitConfiguration(unit.id)
                    units += listOf(tower.code, floorNumber, unit.code, config?.unitType ?: "")
                    if (config != null) {
                        val rooms = dao.getUnitRooms(config.id)
                        val fcuByRoom = dao.getUnitFcus(config.id).associateBy { it.roomId }
                        rooms.forEach { room ->
                            fcus += listOf(tower.code, floorNumber, unit.code, room.roomKey, room.displayName, fcuByRoom[room.id]?.label ?: "")
                        }
                    }
                }
            }
        }

        allLocations.forEach { location ->
            dao.getWorkItemsForLocation(location.id).forEach { item ->
                val stages = dao.getWorkStages(item.id)
                val completedPercent = if (stages.isEmpty()) 0 else
                    (stages.count { it.status.name == "COMPLETED" } * 100) / stages.size
                stages.forEach { stage ->
                    progress += listOf(
                        location.type.name, location.code, location.displayName, item.workType.name,
                        item.scopeKey, stage.stageKey, stage.status.name, completedPercent.toString(),
                        stage.startedAt?.let(::formatTimestamp), stage.completedAt?.let(::formatTimestamp),
                        formatTimestamp(stage.updatedAt)
                    )
                }
            }
        }
        dao.getHandoverReportRowsForProject(projectId).forEach { row ->
            handovers += listOf(
                row.handoverId.toString(), row.locationName, row.scopeName, row.kind, row.status,
                formatTimestamp(row.submittedAt), row.decidedAt?.let(::formatTimestamp), row.notes.orEmpty()
            )
        }
        dao.getRecentActivityEventsForProject(projectId, Int.MAX_VALUE).forEach { event ->
            activity += listOf(
                event.eventType, formatTimestamp(event.occurredAt), event.relatedType.orEmpty(),
                event.relatedId?.toString().orEmpty(), event.locationId?.toString().orEmpty(),
                event.workerId?.toString().orEmpty(), event.teamId?.toString().orEmpty(),
                event.beforeJson.orEmpty(), event.afterJson.orEmpty(), event.note.orEmpty()
            )
        }

        val stageRows = progress.drop(1)
        val completedStages = stageRows.count { it.getOrNull(6) == "COMPLETED" }
        val inProgressStages = stageRows.count { it.getOrNull(6) == "IN_PROGRESS" }
        val onHoldStages = stageRows.count { it.getOrNull(6) == "ON_HOLD" }
        val notReadyStages = stageRows.count { it.getOrNull(6) == "NOT_READY" }
        val readyStages = stageRows.count { it.getOrNull(6) == "READY" }
        val totalStages = stageRows.size
        val overallPercent = if (totalStages == 0) 0 else completedStages * 100 / totalStages

        val simpleStructure = mutableListOf<List<String?>>(
            listOf("Record Type", "Tower", "Floor", "Unit", "Unit Type", "Room", "FCU", "Equipment", "Equipment Type", "Service Level", "Zone", "Description")
        )
        towers.drop(1).forEach { row -> simpleStructure += listOf("Tower", row.getOrNull(0), "", "", "", "", "", "", "", "", "", "") }
        floors.drop(1).forEach { row -> simpleStructure += listOf("Floor", row.getOrNull(0), row.getOrNull(2), "", "", "", "", "", "", "", "", "") }
        units.drop(1).forEach { row -> simpleStructure += listOf("Unit", row.getOrNull(0), row.getOrNull(1), row.getOrNull(2), row.getOrNull(3), "", "", "", "", "", "", "") }
        fcus.drop(1).forEach { row -> simpleStructure += listOf("FCU", row.getOrNull(0), row.getOrNull(1), row.getOrNull(2), "", row.getOrNull(4), row.getOrNull(5), "", "", "", "", "") }
        equipment.drop(1).forEach { row -> simpleStructure += listOf("Equipment", "", "", "", "", "", "", row.getOrNull(0), row.getOrNull(1), row.getOrNull(2), row.getOrNull(3), row.getOrNull(4)) }

        val simpleSummary = listOf(
            listOf("Project Summary", "Value"),
            listOf("Project Name", project.name),
            listOf("Project Code", identity?.projectCode.orEmpty()),
            listOf("Overall Completion", "$overallPercent%"),
            listOf("Total Work Stages", totalStages.toString()),
            listOf("Completed", completedStages.toString()),
            listOf("In Progress", inProgressStages.toString()),
            listOf("On Hold", onHoldStages.toString()),
            listOf("Ready", readyStages.toString()),
            listOf("Not Ready", notReadyStages.toString()),
            listOf("Towers", (towers.size - 1).toString()),
            listOf("Units", (units.size - 1).toString()),
            listOf("Service Equipment", (equipment.size - 1).toString())
        )
        val fullSheets = listOf(
            Sheet("Instructions", listOf(
                listOf("Key", "Value"),
                listOf("TemplateVersion", "1"),
                listOf("WorkbookPurpose", "CHW Tracker Project Export"),
                listOf("Notes", "Includes project structure, current work-stage statuses, start/completion timestamps, and consultant handover history.")
            )),
            Sheet("Project", listOf(listOf("ProjectCode", "ProjectName", "Description"), listOf(identity?.projectCode.orEmpty(), project.name, identity?.description.orEmpty()))),
            Sheet("ServiceLevels", levels),
            Sheet("ServiceZones", zones),
            Sheet("Towers", towers),
            Sheet("Floors", floors),
            Sheet("Units", units),
            Sheet("UnitFCUs", fcus),
            Sheet("ServiceEquipment", equipment),
            Sheet("ProjectProgressSummary", listOf(
                listOf("Metric", "Value"),
                listOf("TotalStages", totalStages.toString()),
                listOf("CompletedStages", completedStages.toString()),
                listOf("InProgressStages", inProgressStages.toString()),
                listOf("OnHoldStages", onHoldStages.toString()),
                listOf("ReadyStages", readyStages.toString()),
                listOf("NotReadyStages", notReadyStages.toString()),
                listOf("OverallCompletionPercent", overallPercent.toString())
            )),
            Sheet("WorkProgress", progress),
            Sheet("ConsultantHandovers", handovers),
            Sheet("ActivityLog", activity)
        )
        val simpleSheets = listOf(
            Sheet("Project Summary", simpleSummary),
            Sheet("Work Progress", progress),
            Sheet("Equipment & Units", simpleStructure),
            Sheet("Consultant Handover", handovers)
        )
        writeWorkbook(if (mode == ProjectExportMode.SIMPLE) simpleSheets else fullSheets, output)
    }

    private fun formatTimestamp(value: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(value))

    private fun writeWorkbook(sheets: List<Sheet>, output: OutputStream) {
        ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
            entry(zip, "[Content_Types].xml", contentTypes(sheets.size))
            entry(zip, "_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            entry(zip, "xl/workbook.xml", workbook(sheets))
            entry(zip, "xl/_rels/workbook.xml.rels", workbookRelationships(sheets.size))
            sheets.forEachIndexed { index, sheet -> entry(zip, "xl/worksheets/sheet${index + 1}.xml", worksheet(sheet.rows)) }
        }
    }

    private fun contentTypes(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        for (i in 1..count) append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        append("</Types>")
    }

    private fun workbook(sheets: List<Sheet>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { index, sheet -> append("""<sheet name="${xml(sheet.name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""") }
        append("</sheets></workbook>")
    }

    private fun workbookRelationships(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        append("</Relationships>")
    }

    private fun worksheet(rows: List<List<String?>>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIndex, values ->
            val rowNumber = rowIndex + 1
            append("""<row r="$rowNumber">""")
            values.forEachIndexed { columnIndex, value ->
                val ref = columnName(columnIndex + 1) + rowNumber
                append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xml(value.orEmpty())}</t></is></c>""")
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(number: Int): String {
        var value = number
        val result = StringBuilder()
        while (value > 0) {
            result.insert(0, ('A'.code + (value - 1) % 26).toChar())
            value = (value - 1) / 26
        }
        return result.toString()
    }

    private fun xml(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch == '\t' || ch == '\n' || ch == '\r' || ch.code >= 0x20) append(ch)
            }
        }
    }

    private fun entry(zip: ZipOutputStream, name: String, value: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }
}
