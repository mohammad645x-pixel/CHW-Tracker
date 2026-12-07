package com.example.chwtracker.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.chwtracker.data.local.ChwAppDatabase
import com.example.chwtracker.data.local.entity.*
import com.example.chwtracker.data.repository.AttendanceRepository
import com.example.chwtracker.data.repository.ActivityLogRepository
import com.example.chwtracker.data.repository.DashboardRepository
import com.example.chwtracker.data.repository.PeopleRepository
import com.example.chwtracker.data.repository.ProjectRepository
import com.example.chwtracker.data.repository.StructureRepository
import com.example.chwtracker.data.repository.WorkStageRepository
import com.example.chwtracker.report.DailyPdfReportGenerator
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Project workspace state. Every project-dependent stream is rebound when the
 * selected project changes, so stale rows from the previous project are cleared.
 */
class ProjectWorkspaceViewModel(database: ChwAppDatabase, context: Context) : ViewModel() {
    private val appContext = context.applicationContext
    private val projects = ProjectRepository(database)
    private val structure = StructureRepository(database)
    private val people = PeopleRepository(database)
    private val attendanceRepository = AttendanceRepository(database)
    private val work = WorkStageRepository(database)
    private val dashboardRepository = DashboardRepository(projects, structure, people, work, ActivityLogRepository(database))

    private val _projects = MutableStateFlow<List<ProjectEntity>>(emptyList())
    val projectList: StateFlow<List<ProjectEntity>> = _projects.asStateFlow()

    private val _selectedProjectId = MutableStateFlow<Long?>(null)
    val selectedProjectId: StateFlow<Long?> = _selectedProjectId.asStateFlow()

    private val _serviceLevels = MutableStateFlow<List<ServiceLevelEntity>>(emptyList())
    val serviceLevels: StateFlow<List<ServiceLevelEntity>> = _serviceLevels.asStateFlow()
    private val _serviceZones = MutableStateFlow<List<ServiceZoneEntity>>(emptyList())
    val serviceZones: StateFlow<List<ServiceZoneEntity>> = _serviceZones.asStateFlow()
    private val _towers = MutableStateFlow<List<TowerEntity>>(emptyList())
    val towers: StateFlow<List<TowerEntity>> = _towers.asStateFlow()
    private val _floors = MutableStateFlow<List<FloorEntity>>(emptyList())
    val floors: StateFlow<List<FloorEntity>> = _floors.asStateFlow()
    private val _units = MutableStateFlow<List<UnitEntity>>(emptyList())
    val units: StateFlow<List<UnitEntity>> = _units.asStateFlow()
    private val _rooms = MutableStateFlow<List<RoomEntity>>(emptyList())
    val rooms: StateFlow<List<RoomEntity>> = _rooms.asStateFlow()
    private val _fcus = MutableStateFlow<List<UnitFcuEntity>>(emptyList())
    val fcus: StateFlow<List<UnitFcuEntity>> = _fcus.asStateFlow()
    private val _serviceEquipment = MutableStateFlow<List<ServiceEquipmentEntity>>(emptyList())
    val serviceEquipment: StateFlow<List<ServiceEquipmentEntity>> = _serviceEquipment.asStateFlow()
    private val _teams = MutableStateFlow<List<TeamEntity>>(emptyList())
    val teams: StateFlow<List<TeamEntity>> = _teams.asStateFlow()
    private val _workers = MutableStateFlow<List<WorkerEntity>>(emptyList())
    val workers: StateFlow<List<WorkerEntity>> = _workers.asStateFlow()
    private val _assignments = MutableStateFlow<List<WorkerAssignmentEntity>>(emptyList())
    val assignments: StateFlow<List<WorkerAssignmentEntity>> = _assignments.asStateFlow()
    private val _attendance = MutableStateFlow<List<WorkerAttendanceEntity>>(emptyList())
    val attendance: StateFlow<List<WorkerAttendanceEntity>> = _attendance.asStateFlow()
    private val _workStages = MutableStateFlow<List<WorkStageEntity>>(emptyList())
    val workStages: StateFlow<List<WorkStageEntity>> = _workStages.asStateFlow()
    private val _dashboard = MutableStateFlow(DashboardSnapshot.empty(0L))
    val dashboard: StateFlow<DashboardSnapshot> = _dashboard.asStateFlow()
    private val _reportFilePath = MutableStateFlow<String?>(null)
    val reportFilePath: StateFlow<String?> = _reportFilePath.asStateFlow()
    private val _isGeneratingReport = MutableStateFlow(false)
    val isGeneratingReport: StateFlow<Boolean> = _isGeneratingReport.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val observers = mutableListOf<Job>()

