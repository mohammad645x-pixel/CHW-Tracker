package com.example.chwtracker.data.importing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 35])
class XlsxProjectWorkbookReaderTest {
    @Test
    fun readsWorkbookAndPreservesTextUnitIdentifiers() {
        val draft = XlsxProjectWorkbookReader().read(ByteArrayInputStream(workbook()))
        assertEquals("PRJ-01", draft.projectCode)
        assertEquals("0102", draft.units.single().unitCode)
        assertEquals("APARTMENT", draft.units.single().unitType)
        assertEquals("FreshAir-Service-Part07", draft.serviceEquipment.single().equipmentName)
        assertEquals(1, draft.templateVersion)
    }

    @Test
    fun rejectsFormulaInRequiredIdentifierCell() {
        val error = assertThrows(XlsxImportException::class.java) {
            XlsxProjectWorkbookReader().read(ByteArrayInputStream(workbook(formulaProjectCode = true)))
        }
        assertEquals(true, error.message!!.contains("formulas are not allowed"))
    }

    @Test
    fun rejectsUnsafeZipEntryPath() {
        val bytes = ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                zip.putNextEntry(ZipEntry("../unsafe.xml"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
        }.toByteArray()
        assertThrows(XlsxImportException::class.java) {
            XlsxProjectWorkbookReader().read(ByteArrayInputStream(bytes))
        }
    }

    @Test
    fun rejectsDocumentTypeDeclarations() {
        val error = assertThrows(XlsxImportException::class.java) {
            XlsxProjectWorkbookReader().read(ByteArrayInputStream(workbook(includeDoctype = true)))
        }
        assertEquals(true, error.message!!.contains("document type declarations are not allowed"))
    }

    private fun workbook(formulaProjectCode: Boolean = false, includeDoctype: Boolean = false): ByteArray {
        val sheets = linkedMapOf(
            "Instructions" to listOf(listOf("Key", "Value"), listOf("TemplateVersion", "1"), listOf("WorkbookPurpose", "CHW Tracker Project Import")),
            "Project" to listOf(listOf("ProjectCode", "ProjectName", "Description"), listOf(if (formulaProjectCode) "FORMULA" else "PRJ-01", "Sample Project", "Test import")),
            "ServiceLevels" to listOf(listOf("ServiceLevelCode", "ServiceLevelName"), listOf("GF", "Ground Floor"), listOf("P01", "Podium 01"), listOf("P02", "Podium 02")),
            "ServiceZones" to listOf(listOf("ServiceLevelCode", "ZoneCode", "ZoneName"), listOf("GF", "Part 01", "Part 01")),
            "Towers" to listOf(listOf("TowerCode", "TowerName"), listOf("T01", "Tower 1")),
            "Floors" to listOf(listOf("TowerCode", "FloorNumber", "FloorName"), listOf("T01", "3", "Floor 3")),
            "Units" to listOf(listOf("TowerCode", "FloorNumber", "UnitCode", "UnitType"), listOf("T01", "3", "0102", "APARTMENT")),
            "UnitFCUs" to listOf(listOf("TowerCode", "FloorNumber", "UnitCode", "RoomKey", "RoomName", "FcuLabel"), listOf("T01", "3", "0102", "Living", "Living", "Living FCU")),
            "ServiceEquipment" to listOf(listOf("EquipmentName", "EquipmentType", "ServiceLevelCode", "ZoneCode", "Description"), listOf("FreshAir-Service-Part07", "FAHU", "GF", "Part 01", "Fresh air unit"))
        )
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            val workbookXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?>""")
                if (includeDoctype) append("""<!DOCTYPE workbook [<!ENTITY blocked "blocked">]>""")
                append("""<workbook xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>""")
                sheets.keys.forEachIndexed { i, name ->
                    append("""<sheet name="$name" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
                }
                append("</sheets></workbook>")
            }
            add(zip, "xl/workbook.xml", workbookXml)
            val relsXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8"?><Relationships>""")
                sheets.keys.forEachIndexed { i, _ ->
                    append("""<Relationship Id="rId${i + 1}" Target="worksheets/sheet${i + 1}.xml"/>""")
                }
                append("</Relationships>")
            }
            add(zip, "xl/_rels/workbook.xml.rels", relsXml)
            sheets.values.forEachIndexed { i, rows ->
                add(zip, "xl/worksheets/sheet${i + 1}.xml", sheetXml(rows, formulaProjectCode && i == 1))
            }
        }
        return output.toByteArray()
    }

    private fun sheetXml(rows: List<List<String>>, formulaProjectCode: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?><worksheet><sheetData>""")
        rows.forEachIndexed { rowIndex, row ->
            append("""<row r="${rowIndex + 1}">""")
            row.forEachIndexed { colIndex, value ->
                val ref = columnName(colIndex) + (rowIndex + 1)
                if (formulaProjectCode && rowIndex == 1 && colIndex == 0) {
                    append("""<c r="$ref"><f>1+1</f><v>2</v></c>""")
                } else {
                    append("""<c r="$ref" t="inlineStr"><is><t>${escape(value)}</t></is></c>""")
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    private fun add(zip: ZipOutputStream, name: String, value: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(value.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        val result = StringBuilder()
        while (n > 0) {
            val remainder = (n - 1) % 26
            result.insert(0, ('A'.code + remainder).toChar())
            n = (n - 1) / 26
        }
        return result.toString()
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
