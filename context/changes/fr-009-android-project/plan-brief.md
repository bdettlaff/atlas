# FR-009 Android Project — Plan Brief

> Full plan: `context/changes/fr-009-android-project/plan.md`

## What & Why

The last unimplemented INF.04 part: Atlas creates a fresh Android project for the mobile part, the way Android Studio's wizard would, matching the exam rules.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| Language / UI | Java + XML views | Students write Java; CKE forbids Jetpack Compose |
| Target | Android 16 "Baklava", API 36; minSdk 24 | What students use; SDK 36 installed |
| Toolchain | AGP 8.12.3, Gradle 8.13 | Already in this Studio's cache |
| Generator | Copy as-is (`com.example.mobile`) | Same as other parts |
| local.properties | Not in template | Studio writes the station's SDK path |
| Delivery | Bundled in Atlas | Small; appears on first start like the others |

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Template + create step | Mobile project created and runnable | Gradle cache of the exam account must be prepared once online |

**Estimated effort:** medium.
