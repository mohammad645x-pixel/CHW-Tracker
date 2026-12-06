package com.example.chwtracker.data.importing

import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates a minimal standards-compliant XLSX workbook matching XlsxProjectWorkbookReader.
 * Baseline service levels, Parts, towers and floors are prefilled; project identity and
 * operator-owned unit/equipment rows are intentionally blank.
 */
class XlsxProjectWorkbookTemplateWriter {
    private data class Sheet(val name: String, val rows: List<List<String?>>)

    fun write(output: OutputStream) {
        val sheets = buildSheets()
        ZipOutputStream(output, StandardCharsets.UTF_8).use { zip ->
            entry(zip, "[Content_Types].xml", contentTypes(sheets.size))
            entry(zip, "_rels/.rels", rootRelationships())
            entry(zip, "xl/workbook.xml", workbook(sheets))
            entry(zip, "xl/_rels/workbook.xml.rels", workbookRelationships(sheets.size))
            sheets.forEachIndexed { index, sheet ->
                entry(zip, "xl/worksheets/sheet" + (index + 1) + ".xml", worksheet(sheet.rows))
            }
        }
    }

    private fun buildSheets(): List<Sheet> {
        val instructions = listOf(
            listOf("Key", "Value"),
            listOf("TemplateVersion", "1"),
            listOf("WorkbookPurpose", "CHW Tracker Project Import"),
            listOf("Notes", "Fill the Project row. Service levels, Parts, Towers and Floors are project-specific: add or remove rows to match the project. FloorNumber must be non-zero; use negative numbers for basements. UnitType is project-defined free text (for example APARTMENT, TOWNHOUSE, VILLA or STUDIO); UnitCode is the unit name/code.")
        )
        val project = listOf(
            listOf("ProjectCode", "ProjectName", "Description"),
            listOf("", "", "")
        )
        val levels = listOf(
            listOf("ServiceLevelCode", "ServiceLevelName"),
            listOf("GF", "Ground Floor"),
            listOf("P01", "Podium 01"),
            listOf("P02", "Podium 02"),
            listOf("RT", "Roof")
        )
        val zones = mutableListOf(listOf("ServiceLevelCode", "ZoneCode", "ZoneName"))
        // One editable example Part per level. Import validation accepts a different
        // number of Parts for each level; operators add/remove rows to match site data.
        listOf("GF", "P01", "P02", "RT").forEach { level ->
            zones += listOf(level, "Part 01", "Part 01")
        }
        val towers = mutableListOf(listOf("TowerCode", "TowerName"))
        val floors = mutableListOf(listOf("TowerCode", "FloorNumber", "FloorName"))
        (1..6).forEach { number ->
            val towerCode = "T%02d".format(number)
            towers += listOf(towerCode, "Tower " + number)
            (1..13).forEach { floor ->
                floors += listOf(towerCode, floor.toString(), "Floor " + floor)
            }
        }
        return listOf(
            Sheet("Instructions", instructions),
            Sheet("Project", project),
            Sheet("ServiceLevels", levels),
            Sheet("ServiceZones", zones),
            Sheet("Towers", towers),
            Sheet("Floors", floors),
            Sheet("Units", listOf(listOf("TowerCode", "FloorNumber", "UnitCode", "UnitType"))),
            Sheet("UnitFCUs", listOf(listOf("TowerCode", "FloorNumber", "UnitCode", "RoomKey", "RoomName", "FcuLabel"))),
            Sheet("ServiceEquipment", listOf(listOf("EquipmentName", "EquipmentType", "ServiceLevelCode", "ZoneCode", "Description")))
        )
    }

    private fun entry(zip: ZipOutputStream, name: String, value: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun contentTypes(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        for (i in 1..count) append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        append("</Types>")
    }

    private fun rootRelationships() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private fun workbook(sheets: List<Sheet>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
        sheets.forEachIndexed { index, sheet ->
            append("""<sheet name="${xml(sheet.name)}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun workbookRelationships(count: Int) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..count) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("</Relationships>")
    }

    private fun worksheet(rows: List<List<String?>>) = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIndex, values ->
            val rowNumber = rowIndex + 1
            append("""<row r="$rowNumber">""")
            values.forEachIndexed { columnIndex, value ->
                val ref = columnName(columnIndex + 1) + rowNumber
                if (value == null || value.isEmpty()) {
                    append("""<c r="$ref" t="inlineStr"><is><t></t></is></c>""")
                } else if (rowIndex > 0 && rows.firstOrNull()?.getOrNull(columnIndex) == "FloorNumber") {
                    append("""<c r="$ref"><v>${xml(value)}</v></c>""")
                } else {
                    append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun columnName(number: Int): String {
        var value = number
        val result = StringBuilder()
        while (value > 0) {
            val remainder = (value - 1) % 26
            result.insert(0, ('A'.code + remainder).toChar())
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
}
