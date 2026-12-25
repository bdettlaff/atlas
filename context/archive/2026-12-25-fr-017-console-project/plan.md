# FR-017 Console project Implementation Plan

## Overview

Implement "Utwórz projekt — część konsolowa" (PRD FR-017) as the handler for `StepKind.PROJECT_CREATE`. It copies `<templates>\konsolowa` (an IntelliJ Java 21 project without a build tool, prepared by the teacher) unchanged to `<working>\<console project name>` (FR-013). The same handler class will host the other parts' generators later (FR-008, FR-009, FR-010); until then those parts end with an error saying they are not implemented yet.

## Current State Analysis

- The planner emits `projectDelete(part)` then `projectCreate(part)` per selected part (`PreparationPlanner.java:46-47`); the runner maps one `StepHandler` per `StepKind` (`PreparationRunner.java:44-56`), so one handler must serve all parts.
- `BootstrapStep` is the copy pattern: template must exist and contain a regular file; real template must not overlap the real working folder; copy with `SafeFiles.copyTree` into a `.atlas-nowy` sibling, then move into place; leftovers deleted first so a re-run converges (`src/main/java/pl/atlas/steps/BootstrapStep.java`).
- `ProjectDeleteStep` (FR-007) checks the name with `ProjectNames.isValidName` and not `bootstrap`, and takes the working folder's real path via `SafeFiles.realDirectoryUnlessLink` (link → error).
- Template subfolders are `konsolowa`, `desktopowa`, `mobilna`, `webowa` (`StationPaths.TEMPLATE_SUBFOLDERS`) — equal to `Inf04Part.displayName()`.
- User decisions (2026-12-25): the console template is an IntelliJ project without a build tool; only the folder name changes, contents are copied as-is. On this dev machine all template folders are empty.

## Desired End State

- INF.04 with the console part: after "Usuń projekt — część konsolowa", "Utwórz projekt — część konsolowa" creates `<working>\<name>` as an exact copy of `<templates>\konsolowa` and shows OK.
- Template missing or without any regular file → BŁĄD, nothing created.
- `<working>\<name>` still exists (the delete failed) → BŁĄD, nothing overwritten.
- Interrupted copy → only `<working>\<name>.atlas-nowy` is left; the next run deletes it first and converges.
- Desktop, mobile and web parts → BŁĄD "Tworzenie projektu dla części <x> nie jest jeszcze zaimplementowane".

## What We're NOT Doing

- No renaming inside files (.iml, .idea, sources) — user decision; IntelliJ shows the folder name.
- No generators for desktop/mobile/web (FR-008, FR-009, FR-010) and no build verification (FR-011).
- No preparing or validating template contents beyond "exists and has a file".

## Implementation Approach

`ProjectCreateStep` in `pl.atlas.steps`, structured as a shared copy routine plus a per-part switch: CONSOLE → copy only; other parts → not-implemented error. `App` registers it for `PROJECT_CREATE`.

## Critical Implementation Details

- **Safety checks before anything is written**: name valid (`ProjectNames.isValidName`, not `bootstrap`) → else "Nieprawidłowa nazwa projektu „<name>” — nic nie utworzono"; working real path via `SafeFiles.realDirectoryUnlessLink` (missing working → create it first, as bootstrap does; link → "Folder roboczy jest dowiązaniem — nic nie utworzono (<ścieżka>)"); real template must neither lie in nor contain the real working folder → "Szablon części <x> nie może leżeć w folderze roboczym ani go zawierać (<ścieżka>)".
- **All writes go under the checked real working path**: `<real working>\<name>.atlas-nowy` (deleted first with `SafeFiles.deleteTree`, then `SafeFiles.copyTree(template, fresh)`), then `Files.move(fresh, <real working>\<name>)` (no `REPLACE_EXISTING`). On copy/move failure the fresh copy is deleted (best effort, suppressed).

## Phase 1: Project create step (no UI)

### Overview

The handler with the console generator, fully unit-tested.

### Changes Required:

#### 1. Project create step

