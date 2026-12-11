# FR-014 Path settings Implementation Plan

## Overview

Give each station configurable paths — XAMPP, screenshots folder, templates folder, working folder (PRD FR-014) — with defaults, stored on the station, and reject dangerous paths. This is the safety layer every deleting step (FR-005/006/007/015) will rely on: nothing outside the configured folders may be deleted, and templates/offline caches must never be touched (PRD Guardrails). Invalid settings block "Przygotuj". Steps do not use the paths yet.

## Current State Analysis

- Only persisted data today: `%PROGRAMDATA%\Atlas\security.properties` (`src/main/java/pl/atlas/security/SecurityStore.java`, `createDefault()`, atomic temp-file write + `Files.move`).
- Main screen (`src/main/java/pl/atlas/MainController.java`, `src/main/resources/pl/atlas/main.fxml`) has exam/part selection, step list, "Przygotuj" (enabled when the plan is non-empty and nothing runs), a `messageLabel`, and runs the plan in a background `Task`; `preparationRunning` flag shared with `App`.
- `App.createController` (`src/main/java/pl/atlas/App.java`) injects services into controllers; `App.setRoot(fxml)` switches views.
- Students use the same Windows account as Atlas → the settings file can be edited by them; validation must happen on load and before each run, not only in the settings screen.
- PRD Open Question 5 (list of dangerous paths) is resolved by this plan.
- `mvn` = IntelliJ's bundled Maven with JDK 21:
  `JAVA_HOME="C:/Users/bartl/.jdks/ms-21.0.10" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4.1/plugins/maven/lib/maven3/bin/mvn.cmd"`

## Desired End State

