<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-013 Project names

- **Plan**: context/changes/fr-013-project-names/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-25
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 1 warning, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated: `mvn -q compile` PASS, `mvn -q test` PASS (204 tests). Manual: 1.3 (code-reading) covered by this review; 2.2–2.4 pending (runtime batch).
Plan drift: all planned changes MATCH; accepted adaptations (Field.instrumental, quoted part name in the duplicate message, overlap skipped for relative paths, projectKey helper) are benign.

## Findings

### F1 — Project folder not pinned inside the working folder

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/PathValidator.java:149-154
- **Detail**: Only overlaps with XAMPP/screenshots/templates were checked; an existing junction `<working>\web` → `D:\dane` or a system folder passed, and FR-007's delete would target it.
- **Fix**: Require the project folder's real path to equal `<real working>\<name>` and apply the system-location rules to it; junction tests.
- **Decision**: FIXED

### F2 — COM0 / LPT0 not reserved

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/PathValidator.java:39-40
- **Detail**: Current Windows docs list COM0/LPT0 as reserved.
- **Fix**: `COM[0-9]|LPT[0-9]`, added to the test.
- **Decision**: FIXED

### F3 — No MAX_PATH budget for project contents

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/PathValidator.java:149
- **Detail**: A deep working folder plus project contents (node_modules, Gradle) may exceed 260 characters during create/delete.
- **Fix**: Handled where the files are touched — noted for FR-007 / generators (NIO handles long paths; partial failures are reported).
- **Decision**: FIXED (documented in plan-brief Open Risks)

### F4 — Name errors hidden while a path field fails to parse

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: src/main/java/pl/atlas/SettingsController.java:137-140
- **Detail**: Pre-existing early return; name errors show on the next save. No safety effect.
- **Fix**: None needed — existing save flow kept.
- **Decision**: ACCEPTED

### F5 — Typed path edits leave a stale "Zapisano"

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: src/main/java/pl/atlas/SettingsController.java:66
- **Detail**: Name fields cleared "Zapisano" on edit, path fields only via "Wybierz…".
- **Fix**: Same text listener on the four path fields.
- **Decision**: FIXED
