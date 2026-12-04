# CHW Tracker — Data Model Design (Review Baseline)

Status: Proposed logical model, derived from PRODUCT_SPEC.md.
This is a design document, not an applied Room migration. No production database schema is changed by this commit.

## Design principles
1. Preserve history: assignments, memberships, attendance, plan snapshots, consultant decisions, alerts, and activity events are append-only records or explicitly closed records.
2. Separate master data from execution: a unit's configured rooms/FCUs are not the same as its work progress.
3. Separate location readiness, priority, execution status, and numeric execution order.
4. Use stable primary keys and foreign keys. Human-readable worker/unit codes are not database primary keys.
5. Store timestamps as UTC epoch milliseconds; render them in the device's local timezone.
6. Use Room transactions for multi-row operations such as worker transfer, plan finalization, and consultant handover.
7. Do not cascade-delete historical execution records when a worker, team, or location is archived.
8. Do not hard-code apartment counts, apartment identifiers, worker roster, or progress.

## Proposed entities and relationships

### Project and location hierarchy
- Project: project identity and basic configuration.
- SiteArea: Service Area or Residential Area.
- Location: hierarchical node with types SERVICE_LEVEL, ZONE, TOWER, FLOOR, UNIT. Parent-child relation represents the actual structure.
  - Service branch: Ground Floor / Podium 01 / Podium 02 -> Part 01..15 (each Part is a Zone).
  - Residential branch: Tower -> Floor -> Apartment or Townhouse.
  - Tower/floor/unit counts and displayed codes are operator-entered; no assumption of equal counts.
- UnitConfiguration: unit type and configured copyable setup.
- UnitFcu: one configured FCU per selected apartment room; Townhouse room labels are free text.
- Copying a unit creates new configuration rows with new IDs. No execution history, team/worker assignment, handover, or completion record is copied.

### Workforce
- Worker: stable Worker ID (unique), name, job title, active/archive state.
- Team: team identity and active/archive state.
- TeamMembership: worker, team, start timestamp, end timestamp; at most one open primary-team membership per worker.
- WorkGroup: temporary operational grouping; no leader/responsible-worker field.
- WorkGroupMember: worker membership in a temporary group with start/end timestamps.
- WorkerAssignment: worker, work group, task/location/stage, start/end timestamps. Enforce no overlapping active assignments for one worker.
- A transfer closes the old assignment and opens the new one in one database transaction. It never marks the old task complete.

### Work definition and execution
- WorkType: PIPE_WORK or FCU_WORK.
- WorkStageDefinition: named stages and ordering/dependency metadata, maintained separately from execution records.
- WorkItem: a concrete work scope for a location (pipe scope or a particular FCU scope).
- WorkStageExecution: one execution record per work item/stage with state, started/completed timestamps, and operator notes.
- LocationControl: readiness, priority, numeric execution order, and location-level status only if the confirmed status scope is location-level. Stage/work-item status remains separately represented.
- Do not encode unresolved dependencies as hard constraints until the owner confirms the rules.

### Planning and attendance
- DailyPlan: plan date and lifecycle (draft/original/finalized).
- PlannedAssignment: planned group, workers/positions, location, work item, and stage.
- PlanRevision or immutable PlanSnapshot: preserves the original previous-day plan and the actual morning execution plan.
- Attendance: one present/absent record per worker per work date.
- An absent worker remains an unfilled planned position until the operator edits the actual plan. The app must not automatically replace them.
- During-day reassignment closes/opens assignment intervals and records the event. Incomplete work remains open for next-day planning.

### Consultant handovers
- ConsultantHandover: work scope, handover kind, submitted timestamp, decision state (pending/approved/rejected), decision timestamp, notes.
- ConsultantHandover records are separate from stage completion. A stage being marked complete by the operator is not the same as consultant approval.
- Pipe first handover must reference the whole pipe scope for one Apartment/Zone, not a partial subset.
- FCU handovers are individually recorded for FCU Installation, Valve Package, and Insulation.
- The second pressure test is per FCU; do not aggregate it at apartment/Zone level.

### Alerts and audit
- ActionAlert: alert type, related entity references, created/resolved timestamps, active/resolved state. Resolution closes the alert; it does not delete it. Recurrence creates a new alert row.
- ActivityEvent: immutable event type, timestamp, actor (the sole operator), related worker/team/location/task, and before/after values where applicable.
- Alert and activity records must remain queryable after master data is archived.

### Reporting
Reports are generated from persisted operational records, not from mutable summary counters.
- Daily: attendance, plan snapshots, assignments, completed stages.
- Worker: assignment and movement history.
- Team: team and group activity history.
- Location: readiness, priority, work progress by tower/floor/unit or Zone.
- Consultant: pending/approved/rejected handovers.
- PDF output is English-only.

### Confirmed execution status scope
- Overall location status is independent from each work stream.
- Pipe and every FCU have independent execution status; stage status is also tracked explicitly.
- Updating a Pipe status must not automatically update an FCU status, and vice versa.
- The same workflow rules apply to Residential units and Service Area Zones.

