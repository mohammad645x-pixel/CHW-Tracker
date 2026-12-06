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
        insertServiceEquipment(projectId, approved = false)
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
    fun valvePackageSubmissionRequiresRecordedPipeScopeApproval() = runBlocking {
        val projectId = createProject("VALVE")
        insertServiceEquipment(projectId, approved = false)

        val pipeScope = stage(
            projectId = projectId,
            stageCode = "PIPE_SCOPE",
            status = "COMPLETED"
        ).copy(consultantStatus = "SUBMITTED")
        val valvePackage = stage(
            projectId = projectId,
            stageCode = "VALVE_PACKAGE_INSTALLATION"
        )
        database.workStageDao().insertStages(listOf(pipeScope, valvePackage))

        val savedStages = database.workStageDao().observeStagesByProject(projectId).first()
        val pipeScopeId = savedStages.single { it.stageCode == "PIPE_SCOPE" }.id
        val valveStageId = savedStages.single {
            it.stageCode == "VALVE_PACKAGE_INSTALLATION"
        }.id

        var rejected = false
        try {
            repository.submitToConsultant(projectId, valveStageId, 2_000L)
        } catch (_: IllegalStateException) {
            rejected = true
        }

        assertTrue(rejected)
        assertEquals(
            "NOT_SUBMITTED",
            database.workStageDao().getStage(projectId, valveStageId)?.consultantStatus
        )
        assertTrue(database.activityLogDao().observeAllLogs(projectId).first().isEmpty())

        repository.approvePipeScope(projectId, pipeScopeId, 2_500L)
        assertEquals(
            "APPROVED",
            database.workStageDao().getStage(projectId, pipeScopeId)?.consultantStatus
        )
        assertTrue(
            database.structureDao().isEquipmentPipeScopeApproved(projectId, 31L) == true
        )

        repository.submitToConsultant(projectId, valveStageId, 3_000L)
        assertEquals(
            "SUBMITTED",
            database.workStageDao().getStage(projectId, valveStageId)?.consultantStatus
        )
        val logs = database.activityLogDao().observeAllLogs(projectId).first()
        assertEquals(2, logs.size)
        assertTrue(logs.any { it.actionType == "CONSULTANT_APPROVE" })
        assertTrue(logs.any { it.actionType == "CONSULTANT_SUBMIT" })
    }

    @Test
    fun reopenAndActivityLogRollbackTogetherWhenLogInsertFails() = runBlocking {
        val projectId = createProject("ATOMIC")
        insertServiceEquipment(projectId, approved = false)
        database.workStageDao().insertStages(
            listOf(stage(projectId, status = "COMPLETED"))
        )
        val stageId = database.workStageDao()
            .observeStagesByProject(projectId).first().single().id

        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_activity_log BEFORE INSERT ON activity_logs " +
                "BEGIN SELECT RAISE(ABORT, 'forced activity log failure'); END"
        )

        var failed = false
        try {
            repository.reopenCompletedStage(projectId, stageId, 4_000L)
        } catch (_: Exception) {
            failed = true
        }

        assertTrue(failed)
        val persisted = database.workStageDao().getStage(projectId, stageId)
        assertEquals("COMPLETED", persisted?.workStatus)
        assertEquals(900L, persisted?.completedAtMillis)
        assertTrue(database.activityLogDao().observeAllLogs(projectId).first().isEmpty())
    }
}
