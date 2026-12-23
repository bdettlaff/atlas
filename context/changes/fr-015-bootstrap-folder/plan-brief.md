# FR-015 Bootstrap folder — Plan Brief

> Full plan: `context/changes/fr-015-bootstrap-folder/plan.md`

## What & Why

Both exams need a fresh "bootstrap" folder with a local Bootstrap copy on the desktop (PRD FR-015). This is the first step that really changes files on the station, so it also establishes how every later step deletes and recreates things safely: only inside its target, never through junctions, and always converging on re-run.

## Starting Point

"Przygotuj" runs the displayed step list through `PreparationRunner`, but no handlers exist — every step ends "niezaimplementowany". The validated `StationPaths` snapshot (FR-014) reaches `startRun` but not the handlers.

## Desired End State

After Przygotuj, `<working folder>\bootstrap` (the desktop with default settings) is an exact copy of `<templates>\bootstrap` and the step shows OK. An empty/missing template or a locked file gives a clear BŁĄD and leaves the existing folder as it was. A leftover from an interrupted run is cleaned up next time.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Destination | `<working folder>\bootstrap` | Reuses a path already validated by FR-014; desktop by default, no OneDrive guessing |
| Empty template | BŁĄD "Szablon bootstrap jest pusty", nothing touched | A student never silently gets an empty folder |
| Replacement order | Copy to `bootstrap.atlas-nowy` → rename old to `.atlas-stary` → rename new into place → delete old | A failed copy or a locked file never destroys the old folder; re-run converges |
| Leftover old copy (derived) | Failing to delete `.atlas-stary` is BŁĄD | Otherwise the previous student's files stay visible on the desktop |
| Links (derived) | Never descend into a directory whose real path leaves the tree; remove only the link | A junction planted on the desktop can't turn the step into deleting system files |
| Handler contract (derived) | `StepHandler.run(step, StationPaths)`; runner passes the snapshot | Handlers use exactly the validated paths, never re-read settings |

## Scope

**In scope:** handler contract with paths; `pl.atlas.steps.SafeFiles` (link-safe copy/delete) and `BootstrapStep` with tests (incl. real junctions and a locked file); registering the handler and passing the snapshot.

**Out of scope:** other steps (screenshots, MySQL, projects), registry/OneDrive desktop resolution, new settings, hiding temp folders.

## Architecture / Approach

JavaFX-free `pl.atlas.steps` package: `SafeFiles` for tree copy/delete that refuses to act through links, and `BootstrapStep` implementing the copy-first swap with a re-check of the target location just before touching it. `App` registers `BOOTSTRAP_RECREATE → BootstrapStep`; `MainController` passes the validated paths into `runner.run`.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Step contract & bootstrap step (no UI) | Tested safe file helper and bootstrap handler | Junction detection on Windows (not reported as symlinks) |
| 2. Wiring | Bootstrap step really runs from Przygotuj | Manual locked-file case depends on the editor actually locking |

**Prerequisites:** FR-014 done (archived); real files in `C:\AtlasSzablony\bootstrap` for the manual test.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- Temporary siblings `bootstrap.atlas-nowy` / `.atlas-stary` are briefly visible on the desktop during a run.
- Some editors don't lock files (VS Code doesn't); the locked-file case is reproducible with Office apps or the unit test.
- `SafeFiles` becomes the shared deletion primitive for FR-006/FR-007 — its link handling must stay strict.

## Success Criteria (Summary)

- After preparation the desktop "bootstrap" folder always equals the template.
- No failure ever leaves the station without a usable "bootstrap" folder or with the previous student's files.
- Nothing outside `<working>\bootstrap` (and its two temp siblings) is ever deleted.