    init {
        viewModelScope.launch { projects.observeProjects().collect { _projects.value = it } }
    }

    fun selectProject(projectId: Long?) {
        observers.forEach { it.cancel() }
        observers.clear()
        _selectedProjectId.value = projectId
        clearProjectData()
        _dashboard.value = DashboardSnapshot.empty(projectId ?: 0L)
        _reportFilePath.value = null
        if (projectId == null || projectId <= 0L) return

        observers += viewModelScope.launch {
            dashboardRepository.observeDashboard(projectId).collect { snapshot ->
                _dashboard.value = snapshot
            }
        }
        observers += viewModelScope.launch { structure.observeServiceLevels(projectId).collect { _serviceLevels.value = it } }
        observers += viewModelScope.launch { structure.observeServiceZones(projectId).collect { _serviceZones.value = it } }
        observers += viewModelScope.launch { structure.observeTowers(projectId).collect { _towers.value = it } }
        observers += viewModelScope.launch { structure.observeFloors(projectId).collect { _floors.value = it } }
        observers += viewModelScope.launch { structure.observeUnits(projectId).collect { _units.value = it } }
        observers += viewModelScope.launch { structure.observeRooms(projectId).collect { _rooms.value = it } }
        observers += viewModelScope.launch { structure.observeUnitFcus(projectId).collect { _fcus.value = it } }
        observers += viewModelScope.launch { structure.observeServiceEquipment(projectId).collect { _serviceEquipment.value = it } }
        observers += viewModelScope.launch { people.observeTeams(projectId).collect { _teams.value = it } }
        observers += viewModelScope.launch { people.observeWorkers(projectId).collect { _workers.value = it } }
        observers += viewModelScope.launch { people.observeAssignments(projectId).collect { _assignments.value = it } }
        val attendanceDate = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        observers += viewModelScope.launch { attendanceRepository.observe(projectId, attendanceDate).collect { _attendance.value = it } }
        observers += viewModelScope.launch { work.observeStages(projectId).collect { _workStages.value = it } }
    }

    private fun clearProjectData() {
        _serviceLevels.value = emptyList()
        _serviceZones.value = emptyList()
        _towers.value = emptyList()
        _floors.value = emptyList()
        _units.value = emptyList()
        _rooms.value = emptyList()
        _fcus.value = emptyList()
        _serviceEquipment.value = emptyList()
        _teams.value = emptyList()
        _workers.value = emptyList()
        _assignments.value = emptyList()
        _attendance.value = emptyList()
        _workStages.value = emptyList()
    }

    private fun mutate(block: suspend (Long) -> Unit) {
        val id = _selectedProjectId.value ?: run {
            _error.value = "Select a project first"
            return
        }
        viewModelScope.launch {
            runCatching { block(id) }
                .onFailure { _error.value = it.message ?: "Operation failed" }
                .onSuccess { _error.value = null }
        }
    }