## Important integrity constraints
- Unique Worker ID.
- Unique unit identifier within its parent floor (or configured project-wide uniqueness if drawings require it; confirm before final constraint).
- Unique FCU room key within a unit; Apartments use the fixed five-room catalog, Townhouses use operator-entered room labels.
- One open primary team membership per worker.
- One open active assignment per worker at a time; transfer closes the previous assignment before opening another.
- One attendance record per worker per work date.
- No deletion of historical assignments, attendance, snapshots, handovers, alerts, or activity events through normal UI.
- All multi-record operations use database transactions.
- Use explicit Room migrations; never destructive migration or automatic database reset.

## Decisions still required before final schema enforcement
1. Whether unit codes must be unique only within a floor or across the entire project.
2. Exact order/dependency rules for pipe painting, insulation, and consultant acceptance.
3. Detailed AHU/FAHU work stages and handover workflows (not yet specified). Service equipment identity/location is now defined by EXCEL_IMPORT_SPEC.md.

## Implementation sequence
1. Add Room entities, DAO interfaces, and database migrations for master data and history.
2. Add transactional domain operations and unit tests for transfer, assignment conflict, attendance, plan snapshots, unit copy, and handover.
3. Connect UI screens only after persistence behavior and constraints are tested.
4. Validate on a physical Android device; CI compilation alone is not sufficient.

## Excel project import — proposed model

- Project setup is provided through a structured Excel workbook with separate sheets for project metadata, Service Area hierarchy/equipment, Residential Area hierarchy, units, and unit room/FCU configuration.
- Service Area equipment is modeled as individual records linked to a Part/Zone location. Required location granularity is the Part/Zone only; no room/sub-location is required.
- Each Service Area equipment record stores an operator-supplied human-readable equipment name and equipment type (FCU, FAHU, or AHU). The name is not required to be numeric or system-generated and must be unique within the project.
- Equipment identity should be stored independently from its location relationship so that validated updates can reconcile records without confusing two similarly named devices. Do not use display order or row number as identity.
- Proposed ServiceEquipment fields: stable internal primary key; project reference; unique equipment name within project; equipment type; Part/Zone location reference; active/archive state; created/updated timestamps. Do not add a room field unless later requested.
- Import pipeline: parse workbook -> validate required columns and row values -> resolve parent-child references -> detect duplicate names/identifiers and invalid/missing locations -> produce row-level preview/errors/warnings -> explicit operator confirmation -> transactional insert/update -> import summary.
- New Project and Update Project modes are required. Update mode must preserve all operational history (assignments, attendance, plan snapshots, stage executions, handovers, alerts, and activity events); it must not perform destructive replacement.
- Import is atomic. A failed import must roll back all writes from that import.
- Stable internal database keys remain primary keys; operator-facing equipment names are business identifiers and must be unique within a project.
- The final workbook schema and parser/library choice remain implementation decisions; evaluate Android-compatible XLSX support and dependency size before selecting a library.


### Service Area equipment and Excel import
- Add a ServiceEquipment master entity with internal primary key, project ID, operator-supplied EquipmentName, EquipmentType (FCU/FAHU/AHU), Zone location reference, optional description, active/archive state, and created/updated timestamps.
- EquipmentName is a human-readable business key, not a numeric ID. It is unique within a project after trimming and case-insensitive normalization. Multiple devices of the same type may share a Zone.
- A ServiceEquipment row references a Zone (Part) whose parent is one of Ground Floor, Podium 01, or Podium 02. Do not model room-level location for this inventory.
- Service Area FCUs must be connectable to the existing FCU WorkItem model and the agreed independent FCU workflow. AHU/FAHU are inventory-only until their workflows are defined.
- Residential UnitFCU remains a configured room-to-FCU relationship. Do not conflate residential room keys with ServiceEquipment names.
- Full workbook sheets, stable business keys, validation, preview, security, update matching, and transaction rules are defined in [EXCEL_IMPORT_SPEC.md](EXCEL_IMPORT_SPEC.md).


## Import-related Room schema evolution plan (not yet applied)

The current Room database is version 1. Before adding import persistence, capture the exact version-1 Room schema from a successful CI build and commit the generated schema snapshot. Then implement and test an explicit version-1-to-version-2 migration.

Proposed version 2 changes:
1. Add `ProjectEntity.projectCode` as a required stable external key. During migration, backfill existing projects with a deterministic legacy value such as `LEGACY-<existing project id>`; never discard or rename existing project records. Add a unique index after backfill.
2. Add `ServiceEquipmentEntity` with:
   - internal generated primary key
   - projectId foreign key
   - equipmentName (display value)
   - normalizedName (trimmed, Locale.ROOT lowercase comparison key)
   - equipmentType (FCU, FAHU, AHU)
   - zoneLocationId foreign key to the Part/Zone Location
   - optional description
   - createdAt, updatedAt, archivedAt
   - unique index on projectId + normalizedName
