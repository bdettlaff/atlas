<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-019 IntelliJ JDK

- **Plan**: context/changes/fr-019-intellij-jdk/plan.md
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
| Success Criteria | PASS |

Automated: `mvn -q test` PASS (267 tests). Merge run in memory against the real IdeaIC2024.3 jdk.table.xml: existing SDKs kept, well-formed "21" entry added, merge idempotent. Manual: 1.3 covered by this review; 2.2–2.4 pending.

## Findings

### W1 — "No rewrite" held only against Atlas's own output
- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/JdkTableXml.java:288-303
- **Detail**: Text comparison; after IntelliJ re-saves the file (attribute order, " />") Atlas would rewrite it on every run.
- **Fix**: Semantic check `JdkTableXml.isCurrent` (one "21", JavaSDK, homePath, classPath URL set); test with IntelliJ-formatted input asserting bytes unchanged.
- **Decision**: FIXED

### W2 — Process check limitations
- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/IntellijJdkStep.java:177-186
- **Detail**: Unreadable process commands, idea.bat/java.exe launches and a start between check and write are not detected.
- **Fix**: Documented in the class Javadoc (a re-run with IntelliJ closed repairs the entry).
- **Decision**: FIXED (documented)

### W3 — Folders without options modified / created
- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/IntellijJdkStep.java:144
- **Detail**: Stale or look-alike folders got an `options` folder created.
- **Fix**: Only folders that already have `options`; never create it; tests.
- **Decision**: FIXED

### O1 — Version string differs from IntelliJ's
- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/JdkTableXml.java
- **Detail**: "JDK 21.0.13.1" vs IntelliJ's "<vendor> OpenJDK <version>".
- **Fix**: "IMPLEMENTOR OpenJDK JAVA_VERSION" from `release`.
- **Decision**: FIXED

### O2 — UTF-8 BOM not handled
- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/IntellijJdkStep.java:135
- **Detail**: A BOM-prefixed file gives a per-folder error, no damage.
- **Fix**: None needed.
- **Decision**: ACCEPTED

### O3 — Installer runtime must be a full JDK 21
- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: packaging (future change)
- **Detail**: java.home needs `release` MODULES, bin\javac.exe, ideally lib\src.zip; otherwise the step errors safely.
- **Fix**: Recorded in the PRD non-goal for the installer change.
- **Decision**: ACCEPTED
