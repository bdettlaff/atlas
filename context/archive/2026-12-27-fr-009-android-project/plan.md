# FR-009 Android Project Implementation Plan

## Overview

"Utwórz projekt — część mobilna" creates `<working>\<mobile name>` as an exact copy of `<templates>\mobilna`: a Java Android project equivalent to Android Studio's "Empty Views Activity" wizard (XML layouts, no Jetpack Compose — forbidden by CKE), targeting Android 16 "Baklava" (API 36). The template ships inside Atlas like the other templates (FR-022/FR-023).

## Current State Analysis

- `ProjectCreateStep.run`: CONSOLE/WEB/DESKTOP copy their templates; MOBILE throws "Tworzenie projektu dla części mobilna nie jest jeszcze zaimplementowane" (`src/main/java/pl/atlas/steps/ProjectCreateStep.java`).
- `BundledTemplates.UNITS` = konsolowa, desktopowa/javafx, desktopowa/swing, webowa, bootstrap; the build generates `atlas-templates/index.txt`; resources keep dotfiles (`addDefaultExcludes=false`) (`pom.xml`).
- This machine: Android Studio 2025.1 (build AI-251), JBR at `C:\Program Files\Android\Android Studio\jbr`, SDK at `C:\AndroidStudio` with `platforms\android-36` and build-tools 35/36; Gradle 8.13 wrapper and AGP 8.12.3 in `~/.gradle`; wizard project `~/AndroidStudioProjects/MyApplication` provides the wrapper (`gradle-wrapper.jar`, scripts) and launcher icons.
- PRD FR-009 (`context/foundation/prd.md:87`): the Gradle cache of account "egzamin" is prepared once by an online build; Android Studio and SDK are already on the station (Non-Goal).

## Desired End State

- INF.04 mobile part: delete and create OK; `Desktop\mobile` opens in Android Studio, Studio writes `local.properties` with the station's SDK, Gradle sync and "Run" on an API 36 emulator show "Hello World!"; with the Gradle cache prepared, it builds with no internet.
- Fresh templates folder → `mobilna` installed on start; a filled `mobilna` is never touched.

## What We're NOT Doing

- No Kotlin, no Compose; no renaming of package/applicationId/project name (copy as-is, like the other parts).
- No `local.properties` in the template (Studio creates it from its own SDK setting).
- No bundling of the Gradle cache (hundreds of MB, per account) and no automated cache preparation; no FR-011 build verification.

## Phase 1: Mobile template and create step

### Changes Required:

#### 1. Template resources

**Folder**: `src/main/resources/atlas-templates/mobilna/`

**Contract**: root `settings.gradle.kts` (`rootProject.name = "mobile"`, google/mavenCentral repos), `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml` (AGP 8.12.3; appcompat, material, activity, constraintlayout, junit, ext-junit, espresso-core), wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle-wrapper.properties` → Gradle 8.13), `.gitignore`; `app/build.gradle.kts` (namespace/applicationId `com.example.mobile`, compileSdk/targetSdk 36, minSdk 24, Java 11), `app/proguard-rules.pro`, `app/.gitignore`, `AndroidManifest.xml`, `MainActivity.java` (EdgeToEdge + insets), `activity_main.xml` (ConstraintLayout + "Hello World!"), values/values-night themes (Material3 DayNight NoActionBar), colors, strings, xml backup/data-extraction rules, launcher icons (from the wizard project), `ExampleUnitTest.java`, `ExampleInstrumentedTest.java`.

#### 2. Installer unit

**File**: `src/main/java/pl/atlas/steps/BundledTemplates.java`

**Contract**: `UNITS` adds `mobilna`; Javadoc mentions the Android template.

#### 3. Create step

**File**: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`

**Contract**: MOBILE → `copyTemplate(part, <templates>\mobilna, "mobilna", paths)`; the not-implemented branch is removed (every part is generated); Javadoc mentions FR-009.

#### 4. Tests

**Files**: `src/test/java/pl/atlas/steps/ProjectCreateStepTest.java`, `src/test/java/pl/atlas/steps/BundledTemplatesTest.java`

**Contract**: mobile project is an exact copy of `mobilna` (incl. a binary wrapper jar), custom mobile name used, empty `mobilna` → "Szablon części mobilna jest pusty (…)"; the not-implemented test is removed; bundled index contains `mobilna/app/src/main/java/com/example/mobile/MainActivity.java`, `mobilna/gradle/wrapper/gradle-wrapper.jar`, no `local.properties`, no `.kt` file; installed list covers six units.

#### 5. PRD

**File**: `context/foundation/prd.md`

