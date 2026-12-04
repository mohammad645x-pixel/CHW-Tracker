# CHW Tracker — Excel Project Import Specification

Status: Detailed functional and validation baseline for implementation.
Scope: Initial project creation and controlled updates from an operator-supplied .xlsx workbook.
This document does not define or apply a Room migration. Unresolved behavior is explicitly identified.

## 1. Goals and boundaries
- Create a project from an Excel workbook containing the real Service Area and Residential Area structure.
- Validate all rows and relationships before database writes; show a preview; require operator confirmation.
- Commit atomically and preserve all operational history during updates.
- Excel is an import/update mechanism, not a live linked database.
- Import does not create workers, attendance, assignments, progress, handovers, or fabricated site data.
- Do not invent apartment numbers, room layouts, FCU quantities, or equipment names.

## 2. Workbook conventions
- Version 1 supports .xlsx only. Reject .xls, .xlsm, password-protected files, and unsupported workbook structures.
- One workbook represents one project. Use one header row, exact documented headers, one record per row, and no merged data cells.
- Ignore fully blank trailing rows. Report partially filled rows as validation errors where required data is missing.
- Treat all codes and identifiers as text; preserve leading zeros (e.g. unit code 0102).
- Trim surrounding whitespace. Compare unique keys case-insensitively after trimming while preserving display spelling.
- Required cells must contain literal values. Do not evaluate formulas or macros; formulas in required cells are errors.
- Sheet names and headers are case-sensitive in template version 1.
- Include TemplateVersion=1 and a human-readable Instructions sheet.
- Provide a blank template and a clearly marked example workbook; sample rows must not be silently imported as real data.

## 3. Workbook sheets and columns

### Instructions
- TemplateVersion (required; value 1)
- WorkbookPurpose (required; CHW Tracker Project Import)
- Notes (optional)

### Project
Exactly one data row:
- ProjectCode (required stable text key, unique among app projects)
- ProjectName (required)
- Description (optional)
In Update mode, ProjectCode must match the selected existing project.

### ServiceLevels
One row per service level:
- ServiceLevelCode (required; suggested GF, P01, P02)
- ServiceLevelName (required; baseline Ground Floor, Podium 01, Podium 02)
Baseline structure contains those three service levels.

### ServiceZones
One row per Part/Zone:
- ServiceLevelCode (required parent reference)
- ZoneCode (required key within service level; suggested Part 01 through Part 15)
- ZoneName (required display name)
Baseline has Parts 01–15 under each service level. Zone identity is ServiceLevelCode + ZoneCode.

### Towers
One row per residential tower:
- TowerCode (required stable key)
- TowerName (required display name)
Baseline structure has six independent towers. Codes are unique within the project.

### Floors
One row per floor:
- TowerCode (required parent reference)
- FloorNumber (required integer 1–13)
- FloorName (optional display name)
Baseline has floors 1–13 per tower. Floors 1 and 2 are Townhouse floors; floors 3–13 are Apartment floors. Importer derives permitted UnitType from floor number.

### Units
One row per Apartment/Townhouse:
- TowerCode (required)
- FloorNumber (required)
- UnitCode (required text exactly as on the project drawing)
- UnitType (required enum APARTMENT or TOWNHOUSE)
Parent tower/floor must exist. UnitType must match floor rule. UnitCode is text and preserves leading zeros. UnitCode is unique within its parent floor; do not assume sequential numbering or equal unit counts.

### UnitFCUs
One row per configured residential room/FCU:
- TowerCode (required)
- FloorNumber (required)
- UnitCode (required)
- RoomKey (required stable key within unit)
- RoomName (required)
- FcuLabel (optional display label; app may derive from RoomName when blank)

Apartment rules:
- RoomKey must be one of LIVING, MBR, BR02, BR03, MR.
- RoomName must match the fixed catalog label.
- Only selected rooms are listed; absent rooms need no placeholder row.
- No duplicate RoomKey within a unit; each selected room creates one independent FCU work scope.

