<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-007 Project delete

- **Plan**: context/changes/fr-007-project-delete/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-25
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 3 warnings, 3 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

Automated: `mvn -q compile` PASS, `mvn -q test` PASS (219 tests). Manual: 1.3 (code-reading) covered by this review; 2.2–2.4 pending (runtime batch).
Plan drift: all planned changes MATCH; accepted adaptations (templates test via junction on the working path, 3 extra tests, "<entry>: <reason>" format, BootstrapStep.FOLDER reused, unresolvable-folder message for XAMPP/screenshots/templates) are benign.

## Findings

### F1 — Location re-check is a tautology; working-folder junction redirects the delete

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectDeleteStep.java:39, 73-74
- **Detail**: realDirectoryUnlessLink(working\name) always equals realWorking\name; a Desktop replaced by a junction after validation sent the delete to `<target>\<name>`.
- **Fix**: Take the working folder's real path via `SafeFiles.realDirectoryUnlessLink` (link → BŁĄD, nothing deleted), act on `<checked real working>\<name>`, document the ancestor-junction residual risk like ScreenshotsCleanStep.
  - Strength: Closes the realistic case (Desktop itself swapped) with the existing helper.
  - Tradeoff: Ancestor junctions stay a documented residual risk.
  - Confidence: HIGH — junction test added.
  - Blind spot: Ancestors above the working folder.
- **Decision**: FIXED

### F2 — Step trusts the project name

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectDeleteStep.java:38-39
- **Detail**: An empty name resolved to the working folder itself; an absolute name to anywhere — only the main-screen gate stopped it.
- **Fix**: Single name rule `ProjectNames.isValidName` (shared with PathValidator); the step refuses invalid names and `bootstrap` before resolving.
- **Decision**: FIXED

### F3 — deleteTree resolves the checked path again

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/SafeFiles.java:77-94
- **Detail**: A parent swapped between the check and the walk is not caught (NIO cannot pin ancestors).
- **Fix**: Document as residual risk in the class Javadoc.
- **Decision**: FIXED

### F4 — Misleading link-branch message

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectDeleteStep.java:44-52
- **Detail**: isLink is also true when toRealPath fails on a real folder; "Nie można usunąć dowiązania" was misleading.
- **Fix**: "Nie można usunąć projektu „<name>” (<powód>)".
- **Decision**: FIXED

### F5 — Overlap check fails open on undeterminable existence

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectDeleteStep.java:87
- **Detail**: Files.exists false on access denied skipped the check.
- **Fix**: Skip only on Files.notExists; otherwise refuse.
- **Decision**: FIXED

### F6 — Test gaps for F1/F2

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: src/test/java/pl/atlas/steps/ProjectDeleteStepTest.java
- **Detail**: No test for a working-folder junction or for invalid names reaching the step.
- **Fix**: Tests added (junction on Desktop; "", "..", absolute, CON, a/b) — break-checked.
- **Decision**: FIXED
