package com.example.chwtracker.data.importing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xml.sax.helpers.AttributesImpl
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

class XlsxImportException(message: String) : IllegalArgumentException(message)

/** Bounded, read-only XLSX reader for the documented CHW Tracker project template. */
class XlsxProjectWorkbookReader(
    private val maxEntries: Int = 80,
    private val maxExpandedBytes: Long = 24L * 1024 * 1024,
    private val maxEntryBytes: Int = 8 * 1024 * 1024,
    private val maxRows: Int = 20_000,
    private val maxCells: Int = 200_000,
    private val maxCellLength: Int = 4_096
) {
    private data class Cell(val value: String, val type: String, val formula: Boolean = false)
    private data class Row(val number: Int, val values: Map<String, Cell>)
    private data class SheetRef(val name: String, val relationshipId: String)
    private data class Rel(val target: String, val external: Boolean)
    private data class Table(val rows: Map<Int, Map<Int, Cell>>) {
        fun dataRows(): List<Int> = rows.keys.filter { n ->
            n > 1 && rows[n].orEmpty().values.any { it.value.isNotBlank() || it.formula }
        }.sorted()
    }

    fun read(input: InputStream): ProjectImportDraft {
        val files = unzip(input)
        val sheetRefs = parseSheets(required(files, "xl/workbook.xml"))
        val relationships = parseRelationships(required(files, "xl/_rels/workbook.xml.rels"))
        val sharedStrings = files["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val expected = setOf("Instructions", "Project", "ServiceLevels", "ServiceZones", "Towers", "Floors", "Units", "UnitFCUs", "ServiceEquipment")
        if (sheetRefs.size != expected.size || sheetRefs.map { it.name }.toSet() != expected) {
            throw XlsxImportException("Workbook must contain exactly the nine documented CHW Tracker sheets.")
        }
        val tables = sheetRefs.associate { sheet ->
            val rel = relationships[sheet.relationshipId] ?: throw XlsxImportException("Missing relationship for sheet " + sheet.name)
            if (rel.external) throw XlsxImportException("External worksheet links are not supported.")
            val path = resolveWorksheetPath(rel.target)
            sheet.name to parseWorksheet(sheet.name, required(files, path), sharedStrings)
        }

        val templateVersion = readInstructions(tables.getValue("Instructions"))
        val projectTable = tables.getValue("Project")
        val projectRows = readRows(projectTable, "Project", listOf("ProjectCode", "ProjectName", "Description")).ifEmpty {
            val headers = projectTable.rows[1].orEmpty().entries.associate { it.value.value.trim() to it.key }
            val blankTemplateRow = projectTable.rows[2]
                ?: throw XlsxImportException("Project sheet must contain one editable data row.")
            val namedCells = headers.mapNotNull { (name, column) ->
                blankTemplateRow[column]?.let { name to it }
            }.toMap()
            listOf(Row(2, namedCells))
        }
        if (projectRows.size != 1) throw XlsxImportException("Project sheet must contain exactly one data row.")
        val project = projectRows.single()

        val serviceLevels = readRows(tables.getValue("ServiceLevels"), "ServiceLevels", listOf("ServiceLevelCode", "ServiceLevelName")).map {
            ServiceLevelRow(text(it, "ServiceLevels", "ServiceLevelCode"), text(it, "ServiceLevels", "ServiceLevelName"), it.number)
        }
        val serviceZones = readRows(tables.getValue("ServiceZones"), "ServiceZones", listOf("ServiceLevelCode", "ZoneCode", "ZoneName")).map {
            ServiceZoneRow(text(it, "ServiceZones", "ServiceLevelCode"), text(it, "ServiceZones", "ZoneCode"), text(it, "ServiceZones", "ZoneName"), it.number)
        }
        val towers = readRows(tables.getValue("Towers"), "Towers", listOf("TowerCode", "TowerName")).map {
            TowerRow(text(it, "Towers", "TowerCode"), text(it, "Towers", "TowerName"), it.number)
        }
        val floors = readRows(tables.getValue("Floors"), "Floors", listOf("TowerCode", "FloorNumber", "FloorName")).map {
            FloorRow(text(it, "Floors", "TowerCode"), integer(it, "Floors", "FloorNumber"), optional(it, "Floors", "FloorName"), it.number)
        }
        val units = readRows(tables.getValue("Units"), "Units", listOf("TowerCode", "FloorNumber", "UnitCode", "UnitType")).map {
            UnitRow(
                text(it, "Units", "TowerCode"),
                integer(it, "Units", "FloorNumber"),
                text(it, "Units", "UnitCode"),
                enumValue<ImportedUnitType>(text(it, "Units", "UnitType"), "Units", "UnitType", it.number),
                it.number
            )
        }
        val unitFcus = readRows(tables.getValue("UnitFCUs"), "UnitFCUs", listOf("TowerCode", "FloorNumber", "UnitCode", "RoomKey", "RoomName", "FcuLabel")).map {
            UnitFcuRow(
                text(it, "UnitFCUs", "TowerCode"),
                integer(it, "UnitFCUs", "FloorNumber"),
                text(it, "UnitFCUs", "UnitCode"),
                text(it, "UnitFCUs", "RoomKey"),
                text(it, "UnitFCUs", "RoomName"),
                optional(it, "UnitFCUs", "FcuLabel"),
                it.number
            )
        }
        val equipment = readRows(tables.getValue("ServiceEquipment"), "ServiceEquipment", listOf("EquipmentName", "EquipmentType", "ServiceLevelCode", "ZoneCode", "Description")).map {
            ServiceEquipmentRow(
                text(it, "ServiceEquipment", "EquipmentName"),
                enumValue<ImportedEquipmentType>(text(it, "ServiceEquipment", "EquipmentType"), "ServiceEquipment", "EquipmentType", it.number),
                text(it, "ServiceEquipment", "ServiceLevelCode"),
                text(it, "ServiceEquipment", "ZoneCode"),
                optional(it, "ServiceEquipment", "Description"),
                it.number
            )
        }
        return ProjectImportDraft(
            templateVersion = templateVersion,
            projectCode = optional(project, "Project", "ProjectCode").orEmpty(),
            projectName = optional(project, "Project", "ProjectName").orEmpty(),
            description = optional(project, "Project", "Description"),
            serviceLevels = serviceLevels,
            serviceZones = serviceZones,
            towers = towers,
            floors = floors,
            units = units,
            unitFcus = unitFcus,
            serviceEquipment = equipment
        )
    }

    private fun readRows(table: Table, sheet: String, allowed: List<String>): List<Row> {
        val header = table.rows[1].orEmpty()
        if (header.isEmpty()) throw XlsxImportException(sheet + ": header row is missing.")
        val columns = linkedMapOf<String, Int>()
        header.forEach { (index, cell) ->
            if (cell.formula) throw XlsxImportException(sheet + " row 1: formulas are not allowed.")
            val name = cell.value.trim()
            if (name.isNotEmpty()) {
                if (name !in allowed) throw XlsxImportException(sheet + " row 1: unsupported header '" + name + "'.")
                if (columns.put(name, index) != null) throw XlsxImportException(sheet + " row 1: duplicate header '" + name + "'.")
            }
        }
        val optionalHeaders = setOf("Description", "FloorName", "FcuLabel")
        val missing = allowed.filter { it !in columns && it !in optionalHeaders }
        if (missing.isNotEmpty()) throw XlsxImportException(sheet + " row 1: missing header(s): " + missing.joinToString())
        return table.dataRows().map { rowNumber ->
            val rawCells = table.rows[rowNumber].orEmpty()
            val knownColumns = columns.values.toSet()
            val unexpected = rawCells.filter { (column, cell) -> column !in knownColumns && (cell.value.isNotBlank() || cell.formula) }
            if (unexpected.isNotEmpty()) {
                throw XlsxImportException(sheet + " row " + rowNumber + ": data exists outside the documented columns.")
            }
            val values = columns.mapNotNull { (name, column) ->
                rawCells[column]?.let { name to it }
            }.toMap()
            Row(rowNumber, values)
        }
    }

    private fun text(row: Row, sheet: String, column: String): String {
        val cell = row.values[column] ?: throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": value is required.")
        if (cell.formula) throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": formulas are not allowed.")
        val value = cell.value.trim()
        if (value.isEmpty()) throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": value is required.")
        if (value.length > maxCellLength) throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": text exceeds the allowed length.")
        val identifierColumns = setOf("ProjectCode", "ServiceLevelCode", "ZoneCode", "TowerCode", "UnitCode", "RoomKey", "EquipmentName")
        if (column in identifierColumns && cell.type !in setOf("s", "inlineStr", "str")) {
            throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": identifiers must be stored as Excel text cells.")
        }
        return value
    }

    private fun optional(row: Row, sheet: String, column: String): String? {
        val cell = row.values[column] ?: return null
        if (cell.formula) throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": formulas are not allowed.")
        val value = cell.value.trim()
        if (value.length > maxCellLength) throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": text exceeds the allowed length.")
        return value.ifBlank { null }
    }

    private fun integer(row: Row, sheet: String, column: String): Int {
        val cell = row.values[column] ?: throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": value is required.")
        if (cell.formula) throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": formulas are not allowed.")
        return cell.value.trim().toIntOrNull()
            ?: throw XlsxImportException(sheet + " row " + row.number + ", " + column + ": expected a whole number.")
    }

    private inline fun <reified T : Enum<T>> enumValue(value: String, sheet: String, column: String, row: Int): T =
        enumValues<T>().firstOrNull { it.name.equals(value, ignoreCase = true) }
            ?: throw XlsxImportException(sheet + " row " + row + ", " + column + ": unsupported value '" + value + "'.")

    private fun readInstructions(table: Table): Int {
        val header = table.rows[1].orEmpty()
        if (header.values.any { it.formula }) throw XlsxImportException("Instructions row 1: formulas are not allowed.")
        val values = linkedMapOf<String, String>()
        val keyColumn = header.entries.firstOrNull { it.value.value.trim() == "Key" }?.key
        val valueColumn = header.entries.firstOrNull { it.value.value.trim() == "Value" }?.key
        if (keyColumn != null && valueColumn != null) {
            table.dataRows().forEach { row ->
                val keyCell = table.rows[row]?.get(keyColumn)
                val valueCell = table.rows[row]?.get(valueColumn)
                if (keyCell?.formula == true || valueCell?.formula == true) {
                    throw XlsxImportException("Instructions row " + row + ": formulas are not allowed.")
                }
                val key = keyCell?.value?.trim().orEmpty()
                val value = valueCell?.value?.trim().orEmpty()
                if (key.isNotBlank()) values[key] = value
            }
        } else {
            val columns = header.entries.associate { it.value.value.trim() to it.key }
            val row = table.dataRows().firstOrNull() ?: throw XlsxImportException("Instructions sheet is empty.")
            columns.forEach { (name, column) -> values[name] = table.rows[row]?.get(column)?.value?.trim().orEmpty() }
        }
        val version = values["TemplateVersion"]?.toIntOrNull()
            ?: throw XlsxImportException("Instructions: TemplateVersion must be 1.")
        if (values["WorkbookPurpose"] != "CHW Tracker Project Import") {
            throw XlsxImportException("Instructions: WorkbookPurpose must be 'CHW Tracker Project Import'.")
        }
        return version
    }

    private fun unzip(input: InputStream): Map<String, ByteArray> {
        val files = linkedMapOf<String, ByteArray>()
        var expanded = 0L
        var entries = 0
        ZipInputStream(input, StandardCharsets.UTF_8).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > maxEntries) throw XlsxImportException("Workbook contains too many ZIP entries.")
                val name = entry.name
                if (!entry.isDirectory) {
                    if (name.startsWith("/") || name.contains("\\") || name.contains(":") ||
                        name.split('/').any { it == ".." || it.isEmpty() }
                    ) throw XlsxImportException("Workbook contains an unsafe ZIP path.")
                    if (name.contains("vbaProject.bin", true) || name.contains("externalLinks", true) || name.contains("embeddings", true)) {
                        throw XlsxImportException("Macros, external links and embedded files are not supported.")
                    }
                    if (files.containsKey(name)) throw XlsxImportException("Workbook contains duplicate ZIP entries.")
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var entryBytes = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        entryBytes += count
                        expanded += count
                        if (entryBytes > maxEntryBytes || expanded > maxExpandedBytes) {
                            throw XlsxImportException("Workbook exceeds the allowed expanded size.")
                        }
                        output.write(buffer, 0, count)
                    }
                    files[name] = output.toByteArray()
                }
                zip.closeEntry()
            }
        }
        if (files.isEmpty()) throw XlsxImportException("Selected file is not a valid .xlsx workbook.")
        return files
    }

    private fun required(files: Map<String, ByteArray>, path: String): ByteArray =
        files[path] ?: throw XlsxImportException("Workbook package is missing " + path + ".")

    private fun resolveWorksheetPath(target: String): String {
        if (target.startsWith("/") || target.contains("\\") || target.split('/').any { it == ".." }) {
            throw XlsxImportException("Workbook contains an unsafe worksheet relationship.")
        }
        val path = if (target.startsWith("xl/")) target else "xl/" + target
        if (!path.startsWith("xl/worksheets/") || path.endsWith("/")) {
            throw XlsxImportException("Workbook worksheet relationship is invalid.")
        }
        return path
    }

    private fun parseSheets(bytes: ByteArray): List<SheetRef> {
        val result = mutableListOf<SheetRef>()
        parseXml(bytes, object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
                if (qName.substringAfter(':') == "sheet") {
                    val name = attributes.getValue("name") ?: return
                    val id = attributes.getValue("r:id") ?: attributes.getValue("id") ?: return
                    result += SheetRef(name, id)
                }
            }
        })
        if (result.isEmpty() || result.map { it.name }.distinct().size != result.size) {
            throw XlsxImportException("Workbook has no worksheets or duplicate worksheet names.")
        }
        return result
    }

    private fun parseRelationships(bytes: ByteArray): Map<String, Rel> {
        val result = linkedMapOf<String, Rel>()
        parseXml(bytes, object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
                if (qName.substringAfter(':') == "Relationship") {
                    val id = attributes.getValue("Id") ?: return
                    val target = attributes.getValue("Target") ?: return
                    result[id] = Rel(target, attributes.getValue("TargetMode")?.equals("External", true) == true)
                }
            }
        })
        return result
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        var inItem = false
        var inText = false
        var value = StringBuilder()
        parseXml(bytes, object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
                when (qName.substringAfter(':')) {
                    "si" -> { inItem = true; value = StringBuilder() }
                    "t" -> if (inItem) inText = true
                }
            }
            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (inItem && inText) {
                    if (value.length + length > maxCellLength) {
                        throw XlsxImportException("Workbook contains a shared string exceeding the text limit.")
                    }
                    value.append(ch, start, length)
                }
            }
            override fun endElement(uri: String?, localName: String?, qName: String) {
                when (qName.substringAfter(':')) {
                    "t" -> inText = false
                    "si" -> {
                        if (result.size >= 100_000) throw XlsxImportException("Workbook contains too many shared strings.")
                        result += value.toString()
                        inItem = false
                    }
                }
            }
        })
        return result
    }

    private fun parseWorksheet(sheet: String, bytes: ByteArray, shared: List<String>): Table {
        val rows = linkedMapOf<Int, MutableMap<Int, Cell>>()
        var row = 0
        var column = -1
        var type = ""
        var value = StringBuilder()
        var inValue = false
        var inInlineText = false
        var formula = false
        var cellCount = 0
        parseXml(bytes, object : DefaultHandler() {
            override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
                when (qName.substringAfter(':')) {
                    "row" -> {
                        row = attributes.getValue("r")?.toIntOrNull() ?: row + 1
                        if (row > maxRows) throw XlsxImportException(sheet + " exceeds the row limit.")
                    }
                    "c" -> {
                        column = columnIndex(attributes.getValue("r").orEmpty())
                        type = attributes.getValue("t").orEmpty()
                        value = StringBuilder()
                        formula = false
                    }
                    "v" -> inValue = true
                    "t" -> if (type == "inlineStr") inInlineText = true
                    "f" -> formula = true
                }
            }
            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (inValue || inInlineText) {
                    if (value.length + length > maxCellLength) throw XlsxImportException(sheet + " contains a cell exceeding the text limit.")
                    value.append(ch, start, length)
                }
            }
            override fun endElement(uri: String?, localName: String?, qName: String) {
                when (qName.substringAfter(':')) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> if (row > 0 && column >= 0) {
                        cellCount++
                        if (cellCount > maxCells) throw XlsxImportException(sheet + " exceeds the cell limit.")
                        val raw = value.toString()
                        val resolved = if (type == "s") {
                            val index = raw.toIntOrNull() ?: throw XlsxImportException(sheet + " contains an invalid shared-string index.")
                            shared.getOrNull(index) ?: throw XlsxImportException(sheet + " references a missing shared string.")
                        } else raw
                        rows.getOrPut(row) { linkedMapOf() }[column] = Cell(resolved, type, formula)
                        column = -1
                    }
                }
            }
        })
        return Table(rows)
    }

    private fun columnIndex(reference: String): Int {
        val letters = reference.takeWhile { it.isLetter() }
        if (letters.isEmpty()) return -1
        var value = 0
        letters.uppercase().forEach { char ->
            value = value * 26 + (char.code - 'A'.code + 1)
            if (value > 16_384) return -1
        }
        return value - 1
    }

    /**
     * Android's SAX implementation does not consistently expose the Apache SAX security
     * feature URIs. Use Android's platform pull parser instead and explicitly disable DTD
     * processing. A DOCDECL is rejected, so external entities and entity expansion are
     * never resolved while parsing an imported workbook.
     */
    private fun parseXml(bytes: ByteArray, handler: DefaultHandler) {
        // FEATURE_PROCESS_DOCDECL=false prevents DTD processing, but Android parsers may
        // silently omit the DOCDECL event. Reject the declaration in the raw XML bytes too.
        rejectDocumentTypeDeclaration(bytes)
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

            while (true) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> {
                        val localName = parser.name
                        val prefix = parser.prefix.orEmpty()
                        val qName = if (prefix.isEmpty()) localName else "$prefix:$localName"
                        val attributes = AttributesImpl()
                        for (index in 0 until parser.attributeCount) {
                            val attributeName = parser.getAttributeName(index)
                            val attributePrefix = parser.getAttributePrefix(index).orEmpty()
                            val attributeQName = if (attributePrefix.isEmpty()) attributeName else "$attributePrefix:$attributeName"
                            attributes.addAttribute(
                                parser.getAttributeNamespace(index).orEmpty(),
                                attributeName,
                                attributeQName,
                                "CDATA",
                                parser.getAttributeValue(index)
                            )
                        }
                        handler.startElement(parser.namespace.orEmpty(), localName, qName, attributes)
                    }
                    XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.IGNORABLE_WHITESPACE -> {
                        val value = parser.text.orEmpty()
                        if (value.isNotEmpty()) handler.characters(value.toCharArray(), 0, value.length)
                    }
                    XmlPullParser.END_TAG -> {
                        val localName = parser.name
                        val prefix = parser.prefix.orEmpty()
                        val qName = if (prefix.isEmpty()) localName else "$prefix:$localName"
                        handler.endElement(parser.namespace.orEmpty(), localName, qName)
                    }
                    XmlPullParser.DOCDECL -> {
                        throw XlsxImportException("Workbook XML document type declarations are not allowed.")
                    }
                    XmlPullParser.ENTITY_REF -> {
                        throw XlsxImportException("Workbook XML contains an unsupported entity reference.")
                    }
                    XmlPullParser.END_DOCUMENT -> return
                }
                parser.next()
            }
        } catch (error: XlsxImportException) {
            throw error
        } catch (error: Exception) {
            throw XlsxImportException("Workbook XML is malformed or unsupported: " + (error.message ?: "parse error"))
        }
    }
    private fun rejectDocumentTypeDeclaration(bytes: ByteArray) {
        val marker = "<!DOCTYPE".toByteArray(StandardCharsets.US_ASCII)
        if (bytes.size < marker.size) return
        for (start in 0..(bytes.size - marker.size)) {
            var matches = true
            for (offset in marker.indices) {
                if (bytes[start + offset] != marker[offset]) {
                    matches = false
                    break
                }
            }
            if (matches) {
                throw XlsxImportException("Workbook XML document type declarations are not allowed.")
            }
        }
    }

}
