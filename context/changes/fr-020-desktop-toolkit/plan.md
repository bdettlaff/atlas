# FR-020 Desktop Toolkit Implementation Plan

## Overview

The INF.04 candidate chooses the desktop technology. Before preparing a station the teacher picks **JavaFX** or **Swing** for the desktop part; "Utwórz projekt — część desktopowa" then copies the matching self-contained template (`<templates>\desktopowa\javafx` or `<templates>\desktopowa\swing`) to `<working>\<desktop name>`, offline as before.

## Current State Analysis

- `ProjectCreateStep.run` copies `<templates>\<part.displayName()>` unchanged for `CONSOLE, DESKTOP` (`src/main/java/pl/atlas/steps/ProjectCreateStep.java:69-72`); `copyTemplate` derives the template folder and every error message from the part label (`:76-88`).
- A handler receives only `(PreparationStep, StationPaths)` (`StepHandler`), so the choice must travel in the step. `PreparationStep(kind, part, label)` validates `kind.perPart() == part.isPresent()` (`PreparationStep.java:21-29`); `projectCreate(part)` builds the label "Utwórz projekt — część <x>" (`:36-39`); `id()` is `project-create:<part>` (`:42-44`).
- `PreparationPlanner.plan(exam, parts)` (`PreparationPlanner.java:39-56`) is called by `MainController.refresh` (`MainController.java:153`) and by tests; the IntelliJ JDK step already covers the desktop part (FR-019).
- Main screen: `partsBox` with four checkboxes (`main.fxml:26-37`), wired in `MainController.initialize` (`:107-121`); `setControlsDisabled` disables them during a run (`:313-318`); `confirmationText` lists the parts (`:221-231`).
- `StationPaths.TEMPLATE_SUBFOLDERS` requires `desktopowa` under the templates root (`StationPaths.java:14-15`), checked by `PathValidator` (`PathValidator.java:98`); nested folders are not validated.
- Template on this machine: `C:\AtlasSzablony\desktopowa` holds the JavaFX project (`src\Main.java`, `lib\javafx-*-21.0.13-win.jar`, `desktop.iml`, `.idea\…` with SDK "21" and run configuration Main), rebuilt 2026-12-27.

## Desired End State

- INF.04 with the desktop part checked: a JavaFX/Swing choice is enabled next to it (default JavaFX, not persisted); the step list shows "Utwórz projekt — część desktopowa (JavaFX)" or "(Swing)" and the confirmation names the choice.
- The run copies `<templates>\desktopowa\javafx` or `<templates>\desktopowa\swing` exactly; a missing or empty variant folder → BŁĄD "Szablon części desktopowa (Swing) nie istnieje (…)" / "… jest pusty (…)", nothing created.
- `C:\AtlasSzablony\desktopowa\javafx` (moved JavaFX template) and `C:\AtlasSzablony\desktopowa\swing` (new Swing template) exist; both open in IntelliJ offline and run Main.
- PRD records FR-020.

### Key Discoveries:

- Step equality (record) is what `MainController.showStatus` uses to find a row (`MainController.java:288`), so a new record component keeps that working.
- `PreparationPlannerTest.idsFollowStableFormat` requires ids `^[a-z-]+(:[a-z]+)?$`; keeping the id independent of the toolkit avoids touching it.

## What We're NOT Doing

- No remembering the last choice in settings; no choice for other parts.
- No change to the project folder name (still the desktop name from settings) or to the delete step.
- No change to `TEMPLATE_SUBFOLDERS`/`PathValidator` (variant folders are checked by the create step, like the template contents today).
- No renaming inside template files; no build tools in templates.

## Implementation Approach

A small `DesktopToolkit` enum travels in `PreparationStep` as an optional component, present only on the desktop create step. The planner gets the toolkit as a parameter (the old two-argument form defaults to JavaFX), the create step resolves the variant subfolder, and the main screen adds a radio pair bound to the desktop checkbox.

## Phase 1: Toolkit in the plan and the create step (no UI)

### Overview

Model the choice and make the create step copy the chosen variant.

### Changes Required:

#### 1. Toolkit enum

**File**: `src/main/java/pl/atlas/preparation/DesktopToolkit.java` (new)

**Intent**: Name the two desktop technologies once.

**Contract**: `public enum DesktopToolkit { JAVAFX("JavaFX", "javafx"), SWING("Swing", "swing") }` with `displayName()`, `folder()` (template subfolder) and `static DesktopToolkit defaultToolkit()` → `JAVAFX`.

#### 2. Step carries the toolkit

**File**: `src/main/java/pl/atlas/preparation/PreparationStep.java`

**Intent**: Let the desktop create step know which template to copy, and show it in the label.

**Contract**: record becomes `PreparationStep(StepKind kind, Optional<Inf04Part> part, Optional<DesktopToolkit> toolkit, String label)`; invariant: toolkit present ⇔ kind `PROJECT_CREATE` and part `DESKTOP` (else `IllegalArgumentException`). A three-argument constructor `(kind, part, label)` keeps existing callers (toolkit empty). `projectCreate(Inf04Part part, DesktopToolkit toolkit)` — toolkit used only for DESKTOP (label "Utwórz projekt — część desktopowa (<displayName>)"), ignored for other parts; `projectCreate(part)` = `projectCreate(part, DesktopToolkit.defaultToolkit())`. `id()` unchanged.

#### 3. Planner

**File**: `src/main/java/pl/atlas/preparation/PreparationPlanner.java`

**Intent**: Plan the desktop create step with the chosen toolkit.

