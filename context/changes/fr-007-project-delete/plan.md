# FR-007 Project delete Implementation Plan

## Overview

Implement the "Usuń projekt — część <x>" preparation step (PRD FR-007) as the handler for `StepKind.PROJECT_DELETE`. For each INF.04 part the teacher selected, the step deletes the folder `<working>\<project name of that part>` (names from FR-013), never acting through a link and never touching anything outside that folder; projects of unselected parts are untouched because the planner emits the step only for selected parts.

## Current State Analysis

- `PreparationPlanner` already emits `projectDelete(part)` before `projectCreate(part)` for each selected part (`src/main/java/pl/atlas/preparation/PreparationPlanner.java:46`); `PreparationStep.part()` is present for per-part kinds (`PreparationStep.java:25-27`).
- FR-013 put the names in the snapshot: `paths.names().forPart(part)`; `PathValidator` guarantees at save/check time that `<working>\<name>` has a valid name, is not `bootstrap`, does not overlap XAMPP/screenshots/templates, and that its real path is exactly `<real working>\<name>` (`PathValidator.checkNames`).
- `SafeFiles.deleteTree(root)` deletes a tree without following links, removes a link root as an entry, clears read-only attributes, and throws on the first entry it cannot delete (`src/main/java/pl/atlas/steps/SafeFiles.java`); `SafeFiles.realDirectoryUnlessLink` gives one checked real path (FR-006 F1).
- `ScreenshotsCleanStep` sets the re-check pattern: re-validate the real location right before deleting, act on the checked real path (`ScreenshotsCleanStep.java:33-84`).
- `App` registers MYSQL_CLEAN, SCREENSHOTS_CLEAN, BOOTSTRAP_RECREATE (`App.java:45-49`); PROJECT_DELETE ends "Krok jeszcze niezaimplementowany".
- Default names konsola/desktop/mobile/web; none of these folders exist on the dev desktop today.

## Desired End State

- INF.04 with a part selected: Przygotuj deletes `<working>\<name>` of that part (files, subfolders, read-only files, `node_modules`, `.git`) and the step shows OK; folders of unselected parts stay.
- Folder missing → OK.
- Folder is a link (junction) at run time → only the link entry is removed, its target untouched; OK.
- Folder's real location breaks the rules at run time (planted after validation) → BŁĄD, nothing deleted.
- A file that cannot be deleted (e.g. open in an IDE) → BŁĄD naming the project folder and the entry, with a hint to close programs; a re-run after closing finishes the job.
- Create steps still end "Krok jeszcze niezaimplementowany".

### Key Discoveries:

