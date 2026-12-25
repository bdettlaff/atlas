<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-017 Console project

- **Plan**: context/changes/fr-017-console-project/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-25
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 2 warnings, 5 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated: `mvn -q compile` PASS, `mvn -q test` PASS (235 tests). Manual: 1.3 (code-reading) covered by this review; 2.2–2.4 pending (runtime batch).
Plan drift: all planned changes MATCH; accepted adaptations (copy from checked realTemplate, name checked before creating working, displayName in template messages, extra "Nie można utworzyć folderu roboczego" message) are benign.

## Findings

### F1 — Fresh copy swappable for a junction before the move

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectCreateStep.java:86, 100-108
- **Detail**: A junction swapped in for `<name>.atlas-nowy` would be moved into place; later generators would write through it.
- **Fix**: Post-move check `realDirectoryUnlessLink(target) == realWorking\name`, else remove the entry and fail; residual risks listed in the Javadoc; deterministic test via a package-private hook.
- **Decision**: FIXED

### F2 — Leftover `<name>.atlas-nowy` survives a rename or an unprepared part

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectCreateStep.java:93, ProjectDeleteStep
- **Detail**: Only a create with the same name removed the leftover.
- **Fix**: ProjectDeleteStep also removes `<checked real working>\<name>.atlas-nowy` (Atlas-owned: names contain no dot); tests incl. a junction leftover.
- **Decision**: FIXED

### F3 — Working folder created before the overlap check

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectCreateStep.java:71, 76-83
- **Detail**: A refused overlap left a newly created working folder.
- **Fix**: Overlap checked before creation against the projected real path (nearest existing ancestor), re-checked after; test.
- **Decision**: FIXED

### F4 — Raw NIO message from template.toRealPath()

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectCreateStep.java:79
- **Detail**: Untranslated message without context.
- **Fix**: "Nie można ustalić położenia szablonu części <x> (…)".
- **Decision**: FIXED

### F5 — Cleanup of a folder this run did not create

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectCreateStep.java:102
- **Detail**: FileAlreadyExistsException for `fresh` meant another run created it.
- **Fix**: Skip deleteCreated when the exception names `fresh`.
- **Decision**: FIXED

### F6 — Move failure without a hint

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProjectCreateStep.java:108-111
- **Detail**: Antivirus/indexer handles often block the rename.
- **Fix**: Message with "zamknij programy, które mogą go używać, i spróbuj ponownie".
- **Decision**: FIXED

### F7 — Test gaps (leftover/target junctions, leftover file)

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: src/test/java/pl/atlas/steps/ProjectCreateStepTest.java
- **Detail**: Link cases not wired through the step in tests.
- **Fix**: Tests added; break-checked together with F1/F2.
- **Decision**: FIXED