Townhouse rules:
- RoomKey is a user-supplied stable row key within the unit (e.g. TH-01), not a generated equipment number.
- RoomName is free text and required.
- Variable number of rows is allowed.
- RoomKey and RoomName must not be duplicated within the same townhouse (case-insensitive after trimming).
- Each row creates one independent FCU work scope. Never infer FCU count.

### ServiceEquipment
One row per physical Service Area equipment item:
- EquipmentName (required human-readable unique name; letters, numbers, spaces, hyphens, underscores are acceptable)
- EquipmentType (required enum FCU, FAHU, AHU)
- ServiceLevelCode (required)
- ZoneCode (required)
- Description (optional)
Rules:
- EquipmentName is chosen by the operator; it need not be numeric, sequential, or system-generated.
- EquipmentName is unique within the project after trim and case-insensitive comparison.
- Multiple same-type equipment items may belong to the same Part/Zone.
- Every item references an existing ServiceLevelCode + ZoneCode pair.
- Part/Zone is the only required location detail; no room or sub-location field.
- Every row creates a separate internal equipment record.
- Service FCUs are independent FCU work scopes using the agreed FCU workflow.
- AHU/FAHU are imported as inventory; their detailed stages and handover workflows remain undefined and must not be invented.

## 4. Import modes

### New Project
- Create project from ProjectCode and ProjectName.
- Create hierarchy and configured unit/equipment records.
- Do not create workers, teams, attendance, assignments, stage progress, handovers, or reports.
- Reject if ProjectCode already exists.

### Update Project
- Operator selects an existing project; workbook ProjectCode must match.
- Match rows by stable business keys:
  - Service level: ServiceLevelCode
  - Zone: ServiceLevelCode + ZoneCode
  - Tower: TowerCode
  - Floor: TowerCode + FloorNumber
  - Unit: TowerCode + FloorNumber + UnitCode
  - Unit FCU: unit key + RoomKey
  - Service equipment: EquipmentName (unique project-wide)
- New rows may be added; safe display metadata may be updated after preview.
- Missing rows in workbook do not mean delete/archive. Absence is not a deletion instruction.
- Do not change a stable key to represent another identity. Treat key changes as separately reviewed archival/addition operations.
- Never overwrite attendance, assignments, daily plans/snapshots, worker/team movement history, stage executions, consultant handovers, Action Required history, or Activity Log.
- If a unit FCU/room configuration would change after execution history exists, block automatic replacement and require a controlled change workflow; never delete old work scopes.
- Equipment location moves must appear in preview and require explicit confirmation. Past assignments/events remain linked to historical location at the time; do not rewrite history.

## 5. Validation and preview
Each issue contains Severity (ERROR/WARNING), Sheet, 1-based Excel row, Column (when applicable), stable row key (when available), explanation, and correction guidance.

Blocking errors:
- Missing required sheet/header/value; unsupported template version/file type.
- Duplicate stable keys; duplicate EquipmentName after case-insensitive normalization.
- Unknown parent tower/floor/service level/Zone.
- Invalid hierarchy or UnitType/floor mismatch.
- Invalid Apartment RoomKey; duplicate room in unit.
- Blank/duplicate Townhouse RoomKey or RoomName within unit.
- Service equipment missing/invalid Part/Zone.
- Formula in a required cell.
- Malformed or unsafe workbook, or exceeded resource limits.

Warnings may include omitted optional descriptions, safe display defaults, added configuration rows, equipment location moves, and existing master records absent from workbook (not deleted).

Preview shows:
- Project and mode.
- Counts of towers, floors, units, apartment rooms/FCUs, townhouse FCUs, service Zones, and service equipment grouped by FCU/FAHU/AHU.
- Added records, metadata changes, equipment moves, unchanged records, warnings, and blocking errors.
- No writes occur until a valid preview is explicitly confirmed.

