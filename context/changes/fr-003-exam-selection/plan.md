# FR-003 Exam selection Implementation Plan

## Overview

After unlocking, the teacher chooses the exam (INF.03 / INF.04, PRD FR-003) and, for INF.04, which parts to recreate (console, desktop, mobile, web; console checked by default, PRD FR-018). The main screen shows, live, the ordered list of preparation steps this selection implies — the PRD says the teacher meets the business rule at the moment of choosing. No step is executed yet; the "Przygotuj" button and confirmation (FR-004) and the steps themselves (FR-005+) are later changes.

## Current State Analysis

- FR-001 is done (archived `context/archive/2026-12-11-fr-001-pin-unlock/`): `App` routes setup → lock → `main`; `main` is reachable only after successful setup/unlock.
- `src/main/resources/pl/atlas/main.fxml` holds one placeholder label ("Atlas odblokowany — przygotowanie stanowiska (wkrótce)"); `src/main/java/pl/atlas/MainController.java` is empty.
- Controllers are created by `App.createController` (`src/main/java/pl/atlas/App.java`); `MainController` is constructed with no arguments.
- Layering convention from FR-001: logic in a JavaFX-free package with JUnit tests (`pl.atlas.security`), thin FXML controllers on top. `tech-stack.md` requires preparation steps to be separate from the UI.
- Maven is not on PATH; `mvn` below means IntelliJ's bundled Maven with JDK 21:
  `JAVA_HOME="C:/Users/bartl/.jdks/ms-21.0.10" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4.1/plugins/maven/lib/maven3/bin/mvn.cmd"`

## Desired End State

- Main screen after unlock: heading, two radio buttons INF.03 / INF.04 in one toggle group, nothing selected initially.
- With nothing selected the step area shows "Wybierz egzamin".
- INF.03 selected → step list: 1. Wyczyść bazy danych MySQL (poza systemowymi), 2. Wyczyść folder ze screenami, 3. Odtwórz folder „bootstrap” na pulpicie. Part checkboxes hidden.
- INF.04 selected → four part checkboxes appear (konsolowa ✓ by default, desktopowa, mobilna, webowa); step list = the three common steps, then for each checked part in fixed order console → desktop → mobile → web: "Usuń projekt <część>" and "Utwórz projekt <część>".
- INF.04 with no part checked → no step list, message "Zaznacz co najmniej jedną część egzaminu INF.04."
- Checkbox state survives switching INF.04 → INF.03 → INF.04 within the session; nothing is persisted across restarts.

### Key Discoveries:

- `App.createController` (`src/main/java/pl/atlas/App.java`) is the single wiring point; `MainController` stays argument-less.
- PRD Business Logic fixes the step set: INF.03 = MySQL cleanup + screenshots cleanup + bootstrap folder (FR-005, FR-006, FR-015); INF.04 = same + delete/create projects of the selected parts only (FR-007, FR-017, FR-008, FR-009, FR-010).

## What We're NOT Doing

- No "Przygotuj" button, confirmation dialog, step execution or report (FR-004, FR-012 — later changes).
- No step implementations (FR-005–FR-010, FR-015, FR-017) and no offline-build verification step (FR-011 adds its own step later).
- No remembering of the last selection and no settings persistence (user decision: nothing selected on every open).
- No project names or paths in step labels (FR-013/FR-014 settings come later).
- No re-lock (unchanged FR-001 decision).

## Implementation Approach

A JavaFX-free `pl.atlas.preparation` package defines the exam, the parts and a planner that turns a selection into an ordered list of steps with stable ids, plus the validation message for INF.04 without parts. JUnit pins down the order and the validation. `MainController` binds radio buttons and checkboxes to the planner and re-renders the step list on every change.

## Phase 1: Preparation model (no UI)

### Overview

Exam/part enums, step descriptor and the planner, fully unit-tested.

### Changes Required:

#### 1. Exam and parts

**Files**: `src/main/java/pl/atlas/preparation/Exam.java`, `src/main/java/pl/atlas/preparation/Inf04Part.java`

**Intent**: Name the two exams and the four INF.04 parts once, with their Polish display names.

**Contract**: `enum Exam { INF_03, INF_04 }` with `displayName()` → "INF.03" / "INF.04". `enum Inf04Part { CONSOLE, DESKTOP, MOBILE, WEB }` — declaration order is the execution order — with `displayName()` → "konsolowa", "desktopowa", "mobilna", "webowa", and `static Set<Inf04Part> defaults()` → `{CONSOLE}`.

#### 2. Step descriptor

**File**: `src/main/java/pl/atlas/preparation/PreparationStep.java`

**Intent**: Describe one step without executing it, so later changes can attach behaviour by id.

**Contract**: `record PreparationStep(String id, String label)`. Ids: `mysql-clean`, `screenshots-clean`, `bootstrap-recreate`, `project-delete:<part>`, `project-create:<part>` where `<part>` is the lowercase enum name (`console`, `desktop`, `mobile`, `web`). Labels (Polish): "Wyczyść bazy danych MySQL (poza systemowymi)", "Wyczyść folder ze screenami", "Odtwórz folder „bootstrap” na pulpicie", "Usuń projekt — część <displayName>", "Utwórz projekt — część <displayName>".

#### 3. Planner

**File**: `src/main/java/pl/atlas/preparation/PreparationPlanner.java`

**Intent**: Single source of the business rule "exam + parts → ordered steps".