**Contract**: `plan(Exam, Set<Inf04Part>, DesktopToolkit)` (toolkit non-null); `plan(exam, parts)` delegates with `defaultToolkit()`.

#### 4. Create step

**File**: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`

**Intent**: Copy the variant folder for the desktop part.

**Contract**: DESKTOP → template `<templates>\desktopowa\<toolkit.folder()>`, label in messages "desktopowa (<displayName>)" (e.g. "Szablon części desktopowa (Swing) jest pusty (<path>)"); CONSOLE unchanged; all safety checks and copy/move logic unchanged. Class Javadoc updated.

#### 5. Tests

**Files**: `src/test/java/pl/atlas/preparation/PreparationPlannerTest.java`, `src/test/java/pl/atlas/steps/ProjectCreateStepTest.java`

**Intent**: Cover the new contract.

**Contract**: planner — desktop create step carries the toolkit passed (both values) and its label; two-argument `plan` gives JavaFX; other steps carry no toolkit; invalid toolkit combinations rejected by the record; null toolkit → NPE. Create step — existing desktop tests move to `desktopowa\javafx`; Swing copies `desktopowa\swing` exactly and ignores `javafx`; missing variant folder (only the other variant present) → "nie istnieje" error with "(Swing)"; empty variant → "jest pusty" error.

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms the toolkit reaches only the desktop create step and console/mobile/web behaviour is unchanged

---

## Phase 2: Main-screen choice, templates and PRD

### Overview

Let the teacher choose, provide the Swing template and record the decision.

### Changes Required:

#### 1. Main screen

**Files**: `src/main/resources/pl/atlas/main.fxml`, `src/main/java/pl/atlas/MainController.java`

**Intent**: Pick JavaFX or Swing for the desktop part.

**Contract**: below the part checkboxes, a row "Technologia części desktopowej:" with radio buttons "JavaFX" (selected by default) and "Swing" in one toggle group; the row is disabled while `desktopCheck` is unchecked and during a run; changing it refreshes the plan; `refresh` passes the selected toolkit to `PreparationPlanner.plan`; `confirmationText` shows "desktopowa (Swing)" for the desktop part.

#### 2. Templates (outside the repo, this machine)

**Folder**: `C:\AtlasSzablony\desktopowa`

**Intent**: Provide both variants.

**Contract**: move the current JavaFX project into `desktopowa\javafx\`; create `desktopowa\swing\` — IntelliJ project without libraries: `src\Main.java` (JFrame window), `desktop.iml`, `.idea\misc.xml` (SDK "21", JDK_21), `.idea\modules.xml`, `.idea\runConfigurations\Main.xml`; compiles offline with `javac`.

#### 3. PRD

**File**: `context/foundation/prd.md`

**Contract**: FR-020 "Nauczyciel może przy części desktopowej INF.04 wybrać technologię projektu: JavaFX albo Swing; projekt powstaje z odpowiedniego szablonu, bez internetu. Priority: must-have" next to FR-008.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`
- Both templates compile offline: `javac --module-path C:\AtlasSzablony\desktopowa\javafx\lib --add-modules javafx.controls,javafx.fxml -d <tmp> C:\AtlasSzablony\desktopowa\javafx\src\Main.java` and `javac -d <tmp> C:\AtlasSzablony\desktopowa\swing\src\Main.java` (JDK 21 `javac`)

#### Manual Verification:

- Desktop part unchecked: the technology row is disabled; checked: JavaFX selected by default and the step label says "(JavaFX)"
- Swing selected, Przygotuj: create step OK; `Desktop\desktop` opens in IntelliJ and Main shows a Swing window
- JavaFX selected, Przygotuj: create step OK; Main shows the JavaFX window

---

## Testing Strategy

### Unit Tests:

- Planner toolkit propagation and labels; record invariant; create step variant resolution and error messages.

### Manual Testing Steps:

1. INF.04, desktop unchecked → row disabled; check desktop → JavaFX default, label "(JavaFX)".
2. Swing, Przygotuj → open `Desktop\desktop`, run Main → Swing window.
3. JavaFX, Przygotuj → run Main → JavaFX window.

## Migration Notes

The JavaFX template moves from `desktopowa\` to `desktopowa\javafx\`; a station with the old layout gets "Szablon części desktopowa (JavaFX) nie istnieje (…)" until its templates are updated.

## References

- PRD: `context/foundation/prd.md` (FR-008, FR-019)
- Archived: `context/archive/2026-12-25-fr-008-javafx-project/plan.md`, `context/archive/2026-12-25-fr-019-intellij-jdk/plan.md`
- Code: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`, `src/main/java/pl/atlas/preparation/PreparationStep.java`, `PreparationPlanner.java`, `src/main/java/pl/atlas/MainController.java`, `src/main/resources/pl/atlas/main.fxml`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Toolkit in the plan and the create step (no UI)

#### Automated

- [x] 1.1 All unit tests pass: `mvn -q test` — 40a1632

#### Manual

- [x] 1.2 Reviewer confirms the toolkit reaches only the desktop create step and console/mobile/web behaviour is unchanged

### Phase 2: Main-screen choice, templates and PRD

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 92f4bda
- [x] 2.2 Both templates compile offline — 92f4bda

#### Manual

- [x] 2.3 Desktop unchecked: row disabled; checked: JavaFX default, label "(JavaFX)" — 92f4bda
- [x] 2.4 Swing: create OK; Desktop\desktop runs a Swing window — 92f4bda
- [x] 2.5 JavaFX: create OK; Desktop\desktop runs the JavaFX window — 92f4bda