- `SafeFiles.deleteTree` stops at its first failure; for a project that is acceptable — a half-deleted project is unusable either way and the next run converges.
- Java NIO on Windows handles paths longer than 260 characters (it prefixes `\\?\` internally), which covers deep `node_modules` trees (FR-013 impl-review F3).

## What We're NOT Doing

- No creating projects (FR-017, FR-008–FR-010) and no blocking of a later create step when delete failed — the create steps must check that their target does not exist.
- No recycle bin, no archiving of the previous project (PRD: secured separately).
- No deletion of projects under old names after a rename (FR-013 open risk).
- No killing of processes that hold files open.

## Implementation Approach

`ProjectDeleteStep` in `pl.atlas.steps`: resolve `<working>\<name>`; missing → done; link → delete the entry; otherwise take one real path via `SafeFiles.realDirectoryUnlessLink`, re-check it, and `SafeFiles.deleteTree` it. `App` registers it.

## Critical Implementation Details

- **Re-check before the first delete, on the checked real path**: the real path `P` must equal `<real working>.resolve(name)` (case-insensitive Windows `Path.equals`); `P` must not equal `<real working>\bootstrap`; `P` must not equal/contain/lie inside the real XAMPP, screenshots or templates folders (each only when it exists). Any violation → "Folder projektu „<name>” nakłada się na <folder XAMPP | folder ze screenami | folder szablonów | folder „bootstrap”> — nic nie usunięto (<P>)" or "Folder projektu „<name>” leży poza folderem roboczym — nic nie usunięto (<P>)". Deletion then walks from `P`.
- **Link handling first**: a link at `<working>\<name>` is removed as an entry (`SafeFiles.deleteTree` on the link path) without resolving its target, so a link to anywhere is harmless.

## Phase 1: Project delete step (no UI)

### Overview

The handler, fully unit-tested on real temp folders.

### Changes Required:

#### 1. Project delete step

**File**: `src/main/java/pl/atlas/steps/ProjectDeleteStep.java`

**Intent**: Delete the selected part's project folder safely.

**Contract**: `public final class ProjectDeleteStep implements StepHandler`. Sequence for `step.part()` (absent → `IllegalArgumentException`): name = `paths.names().forPart(part)`, target = `paths.working().resolve(name)`.
1. Not existing (`NOFOLLOW_LINKS`) → return (OK).
2. `SafeFiles.isLink(target)` or a symbolic link → `SafeFiles.deleteTree(target)` (entry only) → return; failure → "Nie można usunąć dowiązania projektu „<name>” (<powód>)".
3. Not a directory → "Folder projektu „<name>” nie jest folderem (<ścieżka>)".
4. `P` = `SafeFiles.realDirectoryUnlessLink(target)`; empty → "Folder projektu „<name>” jest dowiązaniem — nic nie usunięto (<ścieżka>)"; working real path unresolvable → "Nie można ustalić położenia: folder roboczy (<powód>)".
5. Re-check as in Critical Implementation Details.
6. `SafeFiles.deleteTree(P)`; `IOException` → "Nie usunięto projektu „<name>” — zamknij programy, które mogą go używać (<powód>)", where the reason is `FileSystemException.getReason()` plus the failing entry's file name when available.

#### 2. Unit tests

**File**: `src/test/java/pl/atlas/steps/ProjectDeleteStepTest.java`

**Intent**: Pin safety, isolation between parts and convergence.

**Contract**: `@TempDir` trees with working = `<root>\Desktop`, XAMPP/templates/screenshots under `<root>`. Cases: project with files, nested folders, a read-only file and a `node_modules`-like deep tree → gone, other parts' folders and `bootstrap` intact; missing folder → OK; a custom name from `ProjectNames.with` is used; junction at `<working>\web` pointing outside → junction gone, target files intact; junction inside the project pointing outside → removed as entry, target intact; real path of the project inside templates via a junction on the working folder's child path (planted after validation) → error, nothing deleted; a project named like `<working>\bootstrap` passed past the validator → error "folder „bootstrap”", nothing deleted; locked file (open `FileInputStream`) → error naming the project and hinting to close programs, re-run after closing → gone; a file at the project path → error; step without a part → `IllegalArgumentException`. Junction tests skip via the existing `mklink /J` assumption helper pattern.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms the re-check runs on the checked real path before the first delete and that a link is only ever removed as an entry

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Wiring

### Overview

Register the handler so Przygotuj runs it.

### Changes Required:

#### 1. Handler registration

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Make the project delete step real in the app.

**Contract**: the runner map contains `StepKind.PROJECT_DELETE → new ProjectDeleteStep()`.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- With `Desktop\konsola` and `Desktop\web` holding files, INF.04 with only the console part selected: "Usuń projekt — część konsolowa" OK, `Desktop\konsola` gone, `Desktop\web` intact
- With a file in `Desktop\web` open in a locking app and the web part selected: BŁĄD naming „web”; after closing it the next run is OK and the folder is gone
- With no project folder present, the step shows OK

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `ProjectDeleteStep` all outcomes, real junctions and a locked file.

### Integration Tests:

- None automated beyond file-system tests (JavaFX UI).

### Manual Testing Steps:

1. Create `Desktop\konsola` and `Desktop\web` with a few files (and a subfolder).
2. `mvn javafx:run`, unlock, INF.04, only console selected, Przygotuj → confirm.
3. Select web, lock a file in `Desktop\web`, run; close it, run again.

## Performance Considerations

A React project with `node_modules` holds tens of thousands of files; deletion takes seconds to a minute on the background thread already used by the runner.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-007 + Socrates note, Guardrails, US-01)
- FR-013 rules: `context/archive/2026-12-25-fr-013-project-names/plan.md`
- Pattern: `src/main/java/pl/atlas/steps/ScreenshotsCleanStep.java`, `src/main/java/pl/atlas/steps/SafeFiles.java`
- Code: `src/main/java/pl/atlas/preparation/PreparationPlanner.java:46`, `src/main/java/pl/atlas/App.java:45`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Project delete step (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — 7eaa053
- [x] 1.2 All unit tests pass: `mvn -q test` — 7eaa053

#### Manual

- [x] 1.3 Reviewer confirms the re-check runs on the checked real path before the first delete and a link is only removed as an entry — 6bb12d5

### Phase 2: Wiring

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 0785329

#### Manual

- [x] 2.2 Console part only: Desktop\konsola gone, Desktop\web intact, step OK — 6bb12d5
- [x] 2.3 Locked file in Desktop\web: BŁĄD naming web; next run after closing it OK and folder gone — 6bb12d5
- [x] 2.4 No project folder present: step OK — 6bb12d5
