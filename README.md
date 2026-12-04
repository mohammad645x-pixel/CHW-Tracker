# CHW Tracker

A recovery and modernization project for the existing Android CHW Tracker app.

## Current baseline

The only original application artifact available at project start is a debug APK. The original Android Studio source project is not currently available.

Static APK inspection confirmed:
- Package: com.example.chwtracker
- Kotlin implementation with Jetpack Compose / Material 3
- Room persistence and Kotlin coroutines
- Compiled symbols for dashboard, attendance, floors matrix, quick entry, and PDF export
- Helpers for local photo storage, CHW code generation, floor capacity, and language preferences
- Entity names for checklist, CHW units, daily attendance, floor apartment counts, floor configuration, unit-room configuration, and workers
- A compiled Room migration symbol named MIGRATION_1_2

These are structural findings only. They do not prove runtime correctness or reveal the complete original schema.

## Work committed so far

- A clean Android application module using Kotlin, Compose, Material 3, and Room runtime dependencies.
- An initial app shell with Dashboard, Units, Attendance, Floors, and Reports destinations.
- A recovery-status document that separates confirmed findings from unknown details.
- A GitHub Actions workflow intended to assemble a debug APK and run unit tests on pushes and pull requests.

The current screen is a navigation/UI scaffold. Metrics are intentionally shown as unavailable; real data operations are not implemented yet.

## Recovery strategy

1. Preserve the supplied APK as the reference baseline.
2. Recover manifest, resources, DEX metadata, and Room schema details as far as possible.
3. Rebuild maintainable domain, data, and UI layers without guessing unknown database fields.
4. Reimplement workflows and validate them against the reference APK and user feedback.
5. Add unit and migration tests, then verify builds and device behavior.

## Data safety

No destructive database migration or automatic data deletion is configured. The original APK should remain unchanged as a reference until the rebuilt app passes functional and data-integrity checks.

## Build environment

- Android Gradle Plugin: 8.7.3
- Gradle: 8.9 (configured in GitHub Actions)
- Kotlin: 2.0.21
- JDK: 17
- Compile SDK: 35
- Minimum SDK: 26

A successful build has not yet been confirmed. Check the Actions tab for the first CI run.