## 6. Atomic persistence and history protection
- Parse/validate off the main thread.
- After confirmation, re-check constraints inside a Room transaction to prevent stale-preview conflicts.
- Commit the complete import in one transaction; any failure rolls back all writes.
- Preserve internal primary keys for matched records; never use Excel row numbers as IDs.
- Use explicit Room migrations; never destructive migration or database reset.
- Record an import audit event: timestamp, mode, project ID, template version, source file name (not file contents), counts, result.
- Record before/after values for confirmed master-data relationship changes.
- Cancelled/failed import leaves the project unchanged.

## 7. File handling and security
- Use Android Storage Access Framework document picker for .xlsx; do not request broad storage permissions.
- Parse on IO dispatcher; keep UI responsive.
- Enforce configurable limits for file size, ZIP entry count, total expanded size, per-entry size, worksheet count, row count, cell length, and parsing time.
- Protect against ZIP bombs, path traversal entries, malformed XML, excessive shared strings, and oversized worksheets.
- Never execute macros, formulas, external links, scripts, or external workbook connections.
- Reject .xlsm. Verify workbook structure rather than trusting MIME type/extension alone.
- Avoid logging cell values or full local paths; close streams reliably.
- Choose XLSX parser only after reviewing Android compatibility, maintenance, security, and APK size. No library is mandated here.

## 8. Operator workflow
1. Open Project Setup.
2. Choose Create New Project or Update Existing Project.
3. Download current template or select .xlsx.
4. Select existing project for Update mode.
5. Parse and validate.
6. Review summary counts and row-level issues.
7. Correct workbook or confirm a valid preview.
8. Show result only after transaction commits.
9. Open project dashboard.
Operator can cancel before confirmation.

## 9. Acceptance tests
- Valid workbook creates complete hierarchy and listed records.
- Leading zeros in UnitCode are preserved.
- Different towers/floors support different unit counts and identifiers.
- Apartment can select any valid subset of five fixed rooms.
- Townhouse accepts variable custom FCU rows.
- Multiple FCU/FAHU/AHU records can share one Zone.
- Equipment names may be alphabetic or mixed alphanumeric and are unique case-insensitively per project.
- Unknown Zone and duplicate equipment name are rejected before writes with sheet/row details.
- Invalid workbook, cancelled preview, or failed transaction leaves database unchanged.
- Update preserves all operational history and missing rows do not delete records.
- Changed configured FCUs cannot destroy existing work history.
- AHU/FAHU import does not invent work stages.
- Service FCUs are independently trackable with agreed FCU workflow.

## 10. Decisions still open
- Select XLSX parser after Android/security/APK-size evaluation.
- Set practical resource limits based on parser and expected workbook size.
- Design controlled changes to unit FCUs after operational history exists.
- Define AHU/FAHU workflows only after operator requirements are provided.

## 11. Implementation status

Implemented on the feature branch:
- A bounded XLSX package reader using ZIP + hardened SAX XML parsing; no third-party spreadsheet runtime is added to the APK.
- Rejects unsafe ZIP paths, duplicate entries, macro binaries, external-link packages, unsupported worksheet sets, formula-based required values, unsupported headers, and data placed outside documented columns.
- Applies limits for ZIP entries, expanded package size, per-entry size, worksheet rows/cells, shared strings, and cell text length.
- Preserves text identifiers such as UnitCode values with leading zeros and rejects numeric-typed identifiers where Excel may have discarded formatting.
- Maps all nine documented sheets into `ProjectImportDraft`, then runs the existing pure `ProjectImportValidator`.
- The Units/Project Setup screen now offers a Storage Access Framework picker and a validation preview with counts and row-level issues. Parsing and validation run on the IO dispatcher.