3. Add nullable `WorkItemEntity.serviceEquipmentId` foreign key to ServiceEquipment. Keep the existing nullable `fcuId` relation for residential UnitFcu. A WorkItem must reference at most one FCU source (residential UnitFcu OR ServiceEquipment FCU), never both. DAO validation enforces that only FCU-type ServiceEquipment can be used as an FCU work scope.
4. Add indexes for ServiceEquipment project/name and Zone lookup, plus WorkItem serviceEquipmentId.
5. Existing WorkItem rows keep serviceEquipmentId = null. No existing execution, handover, assignment, or activity rows are rewritten.
6. Add explicit DAO/repository operations for import matching, inserting/updating master records, and creating service-zone FCU work scopes. Keep all import writes inside one Room transaction.
7. Do not apply this migration until the version-1 schema snapshot is available and migration tests verify both fresh-install creation and v1 database upgrade.

A project import must never call the current project-structure bootstrap in a way that creates duplicate default towers/floors/levels on top of imported rows. Import must reconcile against stable keys and create exactly one hierarchy.

## Database implementation audit — 2026-12-04

The latest successful CI schema artifact contains two distinct Room databases:

- `com.example.chwtracker.data.ChwAppDatabase`, version 1, with the current project/location, unit FCU, workforce, work tracking, handover, alert and activity entities. The active `UnitsScreen` obtains this database through `data.ChwDatabaseProvider`.
- `com.example.chwtracker.data.local.ChwAppDatabase`, version 2, with the older `chw_units` / checklist / attendance schema. It is a separate package and database definition; it must not be treated as the migration source for the current database.

The active database version-1 schema was recovered from CI artifact `chw-tracker-room-schemas`. Its exported schema must be the baseline for any migration of `data.ChwAppDatabase`. Do not merge, rename, delete, or migrate the separate `data.local` database until its remaining references and any user-held data compatibility requirements have been audited.

The current unit work screen now has a consultant handover panel connected to the existing handover repository. It presents one Pipe Scope history and separate FCU Installation, Valve Package and FCU Insulation histories for each configured residential FCU. Pending entries can be approved or rejected; rejected entries remain in history and may be resubmitted. The DAO continues to enforce approved Pipe Scope handover before Valve Package handover.

### Valve Package prerequisite enforcement

The active work-stage DAO now enforces the confirmed FCU sequence at the persistence boundary:

- Starting or completing **Valve Package Installation** requires the same location's **Pipe Installation** stage to be Completed and its **Pipe Scope** consultant handover to be Approved.
- Starting or completing **Valve Package Pressure Test** requires that FCU's **Valve Package Installation** stage to be Completed.
- Other Pipe and FCU stages remain independent; no additional ordering has been inferred.
- Completed stages cannot be reopened through the normal stage-status operation.

### Work-scope and handover integrity hardening

- Work-scope initialization now validates positive location IDs, non-negative timestamps, non-blank scope/stage keys, and unique stage names.
- Pipe work cannot be initialized with an FCU reference; residential FCU work must reference a valid FCU ID.
- Reusing an existing location/work-type/scope-key now verifies that the FCU reference matches. A conflicting reference is rejected instead of silently reusing the wrong work history.
- Consultant handover submission now requires its corresponding execution stage to be Completed:
  - Pipe Scope → Pipe Consultant Inspection / Handover
  - FCU Installation → FCU Installation
  - Valve Package → Valve Package Installation
  - FCU Insulation → FCU Insulation
- Valve Package handover additionally retains the approved Pipe Scope prerequisite. These checks run in the DAO transaction, not only in the UI.

### Assignment timeline integrity

Worker task transfers and primary-team moves now also check the most recent closed record when there is no active record. A new interval cannot be inserted with a start timestamp earlier than the previous interval's end. This closes a gap where a backdated assignment could overlap historical work even though no assignment was currently open. The checks remain transactional and preserve the closed history rows.

The assignment interval rule is also extracted into the pure domain component `AssignmentTimelineRules` and covered by JVM tests for exact handoff boundaries, valid later starts, negative timestamps, and rejected overlaps. The transactional DAO calls this same tested rule for task transfers, new assignments, and primary-team membership changes.

### Service equipment persistence and workflow linkage

- Service equipment is stored separately from residential unit FCUs in `service_equipment`.
- Each record belongs to one project and one service Part/Zone. Equipment identifiers are human-readable text, normalized with `Locale.ROOT`, and unique per project (including archived identifiers so historical references cannot be accidentally reused).
- Supported inventory types are FCU, FAHU and AHU. Only FCU equipment receives the existing FCU work workflow; FAHU/AHU remain inventory-only.
- `work_items.serviceEquipmentId` is nullable and references service equipment. Existing `fcuId` remains the residential-unit reference; a work item must use exactly one FCU reference for FCU work and neither for Pipe work.
- The explicit Room 1→2 migration creates the equipment table and adds the nullable work-item reference. Existing work items, stage records and handover history are retained.
- The Service Area screen provides project → service level → Part/Zone navigation, equipment registration, equipment listing, stage progress and consultant handover history. Service-zone FCUs use the same stage catalog and handover rules as residential FCUs.
- The older `data.local.ChwAppDatabase` remains separate and is not migrated or removed by this change.
