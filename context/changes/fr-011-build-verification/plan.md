# FR-011 Build Verification Implementation Plan

## Overview

After each INF.04 project is created, a new step "Sprawdź build — część …" proves it builds on this station with no internet, using the station's own tools, and leaves nothing behind in the student's project. The report then shows OK, or the error with the build's last line. A checkbox "Sprawdź, czy projekty się budują" (on by default, remembered) turns the steps on or off, because the Android build adds a minute or two.

## Current State Analysis

- Plan per part: delete, then one create per technology (`PreparationPlanner`, FR-025); `PreparationStep` carries toolkit/backend/variantFolder only for create steps; handlers registered per `StepKind` in `App`.
- `CommandRunner` runs a program without a shell (no working directory or environment).
- Atlas runs on a full JDK 21 (FR-019/FR-024), so `javac` and a JVM for Gradle are always at `java.home`.
- Android SDK location on this machine is only in Android Studio's `%APPDATA%\Google\AndroidStudio2025.1.2\options\android.sdk.path.xml` (`androidSdkAbsolutePath`); `ANDROID_HOME` is unset, `%LOCALAPPDATA%\Android\Sdk` absent.

## Desired End State

- With the option on, every created project has its verify step right after its create step; each passes on a prepared station; nothing is added to the project folder.

## What We're NOT Doing

- No running of apps or emulators; no IntelliJ/Android Studio involvement; no verification of INF.03 steps.

## Phase 1: Verify steps

### Changes Required:

#### 1. Domain

**Files**: `StepKind.java`, `PreparationStep.java`, `PreparationPlanner.java`

**Contract**: `PROJECT_VERIFY("project-verify", perPart)`; toolkit/backend/variantFolder rules apply to create and verify steps alike; `PreparationStep.projectVerify(create)` copies a create step's part and technology ("Sprawdź build — część desktopowa (Swing)"); `plan(exam, parts, toolkits, backends, verify)` adds the verify step after each create when `verify`; shorter forms = no verify.

#### 2. Verify handler

**Files**: `steps/ProjectVerifyStep.java` (new), `steps/AndroidSdk.java` (new), `App.java`

**Contract**: project folder = the create step's folder (`<name>` or `<name>-<technology>`), must be an existing real directory (not a link). Per type, commands through `CommandRunner` (Polish error with the last output line on a non-zero exit):
- console, desktop Swing: `<java.home>\bin\javac -d <temp> <all src\**\*.java>`; desktop JavaFX: adds `-cp <project>\lib\*`.
- mobile: copy to a short temp folder, write `local.properties` (`sdk.dir` from `AndroidSdk`), run `<java.home>\bin\java -cp gradle\wrapper\gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain -p <copy> --offline --no-daemon assembleDebug`; no SDK found → "Nie znaleziono Android SDK…".
- web frontend: `node <project>\node_modules\vite\bin\vite.js build <project> --outDir <temp> --emptyOutDir --logLevel error`.
- Node backend: `node -e <load express, underscore, sqlite3 via createRequire and open an in-memory database> <project>\index.js`.
- Django: `<project>\.venv\Scripts\python.exe -B <project>\manage.py check`.
Temp folders are deleted afterwards (best effort). `AndroidSdk`: `ANDROID_HOME`, `ANDROID_SDK_ROOT`, the newest `%APPDATA%\Google\AndroidStudio*\options\android.sdk.path.xml`, `%LOCALAPPDATA%\Android\Sdk` — first existing folder with `platforms`.

#### 3. UI and preferences

**Files**: `MainController.java`, `main.fxml`, `UiPreferences.java`

**Contract**: checkbox "Sprawdź, czy projekty się budują (offline)" under the parts, saved as `verify.builds` (default on), disabled while running.

#### 4. Tests and docs

**Files**: planner/step/preferences tests, `ProjectVerifyStepTest`, `AndroidSdkTest`; `README.md`, `context/foundation/prd.md`

**Contract**: commands per type (fake runner), temp cleanup, missing project/SDK/link errors, SDK lookup order; PRD FR-011 note.

### Success Criteria:

#### Automated Verification:

- `mvn -q test` passes
- Real run on this machine from the app folder: all parts (both technologies) created and verified OK; project folders unchanged by verification

#### Manual Verification:

- Atlas.exe, INF.04 all parts, option on: every "Sprawdź build" OK; option off: no verify steps; option remembered

## References

- PRD FR-011; archived FR-009, FR-010, FR-024, FR-025

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Verify steps

#### Automated

- [x] 1.1 Unit tests pass — 393ff93
- [x] 1.2 Real run from the app folder: every project verifies OK and stays unchanged — 393ff93

#### Manual

- [x] 1.3 Atlas.exe: verify steps OK, option off works, option remembered — manual OK
