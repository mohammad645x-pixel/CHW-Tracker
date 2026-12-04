# CHW Tracker — Product & Workflow Specification

Status: Baseline requirements captured from the project owner.  
Purpose: Authoritative implementation reference. This document records agreed behavior; unresolved items are explicitly marked and must not be guessed.

## 1. Product boundaries
- Android application for one site manager/operator. No worker accounts, logins, or worker-side status updates.
- The operator controls worker records, attendance, teams, assignments, work states, priorities, readiness, and consultant handovers.
- Preserve historical records. Moving a worker or team must never silently complete or erase prior work.
- Reports exported as PDF must always be in English, regardless of the app UI language.
- Do not seed production data with invented workers, apartment numbers, or progress.

## 2. Site structure

### Service Area
- Ground Floor
- Podium 01
- Podium 02
- Each area contains Parts 01–15; each Part is a Zone.

### Residential Area
- 6 towers, 13 floors per tower.
- Floors 1 and 2 contain Townhouses.
- Floors 3–13 contain Apartments.
- Unit counts and unit identifiers vary by tower and floor.
- The operator configures each tower independently and enters actual unit identifiers exactly as shown on project drawings; numbering need not be sequential.
- Do not assume equal apartment counts or identical layouts between towers/floors.

### Unit FCU configuration
- Apartments use a fixed selectable room list; only applicable rooms are selected:
  - Living
  - MBR
  - BR02
  - BR03
  - MR
- Each selected room represents its own FCU tracking item.
- Townhouse FCUs are entered manually: room name is free text and the operator can add the required number of FCUs.
- Entire-unit copy is available for Apartments and Townhouses. Copy configuration (room/FCU setup and applicable planning configuration) into an independent unit. Do not copy execution history, consultant handovers, worker assignments, or completion records.

## 3. Workforce and teams
- Approximately 40 workers are managed by the operator; the system must support the actual roster rather than hard-code 40.
- Worker record includes full name, unique stable Worker ID, job title, primary team, current assignment/status, and historical task/movement records.
- Job titles: Foreman, Charge Hand, Pipe Fitter, Helper. These are administrative labels only; they do not imply fixed technical specialization or app permissions. Any worker may be assigned different work.
- Each worker belongs to one primary team at a time.
- Teams can be edited: add/remove/move workers and change team composition.
- Temporary work groups can contain any number of selected workers, including one. Grouping does not alter primary team membership.
- A temporary work group is assigned to a specific location, work type, and work stage.
- No group leader/responsible person field is required.
- Workers may move between groups during the same day. A transfer ends the previous assignment immediately, records the transfer time and previous/new location and assignment, and preserves the previous task history. A transfer does not mark the previous task complete.
- Prevent conflicting simultaneous assignments for the same worker.

## 4. Daily planning and attendance
- The operator prepares the next day's original plan on the previous day.
- In the morning, the operator records attendance/absence and adjusts the plan to create the actual execution plan.
- Keep both immutable snapshots: original planned roster/assignments and actual plan after attendance and morning changes.
- If a worker is absent, leave their planned position vacant and ask the operator to choose manually: select a replacement, edit the group, or proceed with fewer workers. Never auto-select or auto-transfer a replacement.
- Attendance is a simple present/absent record; no clock-in/out times.
- Plans can be edited during the day. If a group finishes early, it can be reassigned immediately; record end/start times and retain the previous assignment.
- At end of day, incomplete work remains In Progress or On Hold according to the operator's decision and appears in remaining work for the next day's planning. The group may stay or be reassigned.
- Only the operator can mark a stage complete, using an explicit Mark as Completed action. Store the completion timestamp; do not use percentage progress.

## 5. Work types and execution logic

### Pipe Work
Stages identified:
1. Support Installation
2. Pipe Installation
3. Pipe Painting
4. Pipe Pressure Test
5. Consultant inspection / handover of the completed pipe scope
6. Pipe Insulation

- Pipe handover to the consultant is one handover for the complete pipe scope in a given apartment or Zone; partial handover of a subset is not allowed.
- Do not infer or hard-code an unconfirmed ordering between insulation and consultant acceptance beyond the explicitly confirmed constraints.

### FCU Work
- FCU Installation can be carried out independently and in parallel with pipe work.
- Valve Package Installation requires the pipe to have been inspected and handed over to the consultant.
- A second pressure test is performed independently for each FCU, covering that FCU's associated pipe and installed Valve Package after package installation.
- Pipe painting and insulation are tracked in the FCU-related workflow as agreed.
- Each FCU is tracked independently within its apartment/Townhouse/Zone work control page, not in a long global FCU list.
- The same Pipe/FCU workflow and handover rules apply to Residential units and Service Area Zones.
- Each FCU has separate consultant handovers for:
  - FCU installation
  - Valve Package
  - Insulation
- Do not assume all FCU work must wait for all pipe work; preserve parallel execution where allowed.

