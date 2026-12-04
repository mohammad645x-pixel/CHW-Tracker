# APK recovery status

## Confirmed from compiled APK inspection

- Package: com.example.chwtracker
- Kotlin + Jetpack Compose / Material 3
- Room persistence and Kotlin coroutines
- Compiled symbols include dashboard, attendance, floor matrix, quick entry, and PDF export screens
- Compiled entity names: ChwChecklistEntity, ChwUnitEntity, DailyAttendanceEntity, FloorAptCountEntity, FloorConfigEntity, UnitRoomConfigEntity, WorkerEntity
- Compiled helpers include photo storage, CHW code generation, floor capacity, and language preferences
- A Room migration symbol MIGRATION_1_2 is present

## Not yet verified

- Exact database columns, indices, foreign keys, and migration correctness
- Runtime behavior of any screen or workflow
- PDF contents/layout and photo lifecycle
- Existing app language defaults and all settings
- Compatibility of the original database with this reconstruction

## Current reconstruction

The app module is a clean Compose shell with navigation destinations for Dashboard, Units, Attendance, Floors, and Reports. Placeholder values are deliberately shown as em dashes. No invented data schema or destructive migration is included.

## Next engineering steps

1. Recover manifest/resources and decode DEX metadata as far as tooling permits.
2. Extract Room schema details from generated metadata or bytecode.
3. Implement domain models and Room entities only after field definitions are supported by evidence.
4. Add repository/use-case layers and screen workflows.
5. Add unit tests, migration tests, and PDF export tests.
6. Run Gradle build and device validation before distributing an APK.
