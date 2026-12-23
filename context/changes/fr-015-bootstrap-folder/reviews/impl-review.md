<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-015 Bootstrap folder

- **Plan**: context/changes/fr-015-bootstrap-folder/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-23
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 4 warnings, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | WARNING |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

## Findings

### F1 — Read-only directory blocks deleteTree; station can get stuck on old files

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/SafeFiles.java:66
- **Detail**: `postVisitDirectory` calls `Files.delete(dir)` directly. Only files go through `deleteEntry`, which clears the read-only flag. A probe with a subfolder set `attrib +r` produced `AccessDeniedException`. Scenario: a student marks a folder inside `bootstrap` read-only. On the next run the swap succeeds, but deleting `.atlas-stary` fails, so the previous student's files stay on the desktop. Every run after that fails in step 3 (cleanup of `.atlas-stary`), and `bootstrap` is never refreshed again. `SafeFiles` will also be the shared deletion primitive for FR-006/FR-007.
- **Fix**: Use `deleteEntry` (clear read-only and retry) for directories too, both in `postVisitDirectory` and on the root/link path, and add a test with a read-only directory.
  - Strength: Removes the cause at the source, for every future user of `SafeFiles`.
  - Tradeoff: Small change, a few lines plus one test.
  - Confidence: HIGH, the probe confirmed it and the mechanism is already used for files.
  - Blind spot: Other causes of an undeletable `.atlas-stary` (e.g. a file locked by antivirus) would still block the refresh. Renaming the leftover aside instead of failing would be a separate, larger change.
- **Decision**: FIXED — postVisitDirectory uses deleteEntry; test deleteTreeClearsReadOnlyDirectories (red without the fix)

### F2 — Template `bootstrap` as a junction into the working folder: self-copy or infinite recursion

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/BootstrapStep.java:49 (copyTree), PathValidator checks only the templates root
- **Detail**: FR-014 validates only the templates root, while `copyTree` and `containsRegularFile` follow a link at the top level. Probe A: `templates\bootstrap` as a junction to `working\bootstrap` makes the step report OK while the previous student's file stays. Probe B: a junction to `working` causes unbounded recursion, because `.atlas-nowy` sits inside the source. 4,100+ nested levels were created in 120 s. Nothing outside the tree was deleted.
- **Fix**: Before copying, check in BootstrapStep that `template.toRealPath()` and `working.toRealPath()` are not equal and that neither contains the other. Otherwise throw "Szablon bootstrap nie może leżeć w folderze roboczym ani go zawierać (<ścieżka>)". Add a test with a junction.
- **Decision**: FIXED — real-path overlap check before any deletion; test templateLinkedIntoWorkingIsErrorAndNothingTouched (red without the fix)

### F3 — The location re-check (`checkedChild`) can never fail

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Adherence
- **Location**: src/main/java/pl/atlas/steps/BootstrapStep.java:86
- **Detail**: `child = working.resolve(name)`, so `child.getParent()` is `working` and the comparison of real paths is always true. The name check compares constants. Written literally from the plan, it protects nothing (both reviewers confirmed). The real junction protection comes from `SafeFiles.deleteTree` (link as root) and `Files.move` (which renames the link, not its contents).
- **Fix**: Remove `checkedChild` and the Javadoc claim, and replace it with the real check from F2 (template vs. working overlap). Add a comment that link safety comes from `SafeFiles`.
- **Decision**: FIXED — checkedChild removed; comment points to SafeFiles/Files.move; overlap guarded by the F2 check

### F4 — deleteTree: race between the root check and the second `toRealPath()`

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/SafeFiles.java:40-44
- **Detail**: Line 40 checks `isLinkedAway(root, …)` (which calls `toRealPath()`), then line 44 calls `root.toRealPath()` again and walks from that result. If `root` is swapped for a junction between the two calls, the walk starts at the target and every child passes the check. Only a process running concurrently in the working folder could exploit this, with that user's own rights. Theoretical, not probed.
- **Fix**: Compute `realRoot` once and use the same value for the check (`!realRoot.equals(expectedRealPath(root))` → delete only the entry) and for the walk.
- **Decision**: FIXED — realRoot computed once (realPathOrNull) and used for both the link check and the walk

### F5 — A failed restore leaves the station without `bootstrap`

- **Severity**: 💬 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/BootstrapStep.java:68-69
- **Detail**: If `move(fresh, target)` and then `restoreOriginal` both fail, `deleteCreated(fresh)` still deletes the new copy. The station is left with only `.atlas-stary` (the previous student's files) and no `bootstrap`.
- **Fix**: Delete `fresh` only when `target` exists after the restore attempt.
- **Decision**: FIXED — .atlas-nowy kept when no bootstrap is in place after the restore attempt (no unit test: the double failure cannot be reproduced reliably)

### F6 — Steps 2–3 errors reach the UI without Polish context

- **Severity**: 💬 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/BootstrapStep.java:40, 45-46
- **Detail**: `createDirectories` and cleanup of the leftovers are not wrapped. For `AccessDeniedException`/`DirectoryNotEmptyException` the user sees a bare path in the step row.
- **Fix**: Wrap them like the other steps, e.g. "Nie udało się usunąć pozostałości poprzedniego przygotowania (<powód>)" and "Nie można utworzyć folderu roboczego (<powód>)".
- **Decision**: FIXED — both calls wrapped with Polish messages

### F7 — Deleting a hard link clears read-only on the file outside the tree

- **Severity**: 💬 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/SafeFiles.java:175
- **Detail**: The read-only attribute is shared by all hard links. Deleting a hard link inside the tree leaves the outside file writable; its contents are not deleted. Creating such a link already requires access to the target.
- **Fix**: Accept; document in the `deleteEntry` Javadoc.
- **Decision**: FIXED — documented in the deleteEntry Javadoc

### F8 — The empty-template test does not check file content

- **Severity**: 💬 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Success Criteria
- **Location**: src/test/java/pl/atlas/steps/BootstrapStepTest.java:87-97
- **Detail**: "Existing folder unchanged" is checked by listing only, without reading the content. Nothing is written on this path, so the risk is minimal.
- **Fix**: Add `assertEquals("<html>", Files.readString(...))`.
- **Decision**: FIXED — content assertion added
