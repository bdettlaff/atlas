<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-020 Desktop Toolkit

- **Plan**: context/changes/fr-020-desktop-toolkit/plan.md
- **Reviewed phases**: 1, 2
- **Commits**: 40a1632 (p1), 92f4bda (p2)
- **Date**: 2026-12-27
- **Verdict**: APPROVED
- **Findings**: 0 critical, 0 warnings, 0 observations

## Plan adherence

| Plan item | Status |
|---|---|
| `DesktopToolkit` enum (displayName, folder, defaultToolkit) | ✓ matches |
| `PreparationStep` toolkit component, invariant (desktop create ⇔ toolkit), 3-arg constructor, `projectCreate(part, toolkit)`, id unchanged | ✓ matches |
| `PreparationPlanner.plan(exam, parts, toolkit)`, 2-arg delegates to JavaFX | ✓ matches |
| `ProjectCreateStep` resolves `desktopowa\<folder>`, messages "desktopowa (<toolkit>)", safety checks untouched | ✓ matches (overlap check uses the variant's real path, so a link at `desktopowa` or the variant is still checked) |
| Main screen radio row, default JavaFX, disabled without desktop part and during a run, confirmation names toolkit | ✓ matches |
| Templates moved/created, compile offline | ✓ (javac on both) |
| PRD FR-020 | ✓ |

## Checks

- Console/mobile/web: create path unchanged (console still `<templates>\konsolowa`, mobile/web not implemented); delete step untouched (criterion 1.2 ✓).
- Tests: 280 pass; deliberate break (always `javafx`) turned the Swing and missing-variant tests red.
- No new patterns; radio group mirrors the exam radio wiring.
