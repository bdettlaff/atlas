# FR-017 Console project — Plan Brief

> Full plan: `context/changes/fr-017-console-project/plan.md`

## What & Why

Every INF.04 session needs a fresh console Java 21 project (PRD FR-017). The teacher prepares a template once; Atlas copies it under the configured name, offline.

## Starting Point

FR-007 deletes the old project; the create step is not implemented. `BootstrapStep` already copies a template safely; FR-013 provides the names.

## Desired End State

"Utwórz projekt — część konsolowa" makes `<working>\<name>` an exact copy of `<templates>\konsolowa` (OK). Missing/empty template, an existing target, a linked working folder or an overlapping template → BŁĄD, nothing created. Other parts report "nie jest jeszcze zaimplementowane".

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Template form | IntelliJ project without build tool (user) | No dependencies, so it works offline by construction |
| Name handling | Folder name only, contents unchanged (user) | Works for any template; renames can come later if needed |
| One handler for all parts | `ProjectCreateStep`, console now, others "not implemented" | The runner maps step kinds, not parts |
| Existing target | BŁĄD, never overwrite | A failed delete must not mix two students' projects |
| Copy strategy | `.atlas-nowy` sibling, then move | Interrupted runs leave nothing half-made in place; re-run converges |

## Scope

**In scope:** `ProjectCreateStep` (console), tests, registration in `App`.

**Out of scope:** desktop/mobile/web generators, renames inside files, build verification, template preparation.

## Architecture / Approach

Validate name, working folder (not a link) and template; delete a leftover `<name>.atlas-nowy`; `SafeFiles.copyTree` into it; `Files.move` to `<real working>\<name>`.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Project create step (no UI) | Tested handler | Writing outside the checked working path |
| 2. Wiring | Step runs from Przygotuj | Template on the station not prepared |

**Prerequisites:** FR-007 and FR-013 archived; a console template in `C:\AtlasSzablony\konsolowa` for manual tests.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- Template folders are empty on the dev machine; manual tests need a sample project.
- JavaFX in a no-build project works only if the template bundles the JavaFX SDK (teacher's choice); Swing is in the JDK.

## Success Criteria (Summary)

- A fresh console project from the template appears under the configured name after every Przygotuj.
- Nothing is ever overwritten or written outside the working folder.
