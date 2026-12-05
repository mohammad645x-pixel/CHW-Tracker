package com.example.chwtracker.data

import androidx.room.Room
import android.content.Context
import com.example.chwtracker.data.importing.FloorRow
import com.example.chwtracker.data.importing.ImportedEquipmentType
import com.example.chwtracker.data.importing.ProjectImportDraft
import com.example.chwtracker.data.importing.ServiceEquipmentRow
import com.example.chwtracker.data.importing.ServiceLevelRow
import com.example.chwtracker.data.importing.ServiceZoneRow
import com.example.chwtracker.data.importing.TowerRow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Regression coverage for restoring an archived service-equipment identity
 * when that same equipment is reintroduced by an existing-project workbook.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArchivedServiceEquipmentRestoreTest {
    private lateinit var database: ChwAppDatabase

    @Before
    fun createDatabase() {
        val context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, ChwAppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun workbookUpdateRestoresArchivedEquipmentWithoutReplacingItsIdentityOrHistory() = runBlocking {
        val dao = database.chwDao()
        val originalDraft = projectDraft()
        val projectId = dao.importNewProject(originalDraft, importedAt = 1_000L)

        val original = dao.getServiceEquipment(projectId).single()
        assertEquals("FCU-Service-Part01", original.equipmentName)
        assertNull(original.archivedAt)

        // Retain a real work-item/stage record that references the equipment identity.
        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO work_items(locationId, workType, scopeKey, createdAt, serviceEquipmentId)
            VALUES (?, 'FCU', 'SERVICE-FCU-01', ?, ?)
            """.trimIndent(),
            arrayOf(original.zoneLocationId, 1_100L, original.id)
        )
        database.openHelper.writableDatabase.execSQL(
            """
            INSERT INTO work_stage_executions(workItemId, stageKey, status, updatedAt)
            VALUES (1, 'INSTALLATION', 'COMPLETED', 1_200)
            """.trimIndent()
        )

        // Simulate the existing equipment being archived before the workbook is updated.
        database.openHelper.writableDatabase.execSQL(
            "UPDATE service_equipment SET archivedAt = ? WHERE id = ?",
            arrayOf(1_300L, original.id)
        )
        assertTrue(dao.getServiceEquipment(projectId).isEmpty())

        val preview = dao.previewExistingProjectUpdate(projectDraft())
        assertEquals(0, preview.newServiceEquipment)
        assertTrue(preview.equipmentMoves.isEmpty())

        val updatedProjectId = dao.updateExistingProjectFromWorkbook(
            draft = projectDraft(),
            updatedAt = 1_400L,
            confirmedEquipmentMoves = emptyList()
        )

        assertEquals(projectId, updatedProjectId)
        val restored = dao.getServiceEquipment(projectId).single()
        assertEquals(original.id, restored.id)
        assertEquals(original.createdAt, restored.createdAt)
        assertEquals(original.normalizedName, restored.normalizedName)
        assertNull(restored.archivedAt)
        assertNotNull(dao.getServiceEquipmentById(original.id))

        database.openHelper.writableDatabase.query(
            """
            SELECT wi.serviceEquipmentId, ws.status
            FROM work_items wi
            INNER JOIN work_stage_executions ws ON ws.workItemId = wi.id
            WHERE wi.id = 1
            """.trimIndent()
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(original.id, cursor.getLong(0))
            assertEquals("COMPLETED", cursor.getString(1))
            assertFalse(cursor.moveToNext())
        }
    }

    private fun projectDraft() = ProjectImportDraft(
        templateVersion = 1,
        projectCode = "RESTORE-TEST",
        projectName = "Equipment Restore Test",
        serviceLevels = listOf(
            ServiceLevelRow("GF", "Ground Floor", 2),
            ServiceLevelRow("P01", "Podium 01", 3),
            ServiceLevelRow("P02", "Podium 02", 4)
        ),
        serviceZones = listOf("GF", "P01", "P02").flatMapIndexed { levelIndex, levelCode ->
            (1..15).map { part ->
                ServiceZoneRow(
                    serviceLevelCode = levelCode,
                    zoneCode = "Part %02d".format(part),
                    name = "Part %02d".format(part),
                    excelRow = 2 + levelIndex * 15 + part
                )
            }
        },
        towers = (1..6).map { tower ->
            TowerRow("T%02d".format(tower), "Tower %02d".format(tower), 2 + tower)
        },
        floors = (1..6).flatMap { tower ->
            (1..13).map { floor ->
                FloorRow("T%02d".format(tower), floor, "Floor %02d".format(floor), 2 + tower * 13 + floor)
            }
        },
        units = emptyList(),
        unitFcus = emptyList(),
        serviceEquipment = listOf(
            ServiceEquipmentRow(
                equipmentName = "FCU-Service-Part01",
                equipmentType = ImportedEquipmentType.FCU,
                serviceLevelCode = "GF",
                zoneCode = "Part 01",
                description = "Regression fixture",
                excelRow = 2
            )
        )
    )
}
