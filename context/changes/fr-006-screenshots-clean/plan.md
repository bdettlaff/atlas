# FR-006 Screenshots clean Implementation Plan

## Overview

Implement the "Wyczyść folder ze screenami" preparation step (PRD FR-006) as the handler for `StepKind.SCREENSHOTS_CLEAN`. The step empties the configured screenshots folder from the validated `StationPaths` snapshot (FR-014), keeps the folder itself, deletes through `SafeFiles` so it never acts through a link, re-checks the folder's real location right before deleting, and converges on re-run.

## Current State Analysis

- Contract from FR-015: `StepHandler.run(PreparationStep step, StationPaths paths)` (`src/main/java/pl/atlas/preparation/StepHandler.java:17`); handlers use only the given snapshot and must be safe to re-run after interruption.
- `App` registers only `StepKind.BOOTSTRAP_RECREATE → new BootstrapStep()` (`src/main/java/pl/atlas/App.java:44`); `SCREENSHOTS_CLEAN` currently ends "Krok jeszcze niezaimplementowany" (`PreparationRunner.java:44`).
- `MainController.startRun` already passes the validated snapshot to the runner (`src/main/java/pl/atlas/MainController.java:262`).
- `SafeFiles.deleteTree(Path)` (`src/main/java/pl/atlas/steps/SafeFiles.java:38`) deletes a tree without following symlinks/junctions, removes a link root as an entry, and clears read-only attributes. The link test (`isLinkedAway` / `expectedRealPath`) is private.
- `BootstrapStep` (`src/main/java/pl/atlas/steps/BootstrapStep.java`) sets the style: Polish messages "<what failed> (<reason>)", `reasonOf`, a real-path re-check before touching anything.
- Validation rules (`PathValidator.java:72-88`): screenshots must not equal/contain XAMPP, templates or working, must not lie inside XAMPP or templates; it may lie inside working (default `Desktop\screeny`) and may be missing.
- FR-014 Open Risks: a junction created after validation is not caught — handlers must re-check right before deleting.
- Test helper `SafeFilesTest.junction(link, target)` (`src/test/java/pl/atlas/steps/SafeFilesTest.java:184`) creates real junctions and skips the test when `mklink /J` is unavailable; `BootstrapStepTest` locks files with a `FileInputStream`.

## Desired End State

- After Przygotuj, the screenshots folder exists and is empty; the step shows OK. Files and subfolders inside are gone, read-only ones too.
- A missing screenshots folder is created (empty) and the step shows OK.
- A file that cannot be deleted (e.g. open in an editor) → every other entry is still deleted; the step shows BŁĄD with the count and the first entry that failed. The next run deletes the rest.
- A link inside the folder is removed as an entry; its target's files are untouched.
- If the screenshots folder itself is a link at run time, or its real location overlaps XAMPP, templates or the working folder against the FR-014 rules → BŁĄD, nothing deleted.
- MySQL and project steps still end "Krok jeszcze niezaimplementowany".

### Key Discoveries:

- `SafeFiles.deleteTree(child)` on each top-level entry gives link-safe deletion per entry, so one locked file stops only its own entry and the loop can continue.
- Windows refuses to delete a file opened without `FILE_SHARE_DELETE` (java.io streams), which gives a deterministic locked-file test.

## What We're NOT Doing

- No new settings and no change to `PathValidator` (the FR-014 open risk "screenshots ≠ `<working>\bootstrap`" stays open: if they coincide, the screenshots step empties it and the bootstrap step recreates it — no data outside the configured folders is touched).
- No recycle bin, no archiving of screenshots (PRD: results are collected separately, before Atlas runs).
- No filtering by file type — everything inside the folder is deleted.
- No progress within the step.
- No other step handlers (MySQL, projects).

## Implementation Approach

Expose the existing link test of `SafeFiles` as a public method, add `ScreenshotsCleanStep` in `pl.atlas.steps` (create if missing → link check → real-path overlap re-check → delete every top-level entry with `SafeFiles.deleteTree`, collecting failures), and register it in `App`.

## Critical Implementation Details

- **Re-check order**: the link check and the real-path overlap check run after the folder is created/found and before the first delete. The children are listed from the real path that was checked, so a swap in between cannot redirect the listing.
- **Create before re-check (accepted)**: the folder is created before the overlap check, so a parent junction planted after validation may leave one new empty folder at the redirected location before the step refuses; nothing is deleted there.
- **Best-effort loop**: one failed entry must not stop the loop; the first failure becomes the step's reason, later failures are attached as suppressed exceptions.

## Phase 1: Screenshots clean step (no UI)

### Overview

Link test made public, the screenshots handler, fully unit-tested.

### Changes Required:

#### 1. Public link test

**File**: `src/main/java/pl/atlas/steps/SafeFiles.java`

**Intent**: Let steps ask "is this path a link?" with the same definition `deleteTree` uses, instead of duplicating it.

