package com.example.chwtracker.data.importing

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 35])
class XlsxProjectWorkbookTemplateWriterTest {
    @Test
    fun generatedTemplateCanBeReadAndFilledWithoutInventingProjectData() {
        val output = ByteArrayOutputStream()
        XlsxProjectWorkbookTemplateWriter().write(output)

        val draft = XlsxProjectWorkbookReader().read(ByteArrayInputStream(output.toByteArray()))
        assertEquals(1, draft.templateVersion)
        assertEquals("", draft.projectCode)
        assertEquals("", draft.projectName)
        assertEquals(3, draft.serviceLevels.size)
        assertEquals(45, draft.serviceZones.size)
        assertEquals(6, draft.towers.size)
        assertEquals(78, draft.floors.size)
        assertTrue(draft.units.isEmpty())
        assertTrue(draft.unitFcus.isEmpty())
        assertTrue(draft.serviceEquipment.isEmpty())
        assertFalse(ProjectImportValidator().validate(draft).isValid)

        val completed = draft.copy(projectCode = "TOWER-A-001", projectName = "Tower A Project")
        assertTrue(ProjectImportValidator().validate(completed).isValid)
    }
}
