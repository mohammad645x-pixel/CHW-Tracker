# CHW Tracker

A recovery and modernization project for the existing Android CHW Tracker app.

## Current baseline

The only available original artifact at project start is a debug APK (`app-debug (13).apk`). The original Android Studio source project is currently unavailable.

Static inspection of the APK confirms:
- Android application package namespace: `com.example.chwtracker`
- Kotlin implementation with Jetpack Compose / Material 3 UI
- Room persistence layer and Kotlin coroutines
- Main application areas represented in compiled classes: dashboard, daily attendance, floors matrix, quick entry, and PDF export
- Local photo storage helper
- Room entities for CHW units, checklist items, daily attendance, floor apartment counts, floor configuration, unit-room configuration, and workers
- A compiled Room migration named `MIGRATION_1_2`

These findings come from APK structure and compiled symbols. They do **not** prove that every screen or workflow works correctly at runtime.

## Recovery strategy

1. Preserve the supplied APK as the reference baseline.
2. Recover as much implementation detail as possible from DEX symbols, resources, manifest metadata, and database schema.
3. Rebuild a clean, maintainable Android Studio project rather than treating decompiled output as production source.
4. Reimplement and validate each workflow against the APK and user requirements.
5. Add automated tests for data, status transitions, migrations, and PDF generation before release.

## Important limitations

An APK is a compiled application package, not the original Gradle project. It does not reliably restore original source formatting, comments, build scripts, signing configuration, or all developer-authored code. Decompiled output may be incomplete or difficult to maintain.

No runtime test has yet been performed. The original APK should remain unchanged as a reference until a rebuilt version passes functional and data-integrity checks.

## Planned engineering priorities

- Establish a documented domain model and database schema.
- Verify Room schema and migration behavior; never use destructive migration as a shortcut for user data.
- Reconstruct unit tracking, worker management, attendance, floor capacity/configuration, checklist, photos, and PDF export.
- Separate UI, domain logic, and persistence.
- Add Arabic/English localization and responsive layouts after core behavior is stable.
- Build and test a signed release APK only after debug validation.

## Repository status

This repository currently contains the recovery plan only. Application source code has not yet been reconstructed or committed.