**Contract**: `public static boolean isLink(Path path)` — true for a symbolic link, or a directory whose real path differs from the real path of its parent resolved with its own name (junction), or one whose real path cannot be resolved; false for a regular file/directory reached directly and for a non-existent path. `deleteTree` keeps its behaviour (may use the new method internally). A unit test in `SafeFilesTest` covers: plain directory → false, junction → true, missing path → false.

#### 2. Screenshots step

**File**: `src/main/java/pl/atlas/steps/ScreenshotsCleanStep.java`

**Intent**: Empty `paths.screenshots()` safely.

**Contract**: `public final class ScreenshotsCleanStep implements StepHandler`. Sequence:
1. `Files.createDirectories(screenshots)`; failure → "Nie można utworzyć folderu ze screenami (<powód>)". A non-directory at the path → "Folder ze screenami nie jest folderem (<ścieżka>)".
2. `SafeFiles.isLink(screenshots)` → "Folder ze screenami jest dowiązaniem — nic nie usunięto (<ścieżka>)".
3. Real path `S` of screenshots; for each of XAMPP, templates, working that exists, its real path `P`: `S` equal to `P` or `P.startsWith(S)` → error; `S.startsWith(P)` for XAMPP or templates → error. `S` a drive root → error. Message: "Folder ze screenami nakłada się na <folder XAMPP | folder szablonów | folder roboczy> — nic nie usunięto (<S>)".
4. List the direct children of `S` (closed `DirectoryStream`) and call `SafeFiles.deleteTree` on each; collect failures. Any failure → "Nie usunięto elementów: <n> — plik może być otwarty (pierwszy: <nazwa>: <powód>)", remaining failures suppressed.

#### 3. Unit tests

**File**: `src/test/java/pl/atlas/steps/ScreenshotsCleanStepTest.java`

**Intent**: Pin the safety and convergence behaviour.

**Contract**: `@TempDir` trees, screenshots = `<root>\Desktop\screeny`, working = `<root>\Desktop`. Cases: files + nested subfolder + read-only file → folder exists and is empty; missing folder → created empty; already empty → OK; a junction inside pointing outside → junction gone, outside files intact; screenshots folder itself a junction → error, target files intact; screenshots real path equal to / containing the working folder or lying inside templates (via a junction on its parent path) → error, nothing deleted; locked file (open `FileInputStream`) next to other files → error naming it, the other files deleted, the locked file intact, a re-run after closing it → empty; a file at the screenshots path → error. Junction tests skip via `SafeFilesTest.junction`'s assumption.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms the re-check order (link check and overlap check before the first delete) and the best-effort loop match the plan

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Wiring

### Overview

Register the handler so Przygotuj runs it.

### Changes Required:

#### 1. Handler registration

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Make the screenshots step real in the app.

**Contract**: the runner map contains `StepKind.SCREENSHOTS_CLEAN → new ScreenshotsCleanStep()` next to the bootstrap entry.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- With files and a subfolder in `Desktop\screeny`, Przygotuj (INF.03) shows "Wyczyść folder ze screenami" as OK and `Desktop\screeny` exists and is empty
- With `Desktop\screeny` deleted, the step shows OK and the folder is created empty
- With a file in `Desktop\screeny` open in an app that locks it, the step shows BŁĄD naming the file, other files are deleted; after closing it, the next run shows OK and the folder is empty

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `SafeFiles.isLink`; `ScreenshotsCleanStep` all outcomes incl. real junctions and a locked file.

### Integration Tests:

- None automated beyond the file-system tests (JavaFX UI).

### Manual Testing Steps:

1. Put a few files and a subfolder in `%USERPROFILE%\Desktop\screeny`.
2. `mvn javafx:run`, unlock, INF.03, Przygotuj → confirm; check the folder.
3. Try the missing-folder and locked-file cases.

## Performance Considerations

A screenshots folder holds at most a few hundred files; deletion runs on the background thread already.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-006, Guardrails)
- FR-014 rules and Open Risks: `context/archive/2026-12-11-fr-014-path-settings/plan-brief.md`
- FR-015 contract and `SafeFiles`: `context/archive/2026-12-11-fr-015-bootstrap-folder/plan.md`
- Code: `src/main/java/pl/atlas/steps/SafeFiles.java`, `src/main/java/pl/atlas/steps/BootstrapStep.java`, `src/main/java/pl/atlas/settings/PathValidator.java:72-88`, `src/main/java/pl/atlas/App.java:44`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Screenshots clean step (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — 44a78ac
- [x] 1.2 All unit tests pass: `mvn -q test` — 44a78ac

#### Manual

- [x] 1.3 Reviewer confirms the re-check order and the best-effort loop match the plan — 0365503

### Phase 2: Wiring

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 2148d05

#### Manual

- [x] 2.2 Files and a subfolder in Desktop\screeny: step OK, folder exists and is empty — 0365503
- [x] 2.3 Missing Desktop\screeny: step OK, folder created empty — 0365503
- [x] 2.4 Locked file: BŁĄD naming it, others deleted; next run after closing it is OK and empty — 0365503
