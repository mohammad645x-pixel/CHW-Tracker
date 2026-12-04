# APK Static Audit

## Artifact identity

- Input artifact: `app-debug (13).apk`
- Package namespace found in DEX: `com.example.chwtracker`
- APK size: approximately 17 MiB
- SHA-256: `278e5320094a92f2a51c49fa5b18b0aa460e7b994462d8d2599c358aa6f4a85e`
- DEX payloads: 11 (`classes.dex` through `classes11.dex`)
- APK archive entries: 486

The SHA-256 is recorded so future APKs can be compared against this exact baseline.

## Confirmed technology indicators

Compiled symbols and package references identify:
- Kotlin
- Jetpack Compose UI and Material 3
- AndroidX Room persistence
- Kotlin coroutines
- AndroidX Navigation Compose
- A local photo-storage helper
- A PDF report generator and PDF sharing helper

This is static artifact inspection. It does not establish runtime correctness or performance.

## Recovered application structure

### UI / navigation areas

Compiled symbols include:
- `ChwDashboardScreen`
- `AttendanceScreen`
- `FloorsMatrixScreen`
- `QuickEntryScreen`
- `PdfExportScreen`
- `AppRoute`

The compiled dashboard includes unit cards and filter-related UI symbols. The attendance screen includes worker attendance cards, worker add/edit, and location assignment dialogs. The floors matrix includes apartment, podium-part, and townhouse unit cards.

### View model

Compiled symbols include `ChwViewModel` and operations such as:
- `updateStepStatus`
- `updateWorkerAttendanceStatus`

These names show that step status and worker attendance status have update pathways in the compiled app. Their complete business rules still need to be recovered and tested.

### Persistence entities

Room-generated code and entity symbols identify:
- `ChwUnitEntity`
- `ChwChecklistEntity`
- `DailyAttendanceEntity`
- `FloorAptCountEntity`
- `FloorConfigEntity`
- `UnitRoomConfigEntity`
- `WorkerEntity`

Database table names observed in generated SQL:
- `chw_units`
- `chw_checklist_items`
- `daily_attendance`
- `floor_apt_counts`
- `floor_configs`
- `unit_room_configs`
- `workers`

The CHW unit record contains fields related to layer, tracking type, building, level, unit/room identifiers, FCU, element code, seven step statuses, work status, assigned foreman/crew, work dates, target duration, consultant status, notes, photo path, and timestamps.

Attendance records include date, worker, attendance status, optional lead technician, assigned layer/building/location fields, tracking type, note, and update timestamp.

Worker records include name, role, phone, default-active flag, and creation time.

### Domain model indicators

Compiled enum/model symbols include:
- `AirSideUnitType`
- `AttendanceStatus`
- `Building`
- `ConsultantStatus`
- `FcuUnit`
- `LevelType`
- `ProgressTrackType`
- `StepStatus`
- `ThFloorLevel`
- `TrackingLayer`
- `WorkStatus`
- `WorkerRole`
- `AppLanguage`

The UI includes visible building labels such as `B1`, and level labels Apartment, Roof, and Townhouse. Exact enum values and every supported building/level option must be recovered before implementing data conversions.

### Database migration signal

A compiled class named `ChwAppDatabase$Companion$MIGRATION_1_2$1` exists. This confirms a migration implementation was compiled into this APK. It does not prove that migration behavior is correct or that all earlier versions are supported.

### Media and reporting

Compiled classes identify:
- `PhotoStorageHelper`, with a `chw_photos` storage directory and helpers for saving/loading/deleting photos
- `ChwPdfGenerator`, with report generation and step-summary logic
- `PdfShareHelper`

The complete PDF layout and photo lifecycle still require detailed recovery and tests.

## Risks to address before a replacement build

1. **Data preservation:** Recreate the Room schema carefully and test migration paths with real database fixtures. Never enable destructive migration as a convenience.
2. **Enum serialization:** Existing converters map enum-like model values to/from database strings. Exact values must be recovered before migration or import.
3. **Photo references:** Confirm whether stored photo paths are relative paths, content URIs, or another representation before changing storage.
4. **Date/time semantics:** Confirm date-code and millisecond timestamp conventions before changing attendance or work-duration logic.
5. **PDF compatibility:** Compare generated report content and filters with the reference APK.
6. **Localization:** The app includes an `AppLanguage` model and language preferences; recover actual Arabic/English behavior before replacing it.

## Verification boundary

Not yet verified:
- Runtime launch and navigation
- Actual screen appearance
- User interaction correctness
- Database persistence under process death
- Existing database migration success
- Photo permission/storage behavior
- PDF content and sharing
- APK manifest permissions and SDK configuration

The current environment does not have JADX, APKTool, or Android build tooling available. This report therefore records reliable structural findings from the APK archive and compiled DEX strings, not a full source decompilation.

## Next recovery tasks

1. Decode the binary manifest and resources to recover app metadata, permissions, labels, and resource strings.
2. Recover the Room schema and exact enum values from DEX/database-generated code.
3. Reconstruct screen workflows and validation rules from compiled symbols and user-provided screenshots/examples.
4. Create a clean Android Gradle project with a documented schema and test fixtures.
5. Implement one vertical slice at a time and run build/tests before each milestone.
