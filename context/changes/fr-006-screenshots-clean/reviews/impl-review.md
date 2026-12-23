<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-006 Screenshots clean

- **Plan**: context/changes/fr-006-screenshots-clean/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-23
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 2 warnings, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | WARNING |

Automated: `mvn -q compile` PASS, `mvn -q test` PASS (158 tests, 0 skipped). Manual: 1.3 (code-reading) covered by this review; 2.2–2.4 pending (runtime batch).
Plan drift: all 4 planned changes MATCH; accepted adaptations (drive-root message, extra "nie można ustalić położenia / odczytać" messages, isLink false for a root) are benign EXTRA.

## Findings

### F1 — Link check and listing use two different real-path resolutions

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ScreenshotsCleanStep.java:42-57
- **Detail**: `SafeFiles.isLink(screenshots)` resolves the real path, then `checkedRealPath` calls `toRealPath()` again and empties that result. A junction swapped in between redirects the delete to a target checked only against XAMPP/templates/working. The class Javadoc claims the listing uses "that checked real path", which is not true. Window is tiny, but `deleteTree` already avoids exactly this.
- **Fix**: Add `SafeFiles.realDirectoryUnlessLink(Path)` returning the real path only when it is not a link; use that single value for the link check, overlap check and listing; `isLink` and `deleteTree` reuse it.
  - Strength: Same "walk from the checked real path" pattern as `deleteTree`; removes the gap.
  - Tradeoff: One more public helper in `SafeFiles`.
  - Confidence: HIGH — mechanical refactor covered by existing junction tests.
  - Blind spot: Ancestor swaps after resolution (see F3) remain.
- **Decision**: FIXED

### F2 — "Containing working" test never reaches the working branch

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: src/test/java/pl/atlas/steps/ScreenshotsCleanStepTest.java:153
- **Detail**: screenshots = `<root>` also contains XAMPP, so the XAMPP check fires first and the test asserts only a prefix; the `folder roboczy` containment branch is untested.
- **Fix**: Use working = `<root>\szkola\Desktop`, screenshots = `<root>\szkola`, assert the full "…na folder roboczy — nic nie usunięto (" prefix.
- **Decision**: FIXED

### F3 — Parent junction planted after validation is a residual risk

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ScreenshotsCleanStep.java (class Javadoc)
- **Detail**: A junction on a parent of the screenshots folder is accepted by design; the re-check covers only the three configured folders, not PathValidator's system rules. NIO has no handle-based way to pin ancestors.
- **Fix**: Document it as residual in the class Javadoc.
- **Decision**: FIXED

### F4 — Deletion error repeats the path

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ScreenshotsCleanStep.java:116-118
- **Detail**: `FileSystemException.getMessage()` already starts with the full path: "pierwszy: otwarty.png: C:\…\otwarty.png: …".
- **Fix**: Use `FileSystemException.getReason()` when present for the deletion message.
- **Decision**: FIXED

### F5 — deleteTree duplicates the new link test

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: src/main/java/pl/atlas/steps/SafeFiles.java:63-65
- **Detail**: The root check in `deleteTree` repeats `isLink`'s logic.
- **Fix**: Let `deleteTree` use the helper from F1.
- **Decision**: FIXED

### F6 — No test for screenshots inside XAMPP

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: src/test/java/pl/atlas/steps/ScreenshotsCleanStepTest.java
- **Detail**: The XAMPP "inside" branch shares code with templates but is not pinned.
- **Fix**: Add a test with screenshots = `<xampp>\screeny`.
- **Decision**: FIXED
