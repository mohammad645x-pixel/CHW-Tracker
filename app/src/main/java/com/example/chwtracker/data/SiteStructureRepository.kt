package com.example.chwtracker.data

/**
 * Creates and reads the confirmed project hierarchy.
 *
 * Unit identifiers are intentionally not generated here: the operator enters
 * the actual drawing identifiers for each floor.
 */
class SiteStructureRepository(
    private val dao: ChwDao
) {
    suspend fun createProject(projectName: String, createdAt: Long): Long {
        val normalizedName = projectName.trim()
        require(normalizedName.isNotEmpty()) { "Project name cannot be blank" }
        require(createdAt >= 0) { "Creation time cannot be negative" }
        return dao.createProjectStructure(normalizedName, createdAt)
    }

    suspend fun getProjectByName(projectName: String): ProjectEntity? {
        val normalizedName = projectName.trim()
        require(normalizedName.isNotEmpty()) { "Project name cannot be blank" }
        return dao.getActiveProjectByName(normalizedName)
    }

    suspend fun getAreas(projectId: Long): List<SiteAreaEntity> {
        require(projectId > 0) { "A valid project is required" }
        return dao.getSiteAreas(projectId)
    }

    suspend fun getAreaRoots(siteAreaId: Long): List<LocationEntity> {
        require(siteAreaId > 0) { "A valid site area is required" }
        return dao.getAreaRoots(siteAreaId)
    }

    suspend fun getChildren(parentLocationId: Long): List<LocationEntity> {
        require(parentLocationId > 0) { "A valid parent location is required" }
        return dao.getLocationChildren(parentLocationId)
    }

    suspend fun addUnit(
        floorId: Long,
        unitType: UnitType,
        drawingUnitCode: String,
        createdAt: Long
    ): Long {
        require(floorId > 0) { "A valid floor is required" }
        require(drawingUnitCode.isNotBlank()) { "Enter the unit identifier exactly as shown on the drawing" }
        return dao.createUnitLocation(floorId, unitType, drawingUnitCode, createdAt)
    }

    suspend fun getLocation(locationId: Long): LocationEntity? {
        require(locationId > 0) { "A valid location is required" }
        return dao.getLocation(locationId)
    }
}
