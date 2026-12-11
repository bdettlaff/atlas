# FR-004 Przygotuj with confirmation Implementation Plan

## Overview

Add the "Przygotuj" button (PRD FR-004): after a confirmation that names the exam and parts and warns that the previous student's data will be deleted, Atlas runs exactly the step list shown on the main screen. Steps run in the background one after another; each step in the list shows a live status (oczekuje / w toku / OK / BŁĄD: przyczyna), which serves as the step report (FR-012). Concrete step behaviour (FR-005+) comes in later changes — until then every step ends as "BŁĄD: Krok jeszcze niezaimplementowany".

## Current State Analysis

- FR-003 is done (archived `context/archive/2026-12-11-fr-003-exam-selection/`). `MainController.refresh()` (`src/main/java/pl/atlas/MainController.java:74-99`) validates, computes `PreparationPlanner.plan(...)`, renders numbered labels and discards the list.
- FR-003 brief left the requirement: execute exactly the displayed plan; dispatch on `PreparationStep.kind()`/`part()` (public `StepKind` enum), not on id strings.
- `PreparationPlanner.plan()` must only be called after `validate()` returned empty (documented contract).
- `App` (`src/main/java/pl/atlas/App.java`) owns the `Stage` and builds controllers in `createController`; `MainController` is currently built with no arguments, `LockController` already receives services via constructor.
- PRD NFRs: teacher always sees which step runs; one failing step does not stop the others.
- `mvn` = IntelliJ's bundled Maven with JDK 21:
  `JAVA_HOME="C:/Users/bartl/.jdks/ms-21.0.10" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4.1/plugins/maven/lib/maven3/bin/mvn.cmd"`

## Desired End State

- Under the step list a "Przygotuj" button, enabled only when a valid step list is shown and nothing is running.
- Click → modal confirmation: "Przygotować stanowisko do <egzamin>[ (części: a, b)]? Dane poprzedniego zdającego zostaną usunięte." with buttons "Przygotuj" and "Anuluj"; "Anuluj" is the default button (Enter cancels).
- Confirm → controls (radios, checkboxes, Przygotuj) disabled; every step shows "oczekuje"; steps run in order on a background thread; the current one shows "w toku"; each ends "OK" or "BŁĄD: <przyczyna>"; a failing step does not stop the next.
- After the run: summary "Zakończono: N OK, M błędów", controls re-enabled, statuses stay until the exam/parts change (which re-renders the plain list); Przygotuj can be run again.
- Closing the window while running is refused with an information dialog "Trwa przygotowanie stanowiska — poczekaj na zakończenie."
- With no handlers registered yet, every step ends "BŁĄD: Krok jeszcze niezaimplementowany".

### Key Discoveries:

- Single wiring point `App.createController`; the close-request hook must live in `App.start` because only it has the `Stage`.
- `StepKind` (public enum) is the dispatch key; `PreparationStep.part()` gives the INF.04 part for per-part kinds.

## What We're NOT Doing

- No real step handlers (FR-005–FR-010, FR-015, FR-017) and no offline-build verification (FR-011).
- No separate report screen, no persisting or exporting the report (PRD FR-012: on-screen is enough).
- No cancel/abort of a running preparation and no per-step retry (re-run repeats all steps).
- No timeouts for hung steps (a hung step can only be stopped by killing the process; accepted with "block closing").
- No re-lock (FR-001 decision unchanged).

## Implementation Approach

A JavaFX-free `PreparationRunner` in `pl.atlas.preparation` maps `StepKind` → `StepHandler`, runs a step list sequentially, isolates failures, and reports status changes through a callback; JUnit covers it with fake handlers. The UI keeps the displayed plan, confirms, runs the runner inside a `javafx.concurrent.Task`, marshals callbacks to the FX thread, and shares a "running" flag with `App` to refuse window close.

## Critical Implementation Details

- **Timing & lifecycle**: runner callbacks arrive on the background thread — every UI update must go through `Platform.runLater`. The running flag must be set to true *before* the Task starts and back to false only after the final summary is rendered (on the FX thread), so the close guard never has a gap.
- **Failure isolation**: catch `Exception` (not `Throwable`) per step; reason = exception message, or the exception class simple name when the message is null/blank.

## Phase 1: Step runner (no UI)

### Overview

Statuses, results, handler interface and the runner with failure isolation and progress callback, fully unit-tested.

### Changes Required:

#### 1. Status and result types

**Files**: `src/main/java/pl/atlas/preparation/StepStatus.java`, `src/main/java/pl/atlas/preparation/StepResult.java`

**Intent**: Name the step states with Polish display text and carry one step's outcome.

**Contract**: `enum StepStatus { PENDING("oczekuje"), RUNNING("w toku"), OK("OK"), ERROR("BŁĄD") }` with `displayName()`. `record StepResult(PreparationStep step, StepStatus status, Optional<String> reason)`; reason present only for `ERROR`; factory helpers allowed.

#### 2. Handler interface

**File**: `src/main/java/pl/atlas/preparation/StepHandler.java`

**Intent**: Contract later changes implement for each `StepKind`.

**Contract**: `@FunctionalInterface interface StepHandler { void run(PreparationStep step) throws Exception; }` — normal return = OK, any exception = ERROR with its message as reason.

#### 3. Runner

**File**: `src/main/java/pl/atlas/preparation/PreparationRunner.java`

**Intent**: Execute a step list in order, isolate failures, report progress.

