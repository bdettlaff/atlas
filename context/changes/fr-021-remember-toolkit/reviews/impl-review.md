<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-021 Remember Desktop Toolkit

- **Plan**: context/changes/fr-021-remember-toolkit/plan.md
- **Reviewed phases**: 1
- **Commits**: 6d2cc38 (p1)
- **Date**: 2026-12-27
- **Verdict**: APPROVED
- **Findings**: 0

## Plan adherence

- `UiPreferences` (node `pl/atlas`, key `desktop.toolkit`, enum-name match, default JavaFX, write failure printed and swallowed, also when the node is removed) ✓
- `MainController` selects the stored toolkit and saves on each non-null selection change before refresh; `App` creates one instance ✓
- Tests: empty, round-trip across instances, unknown value, removed node; 284 pass; deliberate break (never matching the stored value) turned the round-trip test red.
