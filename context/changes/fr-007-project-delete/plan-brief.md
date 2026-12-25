# FR-007 Project delete — Plan Brief

> Full plan: `context/changes/fr-007-project-delete/plan.md`

## What & Why

Before a new INF.04 project is created for a part, the previous student's project of that part must go (PRD FR-007). Only the folders of the selected parts, named from the settings (FR-013), in the working folder are deleted — nothing else (PRD Socrates note, Guardrails).

## Starting Point

The planner already emits "Usuń projekt — część <x>" per selected part; FR-013 delivered the names and validated that `<working>\<name>` is safe; `SafeFiles` deletes trees without following links. The step is not registered yet.

## Desired End State

Przygotuj removes `<working>\<name>` of each selected part (OK), leaves other parts' projects, reports BŁĄD with a "close programs" hint when a file is locked, and refuses (nothing deleted) when the folder's real location breaks the rules at run time.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Folder missing | OK | A re-run after success, or a part never prepared, needs no work |
| Folder is a link | Remove only the link entry | The target is never touched, and the slot is free for the create step |
| Run-time re-check | Real path = `<real working>\<name>`, not bootstrap, no overlap with XAMPP/screenshots/templates | Closes the window between validation and deletion, as in FR-006 |
| Locked file | Stop at first failure, BŁĄD with project, entry and hint | A half-deleted project is unusable anyway; a re-run converges |

## Scope

**In scope:** `pl.atlas.steps.ProjectDeleteStep` with tests; registering it in `App`.

**Out of scope:** creating projects, recycle bin/backup, old names after a rename, killing locking processes.

## Architecture / Approach

Resolve `<working>\<name>`; missing → done; link → delete entry; else one checked real path from `SafeFiles.realDirectoryUnlessLink`, re-check, `SafeFiles.deleteTree` from it.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Project delete step (no UI) | Tested handler | A re-check gap lets a junction redirect the delete |
| 2. Wiring | Step runs from Przygotuj | None beyond Phase 1 |

**Prerequisites:** FR-013 archived (names + rules).
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- After a failed delete the create step (future FR-017 etc.) runs anyway — it must refuse a non-empty target.
- On JDK 26 `SafeFiles.isLink` misses junctions (known, project targets Java 21); a junction there then gives BŁĄD "nie jest folderem" — still nothing deleted (plan-review O1).
- Gradle daemons or IDEs holding files make the step fail until they are closed.

## Success Criteria (Summary)

- Selected parts' project folders are gone after Przygotuj, unselected ones intact.
- Links, locked files and run-time overlaps never cause deletion outside the project folder.