**Contract**:
- `PreparationRunner(Map<StepKind, StepHandler> handlers)` (defensive copy).
- `List<StepResult> run(List<PreparationStep> steps, Consumer<StepResult> progress)` → for each step in order: emit `RUNNING`, call the handler (missing handler → `ERROR` "Krok jeszcze niezaimplementowany"), emit the final `OK`/`ERROR` result; an exception from one handler never prevents later steps. Returns the final results in step order (unmodifiable). `progress` may be a no-op.
- `static String summary(List<StepResult> results)` → "Zakończono: N OK, M błędów" (Polish plural form may be simplified to "błędów"/"błąd" as long as tests pin it).

#### 4. Unit tests

**File**: `src/test/java/pl/atlas/preparation/PreparationRunnerTest.java`

**Intent**: Pin the runner contract.

**Contract**: all handlers OK → all OK in order; a throwing handler in the middle → that step ERROR with the message, following steps still run (handler call log proves it); missing handler → ERROR "Krok jeszcze niezaimplementowany"; exception with null message → reason is the exception class simple name; progress receives RUNNING then final status for each step, in order; empty runner (no handlers) on a real `PreparationPlanner.plan(...)` list → all ERROR; summary text for mixed results; returned list unmodifiable.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms status texts, the "not implemented" message and the summary wording

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Przygotuj with confirmation and live statuses

### Overview

Button, confirmation, background execution of the displayed plan with inline statuses and summary, locked controls, close guard.

### Changes Required:

#### 1. Shared running flag and close guard

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Refuse closing the window while a preparation runs, and hand the runner + flag to the main controller.

**Contract**: `App` creates one `PreparationRunner` (empty handler map for now — later changes register handlers here) and one `javafx.beans.property.SimpleBooleanProperty preparationRunning`. `createController` passes both to `MainController(PreparationRunner, BooleanProperty)`. In `start`, `stage.setOnCloseRequest`: if running → `event.consume()` and show an information `Alert` "Trwa przygotowanie stanowiska — poczekaj na zakończenie."

#### 2. Main view

**File**: `src/main/resources/pl/atlas/main.fxml`

**Intent**: Add the button and summary area.

**Contract**: `Button` `prepareButton` ("Przygotuj", `onAction="#prepare"`) below the steps `ScrollPane`; `Label` `summaryLabel` next to/below it.

#### 3. Controller

**File**: `src/main/java/pl/atlas/MainController.java`

**Intent**: Keep the displayed plan, confirm, run in background, show live statuses.

**Contract**:
- Constructor `MainController(PreparationRunner runner, BooleanProperty preparationRunning)`.
- `refresh()` stores `currentPlan` (empty list on message paths), renders one row per step (number + label + status label, status empty when not run), clears `summaryLabel`, and sets `prepareButton` disabled when `currentPlan` is empty or running.
- `prepare()`: build confirmation text from selected exam and (INF.04) the checked parts' display names; `Alert` of type CONFIRMATION with custom `ButtonType`s "Przygotuj" (OK_DONE) and "Anuluj" (CANCEL_CLOSE), "Anuluj" made the default button; on confirm: set running true, disable radios/checkboxes/button, set every status to "oczekuje", start a daemon-thread `Task` calling `runner.run(currentPlan, progress)` where progress does `Platform.runLater` to update that step's status label ("w toku", "OK", "BŁĄD: <przyczyna>"); on success/failure of the Task (FX thread): show `PreparationRunner.summary(...)` (or a generic error text if the Task itself failed), re-enable controls, set running false.
- Changing exam/parts after a run re-renders via `refresh()` (statuses cleared).

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- "Przygotuj" is disabled with no exam selected and for INF.04 without parts; enabled when a step list is shown
- Confirmation names the exam (and parts for INF.04); Enter / "Anuluj" cancels without running anything
- After "Przygotuj" in the dialog: controls are disabled, steps go oczekuje → w toku → "BŁĄD: Krok jeszcze niezaimplementowany" one after another, and the summary shows all errors
- Closing the window during a run is refused with the information message (to observe, a run must still be in progress — see Testing Strategy)
- After the run, controls are enabled again; changing exam/parts clears statuses; running again works

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `PreparationRunner`: order, isolation, missing handler, null-message reason, progress sequence, summary, immutability.

### Integration Tests:

- None automated (JavaFX UI).

### Manual Testing Steps:

1. `mvn javafx:run`, unlock, choose INF.04 with two parts, click Przygotuj, check the dialog text, press Enter (cancels).
2. Click Przygotuj → confirm; watch statuses and the summary.
3. Close guard: with instant stub steps the run finishes in milliseconds, so it usually can't be caught by hand. Verify it by reading `App.start` (the close-request handler consumes the event while `preparationRunning` is true); no artificial delay is added to production code. This is what 2.5 accepts.

## Performance Considerations

Stub steps finish instantly; real steps later may take minutes — hence the background Task and progress callback.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-004, FR-012, Non-Functional Requirements)
- Prior change: `context/archive/2026-12-11-fr-003-exam-selection/` (plan-brief Open Risks: FR-004 requirements)
- Wiring: `src/main/java/pl/atlas/App.java`, `src/main/java/pl/atlas/MainController.java:74-99`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Step runner (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — c3accc8
- [x] 1.2 All unit tests pass: `mvn -q test` — c3accc8

#### Manual

- [x] 1.3 Reviewer confirms status texts, the "not implemented" message and the summary wording — c3accc8

### Phase 2: Przygotuj with confirmation and live statuses

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 4d92a33

#### Manual

- [x] 2.2 Przygotuj disabled without a valid step list, enabled with one — 4d92a33
- [x] 2.3 Confirmation names exam and parts; Enter / Anuluj cancels without running — 4d92a33
- [x] 2.4 Confirmed run: controls disabled, statuses progress, summary shows all errors — 4d92a33
- [x] 2.5 Closing the window during a run is refused (or verified by code inspection if the run is too fast) — 4d92a33
- [x] 2.6 After the run controls re-enable; changing selection clears statuses; re-run works — 4d92a33