**Contract**:
- `static Optional<String> validate(Exam exam, Set<Inf04Part> parts)` → for `INF_04` with empty `parts`: "Zaznacz co najmniej jedną część egzaminu INF.04."; otherwise empty. `exam` null → `NullPointerException`.
- `static List<PreparationStep> plan(Exam exam, Set<Inf04Part> parts)` → common three steps in order; for `INF_04` then delete+create for each part in `Inf04Part` declaration order (regardless of set iteration order). `parts` ignored for `INF_03`. Invalid selection (per `validate`) → `IllegalArgumentException` with the same message. Returned list is unmodifiable.

#### 4. Unit tests

**File**: `src/test/java/pl/atlas/preparation/PreparationPlannerTest.java`

**Intent**: Pin down the rule and its boundaries.

**Contract**: covers INF.03 → exactly the 3 common steps (parts ignored, also when non-empty); INF.04 + {CONSOLE} → 5 steps; INF.04 + all parts passed in reverse/unordered set → 11 steps in console→desktop→mobile→web order; INF.04 + only WEB → no console steps; INF.04 + empty → `validate` message and `plan` throws; ids unique within a plan; `Inf04Part.defaults()` == {CONSOLE}; returned list unmodifiable.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass (security + preparation): `mvn -q test`

#### Manual Verification:

- Reviewer confirms the step labels and order match PRD Business Logic

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Exam selection screen

### Overview

Replace the placeholder main view with the selection controls and the live step list.

### Changes Required:

#### 1. Main view

**File**: `src/main/resources/pl/atlas/main.fxml`

**Intent**: Layout for exam choice, part checkboxes and step list.

**Contract**: heading "Przygotowanie stanowiska"; label "Egzamin:" with `RadioButton`s `inf03Radio` ("INF.03") and `inf04Radio` ("INF.04") sharing one `ToggleGroup`; a container `partsBox` with label "Części do odtworzenia:" and `CheckBox`es `consoleCheck`, `desktopCheck`, `mobileCheck`, `webCheck` (texts = part display names); a `Label` `stepsHeader` ("Kroki przygotowania:"); a `VBox` `stepsBox` for numbered step labels; a `Label` `messageLabel` for "Wybierz egzamin" / validation message. Placeholder text removed. Window size may need to grow (scene is 640×480 in `App`) — use a `ScrollPane` around the steps if 11 steps don't fit.

#### 2. Controller

**File**: `src/main/java/pl/atlas/MainController.java`

**Intent**: Bind the controls to `PreparationPlanner` and re-render on every change.

**Contract**: no-arg constructor (unchanged wiring in `App`). On `initialize()`: nothing selected, `consoleCheck` selected per `Inf04Part.defaults()`, `partsBox` hidden (`visible`/`managed` false), message "Wybierz egzamin". Listeners on the toggle group and each checkbox call one `refresh()` that: shows `partsBox` only for INF.04; calls `validate`, and on error shows the message and clears `stepsBox`; otherwise renders `plan(...)` as numbered labels ("1. Wyczyść …"). Checkbox state is kept when switching exams. Expose nothing else yet (FR-004 will read the current selection later).

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`
- Placeholder text removed: `grep -r "wkrótce" src/` returns nothing

#### Manual Verification:

- After unlock, no exam is selected and "Wybierz egzamin" is shown; part checkboxes are hidden
- INF.03 shows exactly the 3 common steps, no part checkboxes
- INF.04 shows part checkboxes with only "konsolowa" checked and 5 steps
- Checking all parts shows 11 steps in order konsolowa → desktopowa → mobilna → webowa; unchecking all shows "Zaznacz co najmniej jedną część egzaminu INF.04." and no steps
- Switching INF.04 → INF.03 → INF.04 keeps the checkbox state
- All 11 steps are readable without the window cutting them off

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `PreparationPlanner` order, filtering, validation and immutability; `Inf04Part.defaults()`.

### Integration Tests:

- None automated (JavaFX UI); covered by manual steps.

### Manual Testing Steps:

1. `mvn javafx:run`, unlock with PIN.
2. Walk through nothing → INF.03 → INF.04 → toggle parts → INF.03 → INF.04.
3. Check the all-parts list fits and reads correctly.

## Performance Considerations

None — the planner builds at most 11 small records per change.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-003, FR-018, Business Logic; FR-004 for what follows)
- Prior change: `context/archive/2026-12-11-fr-001-pin-unlock/plan.md` (layering and wiring pattern)
- Wiring: `src/main/java/pl/atlas/App.java` (`createController`)

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Preparation model (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — 3108c8c
- [x] 1.2 All unit tests pass (security + preparation): `mvn -q test` — 3108c8c

#### Manual

- [x] 1.3 Reviewer confirms the step labels and order match PRD Business Logic — 3108c8c

### Phase 2: Exam selection screen

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 2fc7a67
- [x] 2.2 Placeholder text removed: `grep -r "wkrótce" src/` returns nothing — 2fc7a67

#### Manual

- [x] 2.3 After unlock nothing is selected, "Wybierz egzamin" shown, part checkboxes hidden — 2fc7a67
- [x] 2.4 INF.03 shows exactly the 3 common steps, no part checkboxes — 2fc7a67
- [x] 2.5 INF.04 shows part checkboxes with only "konsolowa" checked and 5 steps — 2fc7a67
- [x] 2.6 All parts give 11 steps in order; no parts shows the validation message and no steps — 2fc7a67
- [x] 2.7 Switching INF.04 → INF.03 → INF.04 keeps the checkbox state — 2fc7a67
- [x] 2.8 All 11 steps are readable without the window cutting them off — 2fc7a67
