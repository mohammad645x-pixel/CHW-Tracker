# Recovered Room schema

Source: SQL literals embedded in the supplied compiled APK. This is stronger evidence than class names alone. Column order and SQLite types below are taken from the CREATE TABLE statements found in DEX bytecode.

## Tables

### chw_units
- id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
- layerType TEXT NOT NULL
- trackType TEXT NOT NULL
- building TEXT nullable
- levelType TEXT NOT NULL
- levelCode TEXT NOT NULL
- partCode TEXT nullable
- unitNumber TEXT nullable
- roomName TEXT nullable
- thFloorLevel TEXT nullable
- unitType TEXT nullable
- combinedAptCode TEXT nullable
- fcuUnit TEXT nullable
- elementCode TEXT nullable
- fullCode TEXT NOT NULL
- step1Status through step7Status TEXT NOT NULL
- workStatus TEXT NOT NULL
- assignedForemanOrCrew TEXT NOT NULL
- workStartedAtMillis INTEGER nullable
- targetDurationDays INTEGER NOT NULL
- workCompletedAtMillis INTEGER nullable
- consultantStatus TEXT NOT NULL
- consultantUpdatedAtMillis INTEGER nullable
- note TEXT NOT NULL
- photoUri TEXT nullable
- createdAtMillis INTEGER NOT NULL
- updatedAtMillis INTEGER NOT NULL

Indexes:
- (building, consultantStatus)
- (building, workStatus)
- (layerType, levelCode)
- (trackType)

### chw_checklist_items
- id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
- unitId INTEGER NOT NULL
- sortOrder INTEGER NOT NULL
- titleAr TEXT NOT NULL
- isChecked INTEGER NOT NULL
- Foreign key unitId -> chw_units.id, ON DELETE CASCADE
- Index: (unitId)

### daily_attendance
- id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
- dateCode TEXT NOT NULL
- workerId INTEGER NOT NULL
- attendanceStatus TEXT NOT NULL
- leadTechnicianId INTEGER nullable
- assignedLayer TEXT nullable
- assignedBuilding TEXT nullable
- assignedLevelCode TEXT nullable
- assignedPartCode TEXT nullable
- assignedUnitNumber TEXT nullable
- assignedRoomName TEXT nullable
- assignedThLevel TEXT nullable
- assignedTrackType TEXT nullable
- assignedLocationCode TEXT nullable
- note TEXT NOT NULL
- updatedAtMillis INTEGER NOT NULL
- Foreign key workerId -> workers.id, ON DELETE CASCADE
- Indexes: (dateCode, attendanceStatus), (leadTechnicianId)

### floor_apt_counts
- building TEXT NOT NULL
- floorCode TEXT NOT NULL
- floorNumber INTEGER NOT NULL
- totalApartments INTEGER NOT NULL
- Composite primary key: (building, floorCode)

### floor_configs
- buildingCode TEXT NOT NULL
- floorCode TEXT NOT NULL
- floorNumber INTEGER NOT NULL
- totalUnits INTEGER NOT NULL
- Composite primary key: (buildingCode, floorCode)

### unit_room_configs
- id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
- buildingCode TEXT NOT NULL
- floorCode TEXT NOT NULL
- unitNumber TEXT NOT NULL
- roomName TEXT NOT NULL
- thFloorLevel TEXT nullable
- isCustomRoom INTEGER NOT NULL

### workers
- id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL
- name TEXT NOT NULL
- role TEXT NOT NULL
- phone TEXT NOT NULL
- isDefaultActive INTEGER NOT NULL
- createdAtMillis INTEGER NOT NULL

## Implementation notes

- Entities have been reconstructed with Kotlin types mapped to the observed SQLite affinities.
- Database filename recovered from compiled strings: chw_tracker_offline.db.
- Database version 2 is inferred from the compiled MIGRATION_1_2 symbol; it has not yet been independently verified from the Room annotation metadata.
- The exact SQL body of MIGRATION_1_2 has not yet been recovered. The migration is therefore not registered, and destructive fallback is deliberately disabled.
- The SQL schema does not reveal enum converter values or all application-level validation rules. Those must be recovered before implementing status transitions.
