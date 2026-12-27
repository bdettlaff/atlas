# FR-022 Bundled Templates Implementation Plan

## Overview

The console and desktop (JavaFX, Swing) templates ship inside Atlas. On every start Atlas installs each bundled template into the configured templates folder where that template is missing or holds no file, and creates the template subfolders the settings require. A teacher's own template (any file present) is never touched, so on a new station the templates simply appear with the first run.

## Current State Analysis

- Templates live only on this machine (`C:\AtlasSzablony\konsolowa`, `desktopowa\javafx`, `desktopowa\swing`); `mobilna`, `webowa`, `bootstrap` are empty folders.
- `PathValidator.validate` requires the templates folder and every `StationPaths.TEMPLATE_SUBFOLDERS` entry to exist (`src/main/java/pl/atlas/settings/PathValidator.java:93-103`); its field and overlap rules (`checkField`, `checkOverlap`) are private.
- `App.start` builds `SettingsStore`, `PathValidator` and shows setup/lock (`src/main/java/pl/atlas/App.java`).
- `SafeFiles` offers `realDirectoryUnlessLink`, `isLink`, `deleteTree`, `containsRegularFile` (`src/main/java/pl/atlas/steps/SafeFiles.java`); create steps use the `.atlas-nowy` copy-then-move pattern (`ProjectCreateStep`).
- JavaFX `-win` jars 21.0.13 are in the local Maven repository; `.gitignore` ignores `*.iml`, `.idea/modules.xml`, `.idea/libraries/` at any depth.
- Atlas runs as a named module (`module-info.java`); resources under a directory that is not a valid package name are not encapsulated.

## Desired End State

- Fresh station (no `C:\AtlasSzablony`): first start creates it with `konsolowa`, `desktopowa\javafx`, `desktopowa\swing` filled and `mobilna`, `webowa`, `bootstrap` empty; the settings screen shows no template errors; console/desktop preparation works.
- A template folder with any file → left exactly as is; an empty one → filled; re-start → nothing written.
- Unsafe templates path (system location, overlapping another folder, relative) or a link on the way → nothing written; Atlas starts normally and the settings check reports as before.

## What We're NOT Doing

- No bundled mobile, web or bootstrap content (empty folders only).
- No overwriting or updating of existing templates (no versioning).
- No UI for the install result (stderr only; the existing settings check and step errors surface problems).
- No installer/jpackage work.

## Phase 1: Bundled resources and installer

### Changes Required:

#### 1. Template resources

**Folder**: `src/main/resources/atlas-templates/` (new; not a package name, so not encapsulated)

**Intent**: Ship the three templates.

**Contract**: `konsolowa/…`, `desktopowa/javafx/…` (without `lib`), `desktopowa/swing/…` — same files as `C:\AtlasSzablony`; `index.txt` lists every file path relative to `atlas-templates`, one per line, including the four `desktopowa/javafx/lib/javafx-*-21.0.13-win.jar`. A nested `.gitignore` re-includes `.iml`, `.idea/modules.xml`, `.idea/libraries/` for this folder.

#### 2. Build copies the JavaFX jars

**File**: `pom.xml`

**Contract**: `maven-dependency-plugin` `copy` at `generate-resources`: `org.openjfx:javafx-{base,graphics,controls,fxml}:21.0.13:jar:win` into `${project.build.outputDirectory}/atlas-templates/desktopowa/javafx/lib`.

#### 3. Installer

**File**: `src/main/java/pl/atlas/steps/BundledTemplates.java` (new)

**Intent**: Install missing templates safely.

**Contract**: `BundledTemplates.fromClasspath()` reads the index; `Result install(Path templatesRoot)` — `record Result(List<String> installed, List<String> errors)`. Creates the root (missing parents too); root that is a link → error, nothing written. Each `TEMPLATE_SUBFOLDERS` entry: link → error; else created if missing. Units `konsolowa`, `desktopowa/javafx`, `desktopowa/swing`: link → error; any regular file inside → skipped; else written into `<unit>.atlas-nowy` (deleted first), the empty target deleted, the fresh copy moved into place; failure → that unit's error, its fresh copy removed. Missing resource → `IOException`.

#### 4. Safe-location check

**File**: `src/main/java/pl/atlas/settings/PathValidator.java`

**Contract**: `public List<String> validateTemplatesLocation(StationPaths paths)` — the TEMPLATES field rules and its overlaps with XAMPP, screenshots and working (as in `validate`), without the existence checks.

#### 5. Start-up wiring

**File**: `src/main/java/pl/atlas/App.java`

**Contract**: after creating `SettingsStore`/`PathValidator`: load settings; if loaded and `validateTemplatesLocation` is empty → `BundledTemplates.fromClasspath().install(templates)`; errors/exceptions printed to stderr, start continues.

#### 6. Tests

**Files**: `src/test/java/pl/atlas/steps/BundledTemplatesTest.java`, `src/test/java/pl/atlas/settings/PathValidatorTest.java`

**Contract**: every index entry is a resource and lies in a unit; empty root → all units installed byte-identical to the resources, all subfolders exist, no `.atlas-nowy` left; second run installs nothing; a unit with a teacher's file is untouched; an empty unit folder (only empty dirs) is filled; missing root parents created; root that is a junction/link → error, target untouched; `validateTemplatesLocation` rejects a system path and overlap with working, ignores a missing folder.

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`
- Template sources tracked by git: `git ls-files src/main/resources/atlas-templates` lists the `.iml`, `.idea/modules.xml` and `.idea/libraries/javafx.xml` files

#### Manual Verification:

- Rename `C:\AtlasSzablony` to `C:\AtlasSzablony-stary`, start Atlas: `C:\AtlasSzablony` appears with the three templates and empty `mobilna`, `webowa`, `bootstrap`; INF.04 console + desktop (Swing, then JavaFX) prepare OK and run in IntelliJ
- Put a file into a template (e.g. `konsolowa\notatka.txt`), restart: the template is unchanged

## Phase 2: PRD

### Changes Required:

#### 1. PRD

**File**: `context/foundation/prd.md`

**Contract**: FR-022 "Aplikacja przy uruchomieniu tworzy folder szablonów z wbudowanymi szablonami części konsolowej i desktopowej (JavaFX, Swing) tam, gdzie ich brakuje; istniejące szablony nauczyciela nie są zmieniane. Priority: must-have".

### Success Criteria:

#### Automated Verification:

- PRD contains FR-022: `grep -n "FR-022" context/foundation/prd.md`

## References

- FR-020: `context/archive/2026-12-27-fr-020-desktop-toolkit/plan.md`
- Code: `src/main/java/pl/atlas/App.java`, `src/main/java/pl/atlas/settings/PathValidator.java`, `src/main/java/pl/atlas/steps/SafeFiles.java`, `pom.xml`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Bundled resources and installer

#### Automated

- [x] 1.1 All unit tests pass: `mvn -q test` — 822aad4
- [x] 1.2 Template sources tracked by git — 822aad4

#### Manual

- [x] 1.3 Fresh templates folder appears on start; console + desktop (Swing, JavaFX) prepare and run — 822aad4
- [x] 1.4 A template with a teacher's file is unchanged after restart — 822aad4

### Phase 2: PRD

#### Automated

- [x] 2.1 PRD contains FR-022 — 1206d57