- Defaults on a fresh station: XAMPP `C:\xampp`; screenshots `%USERPROFILE%\Desktop\screeny`; working folder `%USERPROFILE%\Desktop`; templates `C:\AtlasSzablony` (containing `konsolowa\`, `desktopowa\`, `mobilna\`, `webowa\`, `bootstrap\`).
- Main screen has an "Ustawienia" button (disabled while running) opening a settings screen with the four paths, "Wybierz…" for each, "Przywróć domyślne", "Zapisz" and "Wróć". "Zapisz" saves only when all rules pass, otherwise lists the reasons.
- If stored settings are invalid (on opening the main screen or right before a run), "Przygotuj" is disabled and the main screen shows "Nieprawidłowe ustawienia: <powód> — popraw w Ustawieniach"; a run never starts on invalid settings.
- Rules (exact):
  - **Absolute**: every path must be absolute.
  - **System locations**: a path is rejected if it is a drive root; if it equals or contains any protected location — `%WINDIR%`, `%ProgramFiles%`, `%ProgramFiles(x86)%`, `%PROGRAMDATA%`, the profiles root (parent of `%USERPROFILE%`), `%USERPROFILE%`, `%USERPROFILE%\AppData`, `%USERPROFILE%\.gradle`, `%USERPROFILE%\.m2`, `%USERPROFILE%\.android`, `%PROGRAMDATA%\Atlas`; or if it lies inside `%WINDIR%`, either Program Files, `%USERPROFILE%\AppData`, `.gradle`, `.m2`, `.android` or `%PROGRAMDATA%\Atlas`.
  - **Overlaps**: templates and XAMPP must not equal, contain or lie inside any other configured path; the screenshots folder may lie inside the working folder but must not equal it or contain it.
  - **Existence**: XAMPP and templates folders must exist; templates must contain all five subfolders; screenshots and working folders may be missing (created later by steps).

### Key Discoveries:

- Reuse the atomic-write approach of `SecurityStore.writeAtomically` (temp file in the same directory, then move) for `settings.properties`.
- Path comparison on Windows: `WindowsPath.equals/startsWith` are case-insensitive; compare `toAbsolutePath().normalize()` forms.

## What We're NOT Doing

- No project names (FR-013) — a later change; it must add the rule "screenshots folder name ≠ any project folder name" when names exist.
- No step handlers using the paths (FR-005/006/007/015 come next); handlers will receive `StationPaths` then.
- No network-path restriction (UNC/mapped drives allowed — not chosen).
- No resolving of junctions/symlinks/OneDrive redirection (`toRealPath`) — see risks.
- No per-user settings; one file per station in `%PROGRAMDATA%\Atlas\`.

## Implementation Approach

A JavaFX-free `pl.atlas.settings` package: `SystemLocations` (protected locations from environment variables, injectable), `StationPaths` (record + defaults), `PathValidator` (rules → list of Polish messages), `SettingsStore` (load/save). JUnit tests use a temp directory as a fake system. The UI adds a settings view and gates "Przygotuj" on `PathValidator` results.

## Critical Implementation Details

- **State sequencing**: re-validate settings on the FX thread immediately before `preparationRunning` is set in `startRun`; if invalid, do not start and show the message. A file edited between opening the screen and clicking Przygotuj must still be caught.
- **Fail closed**: an unreadable/corrupt `settings.properties` (or a missing/blank key) must count as invalid with a message — never silently fall back to defaults for a file that exists. A *missing* file means "use defaults".

## Phase 1: Settings model & rules (no UI)

### Overview

Paths, defaults, validation rules and storage, fully unit-tested.

### Changes Required:

#### 1. Protected system locations

**File**: `src/main/java/pl/atlas/settings/SystemLocations.java`

**Intent**: One injectable source for the Windows locations the rules protect, so tests can use a fake tree.

**Contract**: `record SystemLocations(Path userProfile, Path windows, Path programFiles, Path programFilesX86, Path programData)` with `static SystemLocations fromEnvironment()` (env vars `USERPROFILE`, `WINDIR`, `ProgramFiles`, `ProgramFiles(x86)`, `PROGRAMDATA`, with `C:\...` fallbacks), plus derived accessors for the profiles root, AppData, `.gradle`, `.m2`, `.android`, `programData/Atlas`.

#### 2. Paths and defaults

**File**: `src/main/java/pl/atlas/settings/StationPaths.java`

**Intent**: The four configured paths as one value, with defaults.

**Contract**: `record StationPaths(Path xampp, Path screenshots, Path templates, Path working)` (non-null); `static StationPaths defaults(SystemLocations)` → `C:\xampp`, `<profile>\Desktop\screeny`, `C:\AtlasSzablony`, `<profile>\Desktop`. Constant list of required template subfolders: `konsolowa`, `desktopowa`, `mobilna`, `webowa`, `bootstrap`.

#### 3. Validator

**File**: `src/main/java/pl/atlas/settings/PathValidator.java`

**Intent**: The single source of the dangerous-path, overlap and existence rules.

**Contract**: `PathValidator(SystemLocations)`; `List<String> validate(StationPaths)` → empty when valid, otherwise Polish messages naming the field ("Folder ze screenami", "Folder roboczy", "Folder szablonów", "Folder XAMPP") and the reason (e.g. "Folder roboczy: ścieżka systemowa (C:\Windows) jest niedozwolona", "Folder szablonów nie może leżeć w folderze roboczym", "Folder szablonów: brak podfolderu „mobilna”"). Rules exactly as in Desired End State. Comparison on normalized absolute paths.

#### 4. Store

**File**: `src/main/java/pl/atlas/settings/SettingsStore.java`

**Intent**: Persist paths per station.

**Contract**: `SettingsStore(Path file, SystemLocations)`; `static SettingsStore createDefault()` → `%PROGRAMDATA%\Atlas\settings.properties`. `LoadResult load()` → missing file ⇒ defaults; existing file ⇒ parsed paths, or an error message ("Plik ustawień jest uszkodzony" / missing key) when unreadable or incomplete. `void save(StationPaths)` → atomic write (temp file + move, replacing). Keys: `version=1`, `path.xampp`, `path.screenshots`, `path.templates`, `path.working`.

#### 5. Unit tests

**Files**: `src/test/java/pl/atlas/settings/{PathValidatorTest,SettingsStoreTest}.java`

**Intent**: Pin every rule and the storage behaviour.

**Contract**: fake `SystemLocations` rooted in `@TempDir`. Validator: valid defaults-like layout passes; drive root rejected; each protected location rejected when equal; a path containing a protected location (e.g. the profile root, profiles root) rejected; paths inside Windows/AppData/.gradle/ProgramData\Atlas rejected; Desktop allowed; templates inside working folder rejected; working inside templates rejected; XAMPP equal to working rejected; screenshots inside working allowed; screenshots equal to working rejected; working inside screenshots rejected; missing XAMPP / templates / any template subfolder rejected; missing screenshots/working allowed; relative path rejected. Store: missing file → defaults; save then load round-trip; corrupt/incomplete file → error, not defaults.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms the protected-location list, overlap rules and error messages match the decisions

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Settings screen & gating

### Overview

Settings view, navigation, and blocking "Przygotuj" on invalid settings.

### Changes Required:

#### 1. Wiring

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Create the settings services once and inject them.

**Contract**: `App` builds `SettingsStore.createDefault()` and `new PathValidator(SystemLocations.fromEnvironment())`; `createController` passes them to `MainController` (in addition to runner and running flag) and to the new `SettingsController`.

#### 2. Settings view

**Files**: `src/main/resources/pl/atlas/settings.fxml`, `src/main/java/pl/atlas/SettingsController.java`

**Intent**: Let the teacher view, change, reset and save the four paths.

**Contract**: heading "Ustawienia ścieżek"; four rows (label, `TextField`, "Wybierz…" opening a `DirectoryChooser` starting at the current value if it exists); buttons "Przywróć domyślne" (fills defaults, does not save), "Zapisz" (validates; on errors shows them in an error label and does not save; on success saves, shows "Zapisano" and stays), "Wróć" (`App.setRoot("main")`, unsaved edits discarded). On open: fields filled from `load()`; if load fails, show its message and fill defaults. A save failure (IOException) shows "Nie udało się zapisać ustawień: <powód>".

#### 3. Main screen gating

**Files**: `src/main/java/pl/atlas/MainController.java`, `src/main/resources/pl/atlas/main.fxml`

**Intent**: Never run on invalid settings, and show why.

**Contract**: "Ustawienia" button (disabled while running) → `App.setRoot("settings")`. On `initialize()` and in `refresh()`, compute settings validity (load + validate); when invalid, `prepareButton` disabled and a `settingsLabel` shows "Nieprawidłowe ustawienia: <first reason> — popraw w Ustawieniach". In `prepare()`, after confirmation and before `startRun`, re-load + re-validate; if invalid, show the message and do not run.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- "Ustawienia" opens the settings screen with the current paths; "Wróć" returns to the main screen
- Saving `C:\` (or `C:\Windows`) as the working folder is refused with a clear reason
- Saving templates inside the working folder is refused; screenshots inside the working folder is accepted
- With a templates folder missing a subfolder, saving is refused naming the subfolder
- After making the stored settings invalid (e.g. deleting the templates folder or editing `settings.properties`), the main screen shows "Nieprawidłowe ustawienia: …" and Przygotuj is disabled; fixing the settings re-enables it
- "Przywróć domyślne" fills the default paths without saving

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `PathValidator` rule table on a fake system tree; `SettingsStore` load/save/corruption.

### Integration Tests:

- None automated (JavaFX UI).

### Manual Testing Steps:

1. Create `C:\AtlasSzablony\{konsolowa,desktopowa,mobilna,webowa,bootstrap}` (empty folders are enough) and make sure `C:\xampp` exists, or point the settings at existing folders.
2. `mvn javafx:run`, unlock, open Ustawienia, try the refused/accepted cases above, save valid settings.
3. Break the stored settings and confirm Przygotuj is blocked with the reason.

## Performance Considerations

Validation touches only a few `Files.exists` calls; run it on the FX thread.

## Migration Notes

None — new file `%PROGRAMDATA%\Atlas\settings.properties`; absence means defaults.

## References

- PRD: `context/foundation/prd.md` (FR-014, Guardrails, Open Question 5)
- Storage pattern: `src/main/java/pl/atlas/security/SecurityStore.java`
- Prior change: `context/archive/2026-12-11-fr-004-prepare-confirm/` (Przygotuj, running flag)

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Settings model & rules (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — cf3b963
- [x] 1.2 All unit tests pass: `mvn -q test` — cf3b963

#### Manual

- [x] 1.3 Reviewer confirms the protected-location list, overlap rules and error messages match the decisions — cf3b963

### Phase 2: Settings screen & gating

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 913cd8d

#### Manual

- [x] 2.2 Ustawienia opens with current paths; Wróć returns to the main screen — 913cd8d
- [x] 2.3 C:\ or C:\Windows as working folder is refused with a reason — 913cd8d
- [x] 2.4 Templates inside working folder refused; screenshots inside working folder accepted — 913cd8d
- [x] 2.5 Templates folder missing a subfolder is refused naming it — 913cd8d
- [x] 2.6 Invalid stored settings block Przygotuj with the reason; fixing re-enables it — 913cd8d
- [x] 2.7 Przywróć domyślne fills defaults without saving — 913cd8d