Implemented on the feature branch:
- A bounded XLSX package reader using ZIP + hardened SAX XML parsing; no third-party spreadsheet runtime is added to the APK.
- Rejects unsafe ZIP paths, duplicate entries, macro binaries, external-link packages, unsupported worksheet sets, formula-based required values, unsupported headers, and data placed outside documented columns.
- Applies limits for ZIP entries, expanded package size, per-entry size, worksheet rows/cells, shared strings, and cell text length.
- Preserves text identifiers such as UnitCode values with leading zeros and rejects numeric-typed identifiers where Excel may have discarded formatting.
- Maps all nine documented sheets into `ProjectImportDraft`, then runs the existing pure `ProjectImportValidator`.
- The Units/Project Setup screen offers a Storage Access Framework picker and validation preview with counts and row-level issues. Parsing and validation run on the IO dispatcher.
- New Project persistence is wired through `ProjectImportRepository` and one Room `@Transaction` in `ChwDao.importNewProject`.
- `ProjectImportIdentityEntity` stores stable `ProjectCode` separately from the existing project display name. Room migration 2→3 adds the identity table and unique indexes without rebuilding or deleting existing project data.
- New Project import writes the project identity, Service Area and Residential Area, service levels/zones, towers/floors, actual unit codes, selected room/FCU configurations, and named service equipment atomically. An import activity event is recorded in the same transaction.
- The preview exposes an explicit **Import New Project** action only after validation passes. Database writes run off the main thread. Transaction failures roll back the complete import.
- A blank `.xlsx` template can be saved from the project import panel. It includes all nine sheets, the three service levels, 45 Parts, six towers, and 78 floors, while leaving Project identity, Units, UnitFCUs, and ServiceEquipment blank for the operator. A round-trip unit test verifies the generated template can be read and becomes valid after ProjectCode/ProjectName are filled.

Implemented on the feature branch:
- Bounded XLSX package reader using ZIP + hardened SAX XML parsing, without adding a third-party spreadsheet runtime to the APK.
- Rejects unsafe ZIP paths, duplicate entries, macro binaries, external-link packages, unsupported worksheet sets, formulas in required values, unsupported headers, and data outside documented columns.
- Resource limits cover ZIP entries, expanded package size, per-entry size, worksheet rows/cells, shared strings, and cell text length.
- Preserves text identifiers such as UnitCode values with leading zeros and rejects numeric-typed identifiers where Excel may have discarded formatting.
- Maps all nine documented sheets into `ProjectImportDraft`, then runs the pure `ProjectImportValidator`.
- Android Storage Access Framework picker, row-level validation preview, and IO-dispatcher parsing.
- New Project creation is atomic through `ProjectImportRepository` and one Room `@Transaction`; stable `ProjectCode` is stored separately from the project display name.
- Room migration 2→3 adds the project identity table without deleting or rebuilding existing project data.
- Existing Project mode now matches by normalized `ProjectCode` and displays a read-only diff with counts for new service levels, Parts, towers, floors, units, FCUs, equipment, and detected equipment moves.
- Update writes are atomic. Omitted workbook rows are retained, never deleted. Existing unit FCU identities are retained; FCU additions are blocked when that unit already has execution history. Equipment type changes are blocked once an FCU work workflow has been initialized, preventing an existing workflow from becoming an AHU/FAHU inventory record.
- Equipment moves require explicit confirmation of the exact previewed move list. The transaction rejects a stale preview if the current move list differs, and records the move in the append-only activity log.
- A moved service FCU retains its original work-item and stage-history identity. Zone queries resolve it by its current registered zone, so a move does not create a second work item or duplicate progress history; consultant handover actions continue against that same work item.
- Project update and equipment changes are recorded in activity events.

Still not implemented:
- Clearly marked example workbook.
- Dedicated automated Room transaction tests for import rollback, stale-preview rejection, and history guards.
- On-device testing with a real workbook and populated project data.

The Excel import/update workflow is now **implemented at the application/database level but still requires the dedicated transaction tests and real-device validation**. Do not claim those tests or device checks have passed until they are run.
