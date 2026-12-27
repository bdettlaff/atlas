# FR-008 JavaFX project Implementation Plan

## Overview

Make "Utwórz projekt — część desktopowa" (PRD FR-008) create `<working>\<desktop project name>` as an exact copy of `<templates>\desktopowa`, using the copy path FR-017 built for the console part. The template is self-contained (user decision): an IntelliJ project with JavaFX 21.0.13 Windows jars (natives included) in `lib\`, so stations need neither internet nor a Maven/Gradle cache.

## Current State Analysis

- `ProjectCreateStep.run` switches on the part: CONSOLE → `copyTemplate(part, paths)`; DESKTOP, MOBILE, WEB → "nie jest jeszcze zaimplementowane" (`src/main/java/pl/atlas/steps/ProjectCreateStep.java:70-73`). `copyTemplate` is already part-generic (template = `templates\<displayName>`, messages use `displayName()`).
- `PROJECT_CREATE` is registered in `App` (FR-017); `ProjectDeleteStep` already handles every part.
- Template prepared on 2026-12-25 at `C:\AtlasSzablony\desktopowa` (9 MB): `src\Main.java` (JavaFX Application), `desktop.iml`, `.idea\libraries\javafx.xml`, `.idea\runConfigurations\Main.xml` (`--module-path "$PROJECT_DIR$/lib" --add-modules javafx.controls,javafx.fxml`), `lib\javafx-{base,graphics,controls,fxml}-21.0.13-win.jar`; compiles with the station's JDK 21 `javac` alone.

## Desired End State

- INF.04 with the desktop part: `<working>\<name>` (default `desktop`) is an exact copy of the desktop template and opens/runs in IntelliJ offline; the step shows OK.
- Mobile and web parts still end "nie jest jeszcze zaimplementowane".

## What We're NOT Doing

- No renaming inside files; no Maven/Gradle; no build verification (FR-011).
- No versioning or packaging of the templates with the installer (separate decision).

## Phase 1: Desktop part

### Changes Required:

#### 1. Enable the desktop part

**File**: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`

**Intent**: Desktop uses the same safe copy as console.

**Contract**: `case CONSOLE, DESKTOP -> copyTemplate(part, paths)`; MOBILE, WEB keep the not-implemented error; class Javadoc updated.

#### 2. Tests

**File**: `src/test/java/pl/atlas/steps/ProjectCreateStepTest.java`

**Intent**: Pin the desktop copy and the remaining not-implemented parts.

**Contract**: desktop project (template `desktopowa` with `src\Main.java`, `lib\*.jar` bytes, `.idea\libraries\javafx.xml`) is an exact copy at `<working>\desktop`; custom desktop name used; empty desktop template → "Szablon części desktopowa jest pusty (…)"; the not-implemented test covers only MOBILE and WEB.

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`

#### Manual Verification:

- INF.04 desktop part: delete and create OK; `Desktop\desktop` opens in IntelliJ and the "Main" run configuration shows the JavaFX window with the internet disconnected

## References

- PRD: `context/foundation/prd.md` (FR-008, open question 3)
- FR-017 plan: `context/archive/2026-12-25-fr-017-console-project/plan.md`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Desktop part

#### Automated

- [x] 1.1 All unit tests pass: `mvn -q test` — b8b91f7

#### Manual

- [x] 1.2 Desktop part: delete and create OK; Desktop\desktop runs the JavaFX window in IntelliJ offline — 40d4c26