### Unresolved work-rule items — do not guess
- Exact detailed stage dependencies for painting/insulation and consultant approval where not explicitly stated above.
- Service Area equipment is identified by operator-supplied unique equipment names and linked to a Part/Zone; no room-level location is required. Detailed AHU/FAHU work tracking remains undefined.

## 6. Location status, readiness, and priority
- Keep site readiness, priority, and execution status as separate fields.
- Execution statuses agreed: Not Ready, Ready, In Progress, On Hold, Completed.
- Status is tracked independently at the overall location level and for each work stream (Pipe and each individual FCU/stage); changing one work stream's status must not automatically change or stop another. The overall location status is a separate operator-controlled summary/status.
- Priority: High, Medium, Low.
- Operator sets a numeric execution order and can change it.
- Operator alone controls readiness and work status.

## 7. Dashboard and operational control
Dashboard agreed content:
- Total workers
- Assigned workers
- Active tasks
- Ready locations
- Worker distribution by location
- Active teams and temporary work groups
- In-progress and on-hold tasks
- Ready locations waiting for workforce allocation
- Upcoming planned tasks
- Action Required panel
- Activity Log

### Apartment Work Control
A unit page provides an integrated operational view:
1. Unit execution summary
2. Pipe System work map/tracker
3. Independent tracking for each configured FCU
4. Consultant handover history
5. Team and worker movement history
6. Action Required section

Pipe and FCU work can progress in parallel. Do not replace this integrated view with FCU-only cards.

## 8. Action Required
- Show Action Required on the dashboard and make it accessible inside a unit.
- Alert cases include: ready location without a team; completed stage requiring next action; consultant handover pending; rejected handover requiring rework; work group short of workers; task on hold or overdue.
- An alert disappears from the active list automatically when its cause is resolved.
- Keep alert history with created and resolved timestamps. If the cause recurs later, create a new alert instance.
- Opening an alert navigates to its relevant location/task.

## 9. Activity Log
- Dashboard includes Activity Log; each event can be opened for details.
- Events include team transfer, stage change, absence, consultant approval/rejection, priority change, and other material operator actions.
- Store event type, location, worker/team where applicable, timestamp, and before/after values where applicable.
- Log is append-only from the user's perspective; later edits must not erase historical events.

## 10. Reports
PDF report types agreed:
- Daily Report: attendance, team allocation, work performed.
- Worker Report: worker assignment/location history.
- Team Report: team work and task history.
- Location Report: tower/floor/unit or Zone status.
- Consultant Handover Report: accepted, rejected, and pending handovers.
- PDFs are always English.
- Export should support date/period and location filters, clear tables, generated date/time, and page numbering.
- Project logo/header details remain unspecified.

## 11. Implementation safeguards
- Build in small reviewable increments on the feature branch; do not modify main during feature development.
- Before changing an existing file, fetch its current content and SHA. Never perform concurrent writes to the same path.
- No destructive Room migration, database reset, or data deletion without explicit review and migration tests.
- Add unit tests for assignment conflicts, transfers, daily plan snapshots, completion rules, unit copying, and workflow dependencies.
- Distinguish confirmed requirements from unresolved decisions in code and documentation.
- A successful CI build proves compilation/tests only; it does not prove correct device behavior. Device validation remains required.


## 12. Project setup and Excel import

- The operator can initialize a project by importing a structured Excel workbook containing the project's Service Area and Residential Area configuration.
- The workbook must support the actual tower, floor, apartment/Townhouse, room, and FCU configuration rather than relying on assumed counts or sequential numbering.
- Service Area equipment (FCU, FAHU, AHU) is entered as individual equipment rows and assigned to its Part/Zone. The required location granularity is Part/Zone; an internal room or sub-location is not required.
- Each Service Area equipment item has a human-readable unique name chosen by the operator. It does not have to be numeric or follow a generated numbering scheme. Names must be unique within the project and are used to distinguish and reference equipment consistently.
- The import workbook should use separate, clearly defined sheets for project information, service locations/equipment, residential towers/floors/units, and unit room/FCU configuration. Exact final sheet columns are to be designed before implementation.
- Import must run a validation and preview step before writing data. Report duplicate names/identifiers, missing parent locations, invalid hierarchy, and incompatible unit/room configurations with sheet and row references.
- Require explicit operator confirmation before committing an import.
- Support creating a new project and updating an existing project. An update must not delete or overwrite execution history, attendance, assignments, consultant handovers, alerts, or activity events.
- Apply a confirmed import atomically; if validation or persistence fails, do not leave a partially imported project.
- The app database remains the operational source of truth after import. Excel is an import/update mechanism, not a live linked database.
- Do not invent project counts, apartment identifiers, room layouts, FCU counts, or Service Area equipment names.


### Excel template reference
The detailed workbook sheet names, exact columns, row-level validation rules, New Project/Update Project behavior, preview, atomic commit, and file-security requirements are specified in [EXCEL_IMPORT_SPEC.md](EXCEL_IMPORT_SPEC.md). That document is the implementation reference for Excel import; this product specification remains the source of agreed business behavior.
