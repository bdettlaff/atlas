# FR-004 Przygotuj with confirmation — Plan Brief

> Full plan: `context/changes/fr-004-prepare-confirm/plan.md`

## What & Why

The teacher needs one button that prepares the station for the chosen exam, but only after confirming that the previous student's data will be deleted (PRD FR-004). This change builds the button, the confirmation and the step-running engine that every later step (FR-005+) plugs into, with a live per-step status that doubles as the report (FR-012).

## Starting Point

After unlocking, the main screen shows the exam/part selection and a live step list (FR-003), but nothing runs. Steps have a typed `StepKind`; the displayed plan is computed and discarded.

## Desired End State

A "Przygotuj" button under the step list opens a confirmation naming the exam and parts ("Anuluj" is default). Confirming runs exactly the displayed steps in the background; each step shows oczekuje → w toku → OK / BŁĄD: przyczyna, and a summary appears at the end. Controls are locked while running and the window can't be closed. Until real steps exist, every step ends "BŁĄD: Krok jeszcze niezaimplementowany".

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Report scope | Inline status per step + summary = the FR-012 report | Covers "teacher sees which step runs" and the report in one place |
| Steps without implementation | BŁĄD "Krok jeszcze niezaimplementowany" | Never claims a station is ready when nothing ran; proves failure isolation |
| Confirmation | Modal dialog naming exam and parts, "Anuluj" default | Catches wrong-exam mistakes; Enter can't confirm by accident |
| Closing during run | Refused with an information message | No half-prepared station from an accidental close |
| After run | Results stay until selection changes; re-run allowed | Teacher reads the report, fixes, retries on the same station |
| Execution model (derived) | JavaFX-free `PreparationRunner` (handlers by `StepKind`, failure isolation, progress callback) run in a background `Task` | Testable without UI; long future steps won't freeze the window |

## Scope

**In scope:** `StepStatus`, `StepResult`, `StepHandler`, `PreparationRunner` + tests; Przygotuj button, confirmation, background run with inline statuses and summary, locked controls, close guard in `App`; storing and running the displayed plan.

**Out of scope:** real step handlers (FR-005+), offline build check (FR-011), separate/persisted report, cancel/abort, per-step retry, step timeouts.

## Architecture / Approach

`App` creates the runner (empty handler map for now) and a shared `preparationRunning` flag, passes both to `MainController`, and consumes window-close requests while the flag is true. `MainController` keeps the displayed plan, confirms, and runs the runner in a `Task`; progress callbacks are marshalled to the FX thread with `Platform.runLater`.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Step runner (no UI) | Tested engine: order, isolation, "not implemented", progress, summary | Handler contract becomes what every later step implements |
| 2. Przygotuj UI | Button, confirmation, live statuses, close guard | Threading mistakes (UI updates off the FX thread, gaps in the close guard) |

**Prerequisites:** FR-003 done (archived); IntelliJ's bundled Maven with JDK 21.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- A hung future step can only be stopped by killing the process (no timeout/cancel by decision).
- With stub steps the run is instant, so the close guard is hard to observe manually; accepted via code inspection.
- Re-run repeats every step, including ones that already succeeded.

## Success Criteria (Summary)

- Nothing is deleted or created without an explicit confirmation that names the exam and parts.
- The teacher sees, step by step, what is running and what failed, and why.
- An unfinished preparation cannot be interrupted by closing the window.
