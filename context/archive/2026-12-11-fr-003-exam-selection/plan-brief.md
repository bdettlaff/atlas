# FR-003 Exam selection — Plan Brief

> Full plan: `context/changes/fr-003-exam-selection/plan.md`

## What & Why

After unlocking Atlas, the teacher must choose the exam (INF.03 / INF.04) and, for INF.04, which parts to recreate (PRD FR-003, FR-018). The choice decides what will later be deleted and created on the station, so the screen shows the resulting step list right away — the PRD says the teacher meets the rule at the moment of choosing.

## Starting Point

FR-001 (PIN lock) is done and archived; after unlocking, the app shows an empty placeholder main screen. There is no preparation logic yet.

## Desired End State

The main screen offers INF.03 / INF.04 (nothing preselected). INF.04 reveals four part checkboxes with "konsolowa" checked. Below, a numbered list shows exactly which steps a preparation would run, updating live; INF.04 with no part shows a message instead. Nothing is executed yet.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Scope | FR-003 + FR-018 (no "Przygotuj" yet) | The choice becomes meaningful and testable without touching anything destructive |
| Default selection | Nothing selected on every open; no persistence | Rooms mix exams — no preparing the wrong exam by habit |
| INF.04 with no parts | Blocked with "Zaznacz co najmniej jedną część egzaminu INF.04." | An INF.04 prep without projects is almost surely a mistake; INF.03 covers that case |
| Step preview | Live numbered list under the selection | Teacher sees what will be deleted/created before FR-004 exists |
| Step granularity | Separate "Usuń" and "Utwórz" per part; fixed part order console → desktop → mobile → web | Report (FR-012) can show each as OK/error; order independent of click order |
| Step identity | Stable ids (`mysql-clean`, `project-create:console`, …) + Polish labels | Later changes attach behaviour by id |

## Scope

**In scope:** `pl.atlas.preparation` model (Exam, Inf04Part, PreparationStep, PreparationPlanner) with JUnit tests; main screen with radio buttons, part checkboxes, live step list and validation message.

**Out of scope:** "Przygotuj" + confirmation (FR-004), step execution and report (FR-005+, FR-012), offline build verification step (FR-011), remembering selection, project names/paths in labels (FR-013/014).

## Architecture / Approach

A JavaFX-free planner turns (exam, parts) into an ordered, unmodifiable list of `PreparationStep(id, label)` and validates the INF.04-without-parts case. `MainController` (still argument-less, wired via `App.createController`) listens to the controls and re-renders the list through the planner.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Preparation model (no UI) | Tested rule exam + parts → ordered steps | Step labels/ids become a contract later changes depend on |
| 2. Exam selection screen | Working selection with live step list | 11 steps may not fit the 640×480 window |

**Prerequisites:** FR-001 merged (done); IntelliJ's bundled Maven with JDK 21.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- Step list omits offline build verification (FR-011); its change must add a step, which changes the list the teacher sees.
- Labels don't include project names from settings yet; FR-013 may want "Utwórz projekt <nazwa>".
- FR-004 requirement (impl-review F2): execute exactly the step list the teacher saw — store the plan computed in `MainController.refresh()` and run that, rather than re-reading the controls and re-planning. Dispatch on `PreparationStep.kind()`/`part()` (impl-review F1), not on id strings.

## Success Criteria (Summary)

- After unlocking, the teacher must pick an exam before any steps are shown.
- The list matches PRD Business Logic for every combination of exam and parts.
- INF.04 cannot end up with an empty selection unnoticed.