    fun createProject(code: String, name: String, category: String = "RESIDENTIAL") {
        viewModelScope.launch {
            runCatching {
                require(code.isNotBlank() && name.isNotBlank()) { "Project code and name are required" }
                require(category.trim().uppercase() in setOf("RESIDENTIAL", "SERVICE")) {
                    "Project category must be RESIDENTIAL or SERVICE"
                }
                projects.create(
                    ProjectEntity(
                        projectCode = code.trim(), projectName = name.trim(), projectCategory = category.trim().uppercase(),
                        createdAtMillis = System.currentTimeMillis(),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            }.onSuccess { selectProject(it); _error.value = null }
                .onFailure { _error.value = it.message ?: "Could not create project" }
        }
    }

    fun updateProject(project: ProjectEntity) = mutate { id ->
        require(project.id == id) { "Project ID mismatch" }
        require(project.projectCategory in setOf("RESIDENTIAL", "SERVICE")) {
            "Project category must be RESIDENTIAL or SERVICE"
        }
        projects.update(id, project.copy(projectCode = project.projectCode.trim(), projectName = project.projectName.trim(),
            projectCategory = project.projectCategory.trim().uppercase(), updatedAtMillis = System.currentTimeMillis()))
    }

    fun addServiceLevel(code: String, name: String, sortOrder: Int = 0) = mutate { id ->
        structure.addServiceLevel(id, ServiceLevelEntity(projectId = id, levelCode = code.trim(),
            levelName = name.trim(), sortOrder = sortOrder))
    }
    fun addServiceZone(levelId: Long, code: String, name: String = "") = mutate { id ->
        structure.addServiceZone(id, ServiceZoneEntity(projectId = id, serviceLevelId = levelId,
            zoneCode = code.trim(), zoneName = name.trim()))
    }
    fun addTower(code: String, name: String = "") = mutate { id ->
        structure.addTower(id, TowerEntity(projectId = id, towerCode = code.trim(), towerName = name.trim()))
    }
    fun addFloor(towerId: Long, code: String, name: String = "") = mutate { id ->
        structure.addFloor(id, FloorEntity(projectId = id, towerId = towerId,
            floorCode = code.trim(), floorName = name.trim()))
    }
    fun addUnit(floorId: Long, code: String, type: String) = mutate { id ->
        structure.addUnit(id, UnitEntity(projectId = id, floorId = floorId,
            unitCode = code.trim(), unitType = type.trim()))
    }
    fun addRoom(unitId: Long, code: String, name: String) = mutate { id ->
        structure.addRoom(id, RoomEntity(projectId = id, unitId = unitId,
            roomCode = code.trim(), roomName = name.trim()))
    }
    fun addFcu(unitId: Long, roomId: Long?, code: String, model: String = "") = mutate { id ->
        structure.addUnitFcu(id, UnitFcuEntity(projectId = id, unitId = unitId, roomId = roomId,
            fcuCode = code.trim(), fcuModel = model.trim()))
    }
    fun addServiceEquipment(zoneId: Long, code: String, type: String, description: String = "") = mutate { id ->
        structure.addServiceEquipment(id, ServiceEquipmentEntity(projectId = id, serviceZoneId = zoneId,
            equipmentCode = code.trim(), equipmentType = type.trim(), description = description.trim()))
    }


    fun createWorkStage(targetType: String, targetId: Long, targetCode: String, stageCode: String, stageTitle: String, stageOrder: Int) = mutate { id ->
        val active = _projects.value.firstOrNull { it.id == id }
            ?: throw IllegalStateException("Selected project is no longer available")
        work.createStage(WorkStageEntity(
            projectId = id, workCategory = active.projectCategory, targetType = targetType,
            targetId = targetId, targetCode = targetCode, stageOrder = stageOrder,
            stageCode = stageCode.trim().uppercase(), stageTitle = stageTitle.trim(),
            updatedAtMillis = System.currentTimeMillis()
        ))
    }

    fun transitionWorkStage(stageId: Long, newStatus: String) = mutate { id ->
        work.transitionStage(id, stageId, newStatus)
    }
    fun reopenWorkStage(stageId: Long) = mutate { id -> work.reopenCompletedStage(id, stageId, System.currentTimeMillis()) }
    fun submitWorkStage(stageId: Long) = mutate { id -> work.submitToConsultant(id, stageId, System.currentTimeMillis()) }
    fun approvePipeScope(stageId: Long) = mutate { id -> work.approvePipeScope(id, stageId, System.currentTimeMillis()) }

    fun addTeam(name: String, foreman: String = "", specialty: String = "") = mutate { id ->
        people.addTeam(id, TeamEntity(projectId = id, teamName = name.trim(),
            foremanName = foreman.trim(), specialty = specialty.trim()))
    }
    fun addWorker(name: String, role: String, teamId: Long? = null, code: String = "", phone: String = "") = mutate { id ->
        people.addWorker(id, WorkerEntity(projectId = id, teamId = teamId, workerCode = code.trim(),
            fullName = name.trim(), tradeRole = role.trim(), phone = phone.trim(),
            createdAtMillis = System.currentTimeMillis()))
    }
    fun addWorkersBulk(names: List<String>, role: String, teamId: Long? = null) = mutate { id ->
        people.addWorkersBulk(id, names, role, teamId, System.currentTimeMillis())
    }

    fun setAttendanceStatus(workerId: Long, status: String) = mutate { id ->
        attendanceRepository.setStatus(id, workerId, LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE), status)
    }

    fun markAllPresent() = mutate { id ->
        attendanceRepository.markAllPresent(id, LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))
    }

