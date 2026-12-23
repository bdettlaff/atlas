# FR-015 Bootstrap folder Implementation Plan

## Overview

Implement the first real preparation step (PRD FR-015): recreate `<working folder>\bootstrap` from `<templates folder>\bootstrap` as the handler for `StepKind.BOOTSTRAP_RECREATE`. The step uses the validated `StationPaths` snapshot (FR-014), never touches anything outside its target, never follows junctions/links when deleting, and always converges on re-run. It also introduces the reusable safe copy/delete helper that FR-006/FR-007 will use.

## Current State Analysis

- `StepHandler.run(PreparationStep)` (`src/main/java/pl/atlas/preparation/StepHandler.java`) has no access to paths; its Javadoc already requires handlers to be safe to re-run after interruption.
- `PreparationRunner.run(steps, progress)` (`src/main/java/pl/atlas/preparation/PreparationRunner.java:27`); `App` creates `new PreparationRunner(Map.of())` (`src/main/java/pl/atlas/App.java:42`).
- `MainController.startRun(StationPaths paths)` (`src/main/java/pl/atlas/MainController.java:248`) receives the snapshot validated right after confirmation but calls `runner.run(plan, progress)` (`:263`) without it.
- FR-014 brief: handlers must use that snapshot, never re-read `settings.properties`, and must re-check right before deleting (a junction may appear after validation).
- Default working folder = `%USERPROFILE%\Desktop`, so `<working>\bootstrap` lands on the desktop.
- Dev machine: `C:\AtlasSzablony\bootstrap` exists but is empty (placeholder).
- Junctions can be created without admin rights via `cmd /c mklink /J` (proven in FR-014 tests).
- `mvn` = IntelliJ's bundled Maven with JDK 21:
  `JAVA_HOME="C:/Users/bartl/.jdks/ms-21.0.10" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4.1/plugins/maven/lib/maven3/bin/mvn.cmd"`

## Desired End State

- Running a preparation with a non-empty `<templates>\bootstrap` makes `<working>\bootstrap` an exact copy of the template (previous contents gone); the step shows OK.
- Empty or missing template → step "BŁĄD: Szablon bootstrap jest pusty (<ścieżka>)" / "BŁĄD: Szablon bootstrap nie istnieje (<ścieżka>)"; the existing `bootstrap` folder is untouched.
- A file locked inside the existing `bootstrap` → step BŁĄD naming the problem; the existing folder is untouched; no temporary folder left behind.
- An interrupted earlier run (leftover `bootstrap.atlas-nowy` / `bootstrap.atlas-stary`) is cleaned up by the next run, which then succeeds.
- If the existing `bootstrap` (or anything inside it) is a junction/link, only the link entry is removed — the link target's contents are never deleted.
- All other steps still end "BŁĄD: Krok jeszcze niezaimplementowany".

### Key Discoveries:

- Renaming a directory that contains an open file fails on Windows — used as the "is anything locked?" probe before destroying anything.
- `Files.walkFileTree` does not follow symbolic links by default, but Windows junctions are not reported as symbolic links; the delete helper must detect "directory whose real path is outside the tree being deleted" itself.

## What We're NOT Doing

- No other step handlers (screenshots, MySQL, projects).
- No Desktop resolution via registry / OneDrive (destination is the validated working folder).
- No new settings.
- No hiding of the temporary sibling folders.
- No progress within the step (the step is a single status row).

## Implementation Approach

Extend the handler contract to receive the `StationPaths` snapshot. Add a JavaFX-free `pl.atlas.steps` package with `SafeFiles` (link-safe copy and delete) and `BootstrapStep` (template check → copy to temp sibling → rename old away → rename new into place → delete old). Phase 2 registers the handler and passes the snapshot through the run.

## Critical Implementation Details