**Contract**: FR-009 note: Java + XML views (Compose forbidden by CKE), API 36 (Android 16), AGP 8.12.3 / Gradle 8.13, no `local.properties`, template bundled; FR-022 lists the mobile template.

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`
- The template builds: in a copy with `local.properties` → `C:\AndroidStudio`, `gradlew.bat assembleDebug` (JBR) succeeds, then `gradlew.bat clean assembleDebug --offline` succeeds

#### Manual Verification:

- INF.04 mobile part: delete and create OK; `Desktop\mobile` opens in Android Studio, syncs, and runs "Hello World!" on an emulator (internet off after the first sync)

## Phase 2: Fully offline Android (user feedback after Phase 1)

### Overview

User feedback: GridLayout must be a default dependency, and stations **never** have internet — an empty Gradle home must be enough. Phase 1's offline check reused this machine's filled `~/.gradle`, so it proved nothing for a station. Spike (2026-12-27): a fresh project copy with an **empty** `GRADLE_USER_HOME` and `--offline` built `assembleDebug assembleDebugAndroidTest testDebugUnitTest` using only (a) a local Maven repository converted from an isolated Gradle cache (553 files, 121 MB; files renamed to the `url` of their Gradle Module Metadata entry, e.g. `graphics-shapes-release.aar` → `graphics-shapes-android-1.0.1.aar`) and (b) `gradle-8.13-bin.zip` (137 MB, sha256 `20f1b117…ed78`) referenced by a `file:` `distributionUrl`. AAPT2 fails under very long paths, so the preparation runs in a short temp folder.

### Changes Required:

#### 1. GridLayout

**Files**: `atlas-templates/mobilna/gradle/libs.versions.toml`, `app/build.gradle.kts`

**Contract**: `androidx.gridlayout:gridlayout:1.1.0` as `implementation(libs.gridlayout)`.

#### 2. Offline bundle preparation (one-time, build machine)

**File**: `tools/prepare_android_offline.py` (new), `.gitignore`

**Contract**: run with Python 3 on a machine with internet, Android SDK and Android Studio's JBR; copies the `mobilna` template into a short temp folder, builds it (`assembleDebug assembleDebugAndroidTest testDebugUnitTest`) with an isolated Gradle home, converts `caches/modules-2/files-2.1` into Maven layout (+ module-metadata `url` renames), downloads `gradle-8.13-bin.zip` and verifies its published sha256, writes `offline/android/{repo/, gradle-8.13-bin.zip}` (gitignored); arguments for SDK/JBR paths with this machine's defaults.

#### 3. Build packaging

**File**: `pom.xml`

**Contract**: copy `offline/android` into `atlas-templates/android-offline` at `process-resources`; fail the build with a message pointing to the script when `offline/android/gradle-8.13-bin.zip` is missing.

#### 4. Installer

**File**: `src/main/java/pl/atlas/steps/BundledTemplates.java`

**Contract**: `UNITS` adds `android-offline` (before `mobilna`); units with no bundled file are skipped; when writing `mobilna`, the placeholders `@ATLAS_ANDROID_REPO@` and `@ATLAS_GRADLE_DIST@` in text files are replaced with the `file:` URIs of `<real templates>\android-offline\repo` and `…\gradle-8.13-bin.zip`.

#### 5. Template placeholders

**Files**: `atlas-templates/mobilna/settings.gradle.kts`, `gradle/wrapper/gradle-wrapper.properties`

**Contract**: `maven { url = uri("@ATLAS_ANDROID_REPO@") }` first in both repository blocks; `distributionUrl=@ATLAS_GRADLE_DIST@`.

#### 6. Tests and docs

**Files**: `BundledTemplatesTest.java`, `README.md`, `context/foundation/prd.md`

**Contract**: full install contains `android-offline/gradle-8.13-bin.zip`, a repo artifact (`androidx/gridlayout/gridlayout/1.1.0/…`), and the installed `mobilna` files carry the real URIs (no `@ATLAS_`); other installer tests use a subset without `android-offline` (speed); a unit without bundled files is skipped. README: one-time `py tools\prepare_android_offline.py`. PRD FR-009: no internet at all on the station; Android offline bundle shipped; amends the earlier "jednorazowy build online".

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`
- Station simulation: the installed `mobilna` (from a fresh install) copied to a short path builds `assembleDebug` with an empty `GRADLE_USER_HOME` and `--offline`

#### Manual Verification:

- Internet off from the start: fresh `C:\AtlasSzablony`, INF.04 mobile part, open `Desktop\mobile` in Android Studio → sync OK, GridLayout usable in a layout, Run shows "Hello World!"

## References

- PRD FR-009; FR-022/FR-023 archived plans (bundling); wizard project `~/AndroidStudioProjects/MyApplication`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Mobile template and create step

#### Automated

- [x] 1.1 All unit tests pass: `mvn -q test` — d534f74
- [x] 1.2 The template builds online and offline — d534f74

#### Manual

- [x] 1.3 Mobile part: create OK; Desktop\mobile syncs and runs in Android Studio — manual OK

### Phase 2: Fully offline Android (user feedback after Phase 1)

#### Automated

- [x] 2.1 All unit tests pass: `mvn -q test` — 13ddcea
- [x] 2.2 Station simulation builds offline with an empty Gradle home — 13ddcea

#### Manual

- [x] 2.3 Internet off from the start: mobile project syncs, GridLayout usable, runs — manual OK
