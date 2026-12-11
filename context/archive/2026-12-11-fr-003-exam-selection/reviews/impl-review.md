<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-003 Exam selection

- **Plan**: context/changes/fr-003-exam-selection/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-11
- **Verdict**: APPROVED
- **Findings**: 0 critical, 1 warning, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | PASS |
| Architecture | WARNING |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated criteria re-run on 2026-12-11: `mvn -q compile` passed, `mvn test` passed 52/52, and `grep -r "wkrótce" src/` found nothing. Manual rows 1.3 and 2.3–2.8 are ticked; the user confirmed them in conversation ("it's fine", "program is working").

Plan drift: every item is MATCH. Two small additions support the plan: `stepsHeader` is hidden while a message is shown, and the checkbox texts are set from `displayName()`. No exception from the planner can reach the FX thread from `refresh()`, because `validate` runs before `plan`.

## Findings

### F1 — Step identity is a free-form string, and later code can't use the constants

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Architecture
- **Location**: src/main/java/pl/atlas/preparation/PreparationStep.java:8-25
- **Detail**: The `id` is a free-form `String` in a public record. The constants (`MYSQL_CLEAN` and the rest) and the factories `projectDelete`/`projectCreate` are package-private. FR-004/005, written outside `pl.atlas.preparation`, would have to match on literal strings such as `"project-create:console"`, so a typo becomes a silent "no behaviour for this step" at runtime. Record equality also includes `label`, so changing the wording of a label would break any map keyed on a step.
- **Fix A ⭐ Recommended**: Add a public `enum StepKind { MYSQL_CLEAN, SCREENSHOTS_CLEAN, BOOTSTRAP_RECREATE, PROJECT_DELETE, PROJECT_CREATE }`. Change the record to `PreparationStep(StepKind kind, Optional<Inf04Part> part, String label)`, keep `id()` as a derived method that returns the same strings as today, and update the tests.
  - Strength: Later code can dispatch on `kind()`/`part()` with a `switch` that the compiler checks; ids and labels stay exactly as they are now.
  - Tradeoff: Changes the record's shape, touching about 3 files plus tests; it's cheapest now, before anything depends on it.
  - Confidence: HIGH — the change is local to the package, and the UI only uses `label()`.
  - Blind spot: FR-004 may choose a different execution design anyway.
- **Fix B**: Make the constants and factories public, add a compact constructor that validates the id format, and document "key on `id()`, not the record".
  - Strength: Minimal change.
  - Tradeoff: Dispatch is still on strings, and the risk of typos remains.
  - Confidence: MEDIUM.
  - Blind spot: None significant.
- **Decision**: FIXED (Fix A): new public StepKind enum; PreparationStep(kind, Optional<Inf04Part> part, label) with compact-constructor check that kind and part agree; id() derived (same ids); constants/factories public.

### F2 — The current plan isn't stored for FR-004

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Architecture
- **Location**: src/main/java/pl/atlas/MainController.java:69-94
- **Detail**: `refresh()` turns the plan into labels and throws the list away. FR-004 would have to rebuild the selection from the controls and call `plan()` again, which is a second path that could drift from what the teacher saw. This is not a defect; the plan said "Expose nothing else yet".
- **Fix**: Note it in plan-brief Open Risks as an FR-004 requirement: run exactly the list that was displayed, stored in `refresh()`.
- **Decision**: FIXED: FR-004 requirement added to plan-brief Open Risks (execute the displayed plan; dispatch on kind()/part()).

### F3 — `plan()` throws if called without `validate()` first

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/preparation/PreparationPlanner.java:34-37
- **Detail**: This is safe today because of the call order in `MainController`. A future handler that calls `plan()` directly would let an `IllegalArgumentException` escape on the FX thread.
- **Fix**: In the Javadoc of `plan()`, state that callers must run `validate()` first and get an empty result.
- **Decision**: FIXED: plan() Javadoc states validate-first contract.

### F4 — Radio button texts are hard-coded, but checkbox texts come from the enum

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: src/main/resources/pl/atlas/main.fxml:21-22, src/main/java/pl/atlas/MainController.java:106-115
- **Detail**: Checkboxes take their text from `Inf04Part.displayName()` through an `EnumMap`. The radio buttons are hard-coded "INF.03"/"INF.04" and mapped to exams by comparing fields one by one.
- **Fix**: Map the radio buttons with an `EnumMap<Exam, RadioButton>` and set their text from `Exam.displayName()`, the same way as the checkboxes.
- **Decision**: FIXED: radios mapped via EnumMap<Exam, RadioButton>, text from Exam.displayName(); selectedExam() uses the map.

### F5 — Tests don't check the desktop/mobile/web labels or the id format

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: src/test/java/pl/atlas/preparation/PreparationPlannerTest.java:49-50, 90-93
- **Detail**: Only the console labels are asserted, and `displayNames()` skips CONSOLE. Nothing protects the format of the step ids, which are the contract later changes rely on. `idsAreUniqueWithinPlan` repeats what the exact-list assertion already checks.
- **Fix**: Add a parameterised test over every `Inf04Part` that checks the delete/create labels and ids, plus a test that every id matches `^[a-z-]+(:[a-z]+)?$`.
- **Decision**: FIXED: parameterised per-part test (kind, part, id, label), id format test (break-checked: id from displayName → 7 failures), common-step kind test, kind/part agreement test, CONSOLE display name; redundant uniqueness test replaced.