- **State sequencing**: never delete the existing `bootstrap` before the new copy is complete and the old one has been renamed away; the rename is the lock probe. On any failure, remove only what this run created (`.atlas-nowy`), leave the original in place.
- **Leftover old copy**: failure to delete `bootstrap.atlas-stary` after a successful swap is an ERROR (the previous student's files would stay visible on the desktop); the next run deletes it first.
- **Re-check before touching the target**: real path of `<working>` must equal the real path of the target's parent, and the target's file name must be exactly `bootstrap` (same for the two sibling names).

## Phase 1: Step contract & bootstrap step (no UI)

### Overview

Handler contract with paths, link-safe file helper, bootstrap handler, fully unit-tested.

### Changes Required:

#### 1. Handler contract

**Files**: `src/main/java/pl/atlas/preparation/StepHandler.java`, `src/main/java/pl/atlas/preparation/PreparationRunner.java`, `src/test/java/pl/atlas/preparation/PreparationRunnerTest.java`

**Intent**: Give handlers the validated paths of the run.

**Contract**: `void run(PreparationStep step, StationPaths paths) throws Exception`; `List<StepResult> run(List<PreparationStep> steps, StationPaths paths, Consumer<StepResult> progress)` passes `paths` to every handler (non-null). Javadoc of `StepHandler` adds: use only the given `paths`; never re-read settings. Existing runner tests updated to the new signatures without weakening assertions; one new test proves the handler receives the exact `StationPaths` passed to `run`.

#### 2. Link-safe file helper

**File**: `src/main/java/pl/atlas/steps/SafeFiles.java`

**Intent**: Copy and delete folder trees without ever acting through a junction or link.

**Contract**:
- `static void deleteTree(Path root)`: if `root` does not exist → no-op. If `root` itself is a link — a symlink, or a junction, detected as a directory whose real path is not equal to the real path of its parent resolved with its own name — delete only the link entry. Otherwise walk the tree; for every directory whose real path is not inside the real path of `root`, delete only that entry and do not descend; delete files and empty directories bottom-up. Read-only attribute cleared before deleting a file if delete fails with AccessDenied.
- `static void copyTree(Path source, Path target)`: `target` must not exist; copies directories and regular files recursively; does not follow links in `source` (links are skipped).
- `static boolean containsRegularFile(Path dir)`.

#### 3. Bootstrap step

**File**: `src/main/java/pl/atlas/steps/BootstrapStep.java`

**Intent**: Recreate `<working>\bootstrap` from `<templates>\bootstrap` safely.

**Contract**: `implements StepHandler`. Sequence: (1) template `paths.templates().resolve("bootstrap")` must be a directory with at least one regular file → else throw with the Polish message; (2) re-check target location (real parent == real working folder; names exactly `bootstrap`, `bootstrap.atlas-nowy`, `bootstrap.atlas-stary`); (3) delete leftovers `.atlas-nowy` and `.atlas-stary` via `SafeFiles.deleteTree`; (4) `copyTree(template, .atlas-nowy)`; (5) if `bootstrap` exists, `Files.move(bootstrap, .atlas-stary)` — on failure delete `.atlas-nowy` and throw "Nie można zastąpić folderu bootstrap — plik może być otwarty (<powód>)"; (6) `Files.move(.atlas-nowy, bootstrap)`; (7) `deleteTree(.atlas-stary)` — on failure throw "Nowy folder bootstrap gotowy, ale nie udało się usunąć poprzedniego (<powód>)". Creates `<working>` if missing (it may be missing per FR-014).

#### 4. Unit tests

**Files**: `src/test/java/pl/atlas/steps/{SafeFilesTest,BootstrapStepTest}.java`

**Intent**: Pin the safety and convergence behaviour.

**Contract**: `@TempDir` trees. SafeFiles: deleteTree removes a nested tree; deleteTree on a junction pointing outside deletes the junction but the target's files survive; a junction nested inside the tree is removed without deleting its target's files; copyTree copies nested files and refuses an existing target. BootstrapStep: fresh working folder → copy created; existing `bootstrap` with extra/old files → replaced exactly by the template; empty template → error, existing folder unchanged; missing template → error; leftover `.atlas-nowy` and `.atlas-stary` → cleaned, run succeeds; existing `bootstrap` that is a junction to an outside folder → junction replaced, outside folder's files intact; locked file in existing `bootstrap` (open a `FileChannel`/stream on a file inside, without share-delete) → error, original folder and its files intact, no `.atlas-nowy` left. Junction tests skip via `Assumptions` if `mklink /J` fails.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms the swap order and the junction handling in `SafeFiles`/`BootstrapStep` match the plan

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Wiring

### Overview

Register the handler and pass the validated snapshot into the run.

### Changes Required:

#### 1. Handler registration

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Make the bootstrap step real in the app.

**Contract**: `new PreparationRunner(Map.of(StepKind.BOOTSTRAP_RECREATE, new BootstrapStep()))`.

#### 2. Pass the snapshot

**File**: `src/main/java/pl/atlas/MainController.java`

**Intent**: Run with exactly the paths validated after confirmation.

**Contract**: the background task calls `runner.run(plan, paths, progress)` with the `paths` parameter of `startRun`.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- With a non-empty `C:\AtlasSzablony\bootstrap` (e.g. a Bootstrap distribution or any test file), Przygotuj (INF.03) shows step 3 "Odtwórz folder „bootstrap” na pulpicie" as OK and `Desktop\bootstrap` matches the template; other steps show "niezaimplementowany"
- Adding an extra file to `Desktop\bootstrap` and running again removes it
- With the template emptied, the step shows "BŁĄD: Szablon bootstrap jest pusty …" and `Desktop\bootstrap` is unchanged
- With a file from `Desktop\bootstrap` open in an editor that locks it (or Word/Excel), the step shows BŁĄD and `Desktop\bootstrap` is unchanged; no `bootstrap.atlas-nowy` remains

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `SafeFiles` delete/copy incl. junctions; `BootstrapStep` all outcomes; runner passes paths.

### Integration Tests:

- None automated beyond the file-system tests (JavaFX UI).

### Manual Testing Steps:

1. Put some files in `C:\AtlasSzablony\bootstrap` (e.g. `css\bootstrap.min.css`).
2. `mvn javafx:run`, unlock, INF.03, Przygotuj → confirm; check `Desktop\bootstrap`.
3. Try the extra-file, empty-template and locked-file cases.

## Performance Considerations

Bootstrap is a few MB; copying happens on the background thread already.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-015, Guardrails, NFR "nie pozostawia stanowiska w stanie gorszym")
- FR-014 rules and Open Risks: `context/archive/2026-12-11-fr-014-path-settings/plan-brief.md`
- FR-004 runner: `context/archive/2026-12-11-fr-004-prepare-confirm/`
- Code: `src/main/java/pl/atlas/preparation/StepHandler.java`, `PreparationRunner.java:27`, `src/main/java/pl/atlas/MainController.java:248-263`, `src/main/java/pl/atlas/App.java:42`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Step contract & bootstrap step (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — 4c6938f
- [x] 1.2 All unit tests pass: `mvn -q test` — 4c6938f

#### Manual

- [x] 1.3 Reviewer confirms the swap order and the junction handling match the plan — 4c6938f

### Phase 2: Wiring

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 86ec3ff

#### Manual

- [x] 2.2 Non-empty template: step OK and Desktop\bootstrap matches the template — 86ec3ff
- [x] 2.3 Extra file in Desktop\bootstrap is removed by the next run — 86ec3ff
- [x] 2.4 Empty template: BŁĄD and Desktop\bootstrap unchanged — 86ec3ff
- [x] 2.5 Locked file: BŁĄD, Desktop\bootstrap unchanged, no bootstrap.atlas-nowy left — 86ec3ff
