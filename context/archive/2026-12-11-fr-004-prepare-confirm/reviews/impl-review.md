<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-004 Przygotuj with confirmation

- **Plan**: context/changes/fr-004-prepare-confirm/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-11
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 2 warnings, 2 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated criteria were re-run on 2026-12-11: `mvn -q compile` passed and `mvn test` passed 78/78. The user confirmed manual rows 1.3 and 2.2–2.6 in conversation ("fine", "it's working"). Row 2.5 (close guard) was accepted by reading the code, as the plan allows (`App.java:42-51`).

Plan drift: every item is a MATCH. The only extras are two harmless defensive early-returns (`MainController.java:107-109`, `:154`) and three tests the plan didn't list. Threading verified: all UI updates go through `Platform.runLater`. Task's SUCCEEDED/FAILED runs after the queued progress updates, the close guard has no gap, and a run can't start twice.

## Findings

### F1 — Space confirms the destructive dialog

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/MainController.java:175-188
- **Detail**: Making "Anuluj" the default button only moves Enter. The dialog gives initial focus to the first focusable button, and in the Windows button order OK_DONE ("Przygotuj") comes before CANCEL_CLOSE. Space fires the focused button, so pressing Space by habit starts the destructive run. The comment at line 184 says an explicit click is required.
- **Fix**: Give "Anuluj" the initial focus when the dialog is shown (`alert.setOnShown(e -> Platform.runLater(cancelButton::requestFocus))`).
- **Decision**: FIXED: Anuluj gets focus on dialog shown (Platform.runLater(cancelButton::requestFocus)); still the default button, so Enter and Space both cancel.

### F2 — An Error in a handler aborts the rest of the run and leaves rows misleading

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/preparation/PreparationRunner.java:45-50, src/main/java/pl/atlas/MainController.java:208
- **Detail**: `execute` catches only `Exception`. A `LinkageError` (for example a missing JDBC driver class under JPMS, which is realistic once the MySQL handler arrives), an `ExceptionInInitializerError` or a `StackOverflowError` escapes `run()`. The UI unlocks through Task FAILED, but the remaining steps are skipped, which contradicts "a failing step never stops the following ones". The failing row also stays "w toku" and later rows stay "oczekuje".
- **Fix**: In the runner, catch `Exception | LinkageError | StackOverflowError` per step and record it as ERROR. In `onFailed`, mark every row that hasn't finished as "BŁĄD: przerwano". Add a runner test with a handler that throws an Error.
- **Decision**: FIXED: runner catches Exception | LinkageError | StackOverflowError per step; onFailed marks unfinished rows "BŁĄD: przerwano"; test linkageErrorInHandlerIsIsolatedToItsStep (break-checked).

### F3 — Unexpected run failure discards the exception

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/MainController.java:208
- **Detail**: `onFailed` shows a generic text and drops `task.getException()`. The app has no log, so a failure in the field can't be diagnosed.
- **Fix**: Append the exception's class and message to the summary and print the stack trace to stderr.
- **Decision**: FIXED: onFailed prints the stack trace to stderr and appends (ExceptionClass: message) to the summary.

### F4 — OS logoff or shutdown can still kill a run mid-step

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Architecture
- **Location**: src/main/java/pl/atlas/App.java:42-51, src/main/java/pl/atlas/preparation/StepHandler.java
- **Detail**: The close guard covers the X button, Alt+F4 and the taskbar's "Close window". A Windows logoff or shutdown can end the JVM without a close request, which kills the daemon thread mid-step. No abort or persistence by design, so the mitigation belongs in the handlers.
- **Fix**: Document in the `StepHandler` Javadoc that handlers must be safe to re-run after being interrupted (idempotent: delete-then-create).
- **Decision**: FIXED: StepHandler Javadoc requires handlers to be safe to re-run after interruption (delete before create).