**File**: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`

**Intent**: Create the selected part's project from its template; console part only for now.

**Contract**: `public final class ProjectCreateStep implements StepHandler`. For `step.part()` (absent → `IllegalArgumentException`): parts other than CONSOLE → `IOException("Tworzenie projektu dla części <x> nie jest jeszcze zaimplementowane")`. CONSOLE sequence: template = `paths.templates().resolve(part.displayName())`; not a directory → "Szablon części konsolowa nie istnieje (<ścieżka>)"; no regular file (`SafeFiles.containsRegularFile`) → "Szablon części konsolowa jest pusty (<ścieżka>)"; safety checks above; target exists (`NOFOLLOW_LINKS`) → "Folder projektu „<name>” już istnieje — nic nie utworzono (poprzedni projekt nie został usunięty)"; leftovers → "Nie udało się usunąć pozostałości poprzedniego przygotowania (<powód>)"; copy → "Nie udało się skopiować szablonu części konsolowa (<powód>)"; move → "Nie udało się umieścić projektu „<name>” (<powód>)".

#### 2. Unit tests

**File**: `src/test/java/pl/atlas/steps/ProjectCreateStepTest.java`

**Intent**: Pin the copy, the refusals and convergence.

**Contract**: `@TempDir` with templates (`konsolowa` holding `src\Main.java`, `.idea\misc.xml`, `konsola.iml`, a nested folder) and working `<root>\Desktop`. Cases: console project created as an exact copy (same relative files and bytes), no `.atlas-nowy` left; custom name used; missing working folder created; template missing → error; template with only empty folders → error; target exists → error, its contents untouched; leftover `<name>.atlas-nowy` with stale files → deleted, result exact copy; invalid name (``, `..`, absolute) → error, nothing created; working folder that is a junction → error (junction helper assumption); template inside working via a junction → error; a link inside the template → skipped in the copy; desktop/mobile/web → not-implemented error, nothing created; step without part → `IllegalArgumentException`.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms every write lands under the checked real working path and an existing project is never overwritten

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Wiring

### Overview

Register the handler so Przygotuj runs it.

### Changes Required:

#### 1. Handler registration

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Make project creation real in the app.

**Contract**: the runner map contains `StepKind.PROJECT_CREATE → new ProjectCreateStep()`.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- With a sample console template in `C:\AtlasSzablony\konsolowa`, INF.04 console part: delete and create both OK; `Desktop\konsola` is an exact copy of the template and opens in IntelliJ
- Running Przygotuj again recreates `Desktop\konsola` (a file added to it in between is gone)
- With the web part also selected, "Utwórz projekt — część webowa" shows the not-implemented BŁĄD while the console part is OK

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `ProjectCreateStep` all outcomes incl. junctions and leftovers.

### Integration Tests:

- None automated (JavaFX UI).

### Manual Testing Steps:

1. Put a small IntelliJ project (e.g. `src\Main.java`, `.idea`, `.iml`) into `C:\AtlasSzablony\konsolowa`.
2. `mvn javafx:run`, unlock, INF.04, console part, Przygotuj; open `Desktop\konsola` in IntelliJ.
3. Add a file to `Desktop\konsola`, run again; select web as well.

## Performance Considerations

A console template is a few files; copying is instant. Larger templates (React `node_modules`) are FR-010's concern.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-017, open question 1)
- Patterns: `src/main/java/pl/atlas/steps/BootstrapStep.java`, `src/main/java/pl/atlas/steps/ProjectDeleteStep.java`, `src/main/java/pl/atlas/steps/SafeFiles.java`
- FR-007 open risk (create must refuse an existing target): `context/archive/2026-12-25-fr-007-project-delete/plan-brief.md`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Project create step (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — 986ed27
- [x] 1.2 All unit tests pass: `mvn -q test` — 986ed27

#### Manual

- [x] 1.3 Reviewer confirms every write lands under the checked real working path and an existing project is never overwritten — bb9d6bd

### Phase 2: Wiring

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 5fcb7c6

#### Manual

- [x] 2.2 Sample console template: delete and create OK, Desktop\konsola is an exact copy and opens in IntelliJ — bb9d6bd
- [x] 2.3 Re-run recreates Desktop\konsola (an added file is gone) — bb9d6bd
- [x] 2.4 Web part also selected: web create shows not-implemented BŁĄD, console OK — bb9d6bd
