# FR-006 Screenshots clean — Plan Brief

> Full plan: `context/changes/fr-006-screenshots-clean/plan.md`

## What & Why

Both exams start with an empty screenshots folder (PRD FR-006); today a teacher empties it by hand on every station. This change makes the "Wyczyść folder ze screenami" step real, deleting only inside the configured folder and never through a link.

## Starting Point

FR-015 gave handlers the validated `StationPaths` snapshot and added `SafeFiles` (link-safe delete). Only the bootstrap step is registered; the screenshots step ends "niezaimplementowany".

## Desired End State

After Przygotuj the screenshots folder (`Desktop\screeny` by default) exists and is empty, and the step shows OK. A locked file gives BŁĄD naming it while everything else is still deleted; the next run finishes the job. A folder that turned into a link or overlaps another configured folder at run time gives BŁĄD and nothing is deleted.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| What "clean" means | Delete the contents, keep the folder; create it if missing | Students and screenshot tools expect the folder to be there |
| Undeletable entry | Best effort: delete everything else, then BŁĄD with count and first failure | Screenshots are independent files; fewer leftovers is strictly better, and a re-run converges |
| Folder is a link at run time | BŁĄD, nothing deleted | A junction planted after validation must not redirect the delete |
| Re-check before deleting (derived) | Real path must not equal/contain XAMPP, templates or working, nor lie in XAMPP/templates | Closes the FR-014 open risk with the same rules the validator applies |
| Link test (derived) | Public `SafeFiles.isLink`, same definition as `deleteTree` | One definition of "link" for all steps |

## Scope

**In scope:** `SafeFiles.isLink`; `pl.atlas.steps.ScreenshotsCleanStep` with tests (real junctions, locked file); registering the handler in `App`.

**Out of scope:** validator changes (screenshots ≠ `<working>\bootstrap` stays an open FR-014 risk), recycle bin/archiving, file-type filtering, MySQL and project steps.

## Architecture / Approach

`ScreenshotsCleanStep` creates the folder if missing, refuses a link, re-checks its real path against the other three folders, then lists its direct children from that real path and deletes each with `SafeFiles.deleteTree`, collecting failures into one error. `App` adds it to the runner map.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Screenshots clean step (no UI) | Tested handler + `SafeFiles.isLink` | A re-check gap lets a junction redirect the delete |
| 2. Wiring | Step runs from Przygotuj | None beyond Phase 1 |

**Prerequisites:** FR-015 archived (contract, `SafeFiles`); settings valid for manual tests.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- If the screenshots folder is set to `<working>\bootstrap`, the two steps act on the same folder; harmless (nothing outside configured folders is touched) but confusing — left to a validator change.
- Hidden files like `desktop.ini` are deleted too; Windows recreates them as needed.

## Success Criteria (Summary)

- After Przygotuj the screenshots folder is empty and the step shows OK.
- Locked files and links never cause deletion outside the folder or loss of the folder itself, and a re-run converges.
