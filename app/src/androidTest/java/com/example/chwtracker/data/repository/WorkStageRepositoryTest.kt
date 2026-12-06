package com.example.chwtracker.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.ProjectEntity
import com.example.chwtracker.data.local.entity.WorkStageEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkStageRepositoryTest {
    private lateinit var database: ChwAppDatabase
    private lateinit var repository: WorkStageRepository

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            ChwAppDatabase::class.java
        ).allowMainThreadQueries().build()
        repository = WorkStageRepository(database)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private suspend fun createProject(code: String): Long =
        database.projectDao().insertProject(
            ProjectEntity(
                projectCode = code,
                projectName = "Project $code",
                createdAtMillis = 1L,
                updatedAtMillis = 1L
            )
        )

    private fun stage(
        projectId: Long,
        stageCode: String = "FCU_INSTALLATION",
        status: String = "IN_PROGRESS",
        targetType: String = "SERVICE_EQUIPMENT",
        targetId: Long = 31L
    ) = WorkStageEntity(
        projectId = projectId,
        workCategory = "SERVICE",
        targetType = targetType,
        targetId = targetId,
        targetCode = "GF-PART-01",
        stageOrder = 1,
        stageCode = stageCode,
        stageTitle = stageCode,
        workStatus = status,
        completedAtMillis = if (status == "COMPLETED") 900L else null,
        updatedAtMillis = 1L
    )

    private suspend fun insertServiceEquipment(projectId: Long, approved: Boolean) {
        val sql = database.openHelper.writableDatabase
        sql.execSQL(
            "INSERT INTO service_levels (id, projectId, levelCode, levelName, sortOrder) VALUES (11, ?, 'GF', 'Ground Floor', 0)",
            arrayOf(projectId)
        )
        sql.execSQL(
            "INSERT INTO service_zones (id, projectId, serviceLevelId, zoneCode, zoneName, description) VALUES (21, ?, 11, 'GF-01', '', '')",
            arrayOf(projectId)
        )
        sql.execSQL(
            "INSERT INTO service_equipment (id, projectId, serviceZoneId, equipmentCode, equipmentType, description, pipeScopeApproved) VALUES (31, ?, 21, 'VP-01', 'VALVE_STATION', '', ?)",
            arrayOf(projectId, if (approved) 1 else 0)
        )
    }

    @Test
    fun projectQueriesNeverReturnAnotherProjectsStages() = runBlocking {
        val projectA = createProject("A")
        val projectB = createProject("B")
        database.workStageDao().insertStages(
            listOf(stage(projectA), stage(projectB, targetId = 32L))
        )

        val projectAStages = database.workStageDao()
            .observeStagesByProject(projectA).first()

        assertEquals(1, projectAStages.size)
        assertTrue(projectAStages.all { it.projectId == projectA })
        assertFalse(projectAStages.any { it.projectId == projectB })
    }

    @Test
    fun reopenPersistsStageAndActivityLogTogether() = runBlocking {
        val projectId = createProject("REOPEN")
        val completedStage = stage(projectId, status = "COMPLETED")
        database.workStageDao().insertStages(listOf(completedStage))
        val stageId = database.workStageDao()
            .observeStagesByProject(projectId).first().single().id

        repository.reopenCompletedStage(projectId, stageId, 1_000L)

        val persisted = database.workStageDao().getStage(projectId, stageId)
        val logs = database.activityLogDao().observeAllLogs(projectId).first()

        assertEquals("IN_PROGRESS", persisted?.workStatus)
        assertNull(persisted?.completedAtMillis)
        assertEquals(1, logs.size)
        assertEquals("STAGE_REOPEN", logs.single().actionType)
        assertEquals(stageId, logs.single().affectedEntityId)
    }

    @Test
    fun valvePackageSubmissionIsBlockedUntilPipeScopeApproved() = runBlocking {
        val projectId = createProject("VALVE")
        insertServiceEquipment(projectId, approved = false)
        database.workStageDao().insertStages(
            listOf(
                stage(
                    projectId = projectId,
                    stageCode = "VALVE_PACKAGE_INSTALLATION",
                    targetType = "SERVICE_EQUIPMENT"
                )
            )
        )
        val stageId = database.workStageDao()
            .observeStagesByProject(projectId).first().single().id

        var rejected = false
        try {
            repository.submitToConsultant(projectId, stageId, 2_000L)
        } catch (_: IllegalStateException) {
            rejected = true
        }

        assertTrue(rejected)
        assertEquals(
            "NOT_SUBMITTED",
            database.workStageDao().getStage(projectId, stageId)?.consultantStatus
        )
        assertTrue(database.activityLogDao().observeAllLogs(projectId).first().isEmpty())

        database.structureDao().setEquipmentPipeScopeApproved(
            projectId = projectId,
            equipmentId = 31L,
            approved = true
        )
        repository.submitToConsultant(projectId, stageId, 3_000L)

        assertEquals(
            "SUBMITTED",
            database.workStageDao().getStage(projectId, stageId)?.consultantStatus
        )
        val logs = database.activityLogDao().observeAllLogs(projectId).first()
        assertEquals(1, logs.size)
        assertEquals("CONSULTANT_SUBMIT", logs.single().actionType)
    }
}