    fun assignWorkersBulk(workerIds: List<Long>, category: String, location: String, stageId: Long, stageTitle: String) = mutate { id ->
        people.assignWorkersBulk(id, workerIds, null, category, location, stageId, stageTitle,
            LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))
    }

    fun reassignWorker(workerId: Long, category: String, location: String, stageId: Long?, stageTitle: String = "") = mutate { id ->
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        people.reassignWorker(id, workerId, WorkerAssignmentEntity(
            projectId = id, workerId = workerId, workCategory = category, locationCode = location,
            workStageId = stageId, stageTitle = stageTitle, assignedDateCode = today,
            createdAtMillis = System.currentTimeMillis()
        ))
    }

    fun copyYesterdayAssignments() = mutate { id ->
        val today = LocalDate.now()
        people.copyYesterdayAssignments(id, today.minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE),
            today.format(DateTimeFormatter.ISO_LOCAL_DATE))
    }

    fun assignWorker(
        workerId: Long, teamId: Long?, category: String, location: String,
        stageId: Long?, stageTitle: String = "", dateCode: String
    ) = mutate { id ->
        people.assignWorker(id, WorkerAssignmentEntity(projectId = id, workerId = workerId,
            teamId = teamId, workCategory = category, locationCode = location.trim(),
            workStageId = stageId, stageTitle = stageTitle, assignedDateCode = dateCode,
            createdAtMillis = System.currentTimeMillis()))
    }

    fun deleteSelectedProject() {
        val id = _selectedProjectId.value ?: return
        viewModelScope.launch {
            runCatching { projects.delete(id) }
                .onSuccess { selectProject(null); _error.value = null }
                .onFailure { _error.value = it.message ?: "Could not delete project" }
        }
    }

    fun updateServiceLevel(item: ServiceLevelEntity) = mutate { id -> structure.updateServiceLevel(id, item) }
    fun updateServiceZone(item: ServiceZoneEntity) = mutate { id -> structure.updateServiceZone(id, item) }
    fun updateTower(item: TowerEntity) = mutate { id -> structure.updateTower(id, item) }
    fun updateFloor(item: FloorEntity) = mutate { id -> structure.updateFloor(id, item) }
    fun updateUnit(item: UnitEntity) = mutate { id -> structure.updateUnit(id, item) }
    fun updateRoom(item: RoomEntity) = mutate { id -> structure.updateRoom(id, item) }
    fun updateFcu(item: UnitFcuEntity) = mutate { id -> structure.updateUnitFcu(id, item) }
    fun updateServiceEquipment(item: ServiceEquipmentEntity) = mutate { id -> structure.updateServiceEquipment(id, item) }
    fun updateTeam(item: TeamEntity) = mutate { id -> people.updateTeam(id, item) }
    fun updateWorker(item: WorkerEntity) = mutate { id -> people.updateWorker(id, item) }
    fun updateAssignment(item: WorkerAssignmentEntity) = mutate { id -> people.updateAssignment(id, item) }

    fun deleteTeam(id: Long) = mutate { projectId -> people.deleteTeam(projectId, id) }
    fun deleteWorker(id: Long) = mutate { projectId -> people.deleteWorker(projectId, id) }
    fun deleteAssignment(id: Long) = mutate { projectId -> people.deleteAssignment(projectId, id) }

    fun deleteServiceLevel(id: Long) = mutate { projectId -> structure.deleteServiceLevel(projectId, id) }
    fun deleteServiceZone(id: Long) = mutate { projectId -> structure.deleteServiceZone(projectId, id) }
    fun deleteTower(id: Long) = mutate { projectId -> structure.deleteTower(projectId, id) }
    fun deleteFloor(id: Long) = mutate { projectId -> structure.deleteFloor(projectId, id) }
    fun deleteUnit(id: Long) = mutate { projectId -> structure.deleteUnit(projectId, id) }
    fun deleteRoom(id: Long) = mutate { projectId -> structure.deleteRoom(projectId, id) }
    fun deleteFcu(id: Long) = mutate { projectId -> structure.deleteUnitFcu(projectId, id) }
    fun deleteServiceEquipment(id: Long) = mutate { projectId -> structure.deleteServiceEquipment(projectId, id) }

    fun generateDailyReport() {
        val projectId = _selectedProjectId.value
        if (projectId == null || projectId <= 0L) {
            _error.value = "Select a project before generating a report"
            return
        }
        if (_isGeneratingReport.value) return
        viewModelScope.launch {
            _isGeneratingReport.value = true
            try {
                val file = withContext(Dispatchers.IO) {
                    val today = LocalDate.now()
                    val zone = ZoneId.systemDefault()
                    val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
                    val nextStart = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val generatedAt = System.currentTimeMillis()
                    val reportDate = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
                    val data = dashboardRepository.loadDailyReport(
                        projectId, start, nextStart, reportDate, generatedAt
                    )
                    DailyPdfReportGenerator.generate(data, File(appContext.filesDir, "reports"))
                }
                if (_selectedProjectId.value == projectId) {
                    _reportFilePath.value = file.absolutePath
                    _error.value = null
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                _error.value = failure.message ?: "Could not generate the daily PDF report"
            } finally {
                _isGeneratingReport.value = false
            }
        }
    }

    fun dismissError() { _error.value = null }

    override fun onCleared() {
        observers.forEach { it.cancel() }
        observers.clear()
        super.onCleared()
    }
}
