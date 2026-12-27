<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-009 Android Project

- **Plan**: context/changes/fr-009-android-project/plan.md
- **Reviewed phases**: 1
- **Commits**: d534f74 (p1)
- **Date**: 2026-12-27
- **Verdict**: APPROVED
- **Findings**: 0

## Plan adherence

- Template `atlas-templates/mobilna` (37 files): Java "Empty Views Activity" equivalent, XML layout, no Kotlin/Compose, API 36, minSdk 24, AGP 8.12.3, Gradle 8.13 wrapper, package `com.example.mobile`, no `local.properties` ✓
- `gradlew` kept LF via `.gitattributes` (`i/lf w/lf`) ✓
- `ProjectCreateStep`: MOBILE copies `<templates>\mobilna`; not-implemented branch removed; Javadoc updated ✓
- `BundledTemplates.UNITS` + Javadoc ✓
- Tests: exact copy incl. binary wrapper jar, custom name, empty template; bundled index has MainActivity.java, wrapper jar, gradlew.bat, no `.kt`, no `local.properties`; 299 pass; deliberate break (mobile back to error + unit dropped) turned 6 tests red ✓
- Template build: copy with `local.properties` → `C:\AndroidStudio`: `gradlew.bat assembleDebug` (JBR) produced `app-debug.apk`; `clean assembleDebug test --offline` succeeded ✓
- PRD FR-009 note, FR-022 lists the mobile template ✓

## Phase 2 — fully offline Android (13ddcea, 8ea7c04)

- **Reviewed phases**: 2
- **Verdict**: APPROVED, 0 findings

- GridLayout 1.1.0 added to the catalog and `implementation` ✓
- `tools/prepare_android_offline.py`: short temp folder (AAPT2 long-path failure seen in the spike), isolated Gradle home, sha256-checked Gradle zip, cache → Maven layout with module-metadata `url` renames; output `offline/android` gitignored ✓
- pom: fails early with the script hint when the bundle is missing; copies it to `atlas-templates/android-offline` ✓
- Installer: `android-offline` unit before `mobilna`; units without bundled files skipped; placeholders in `settings.gradle.kts` / `gradle-wrapper.properties` replaced with `file:` URIs of the real templates folder ✓
- Tests: 300 pass (40 s); most installer tests use `without("android-offline")`; one full install asserts the bundle and the replaced URIs; deliberate break (no replacement) turned that test red ✓
- Station simulation on Atlas code: jshell `BundledTemplates.fromClasspath().install(...)` into a fresh folder → copied `mobilna` built `assembleDebug testDebugUnitTest` with an **empty** `GRADLE_USER_HOME` and `--offline` ✓
- Known limits (documented): Atlas grows by ~260 MB; first start copies it once; lint and Android Studio extras beyond Gradle build are not pre-fetched (manual test covers Studio sync); emulator system image API 36 is station environment.
