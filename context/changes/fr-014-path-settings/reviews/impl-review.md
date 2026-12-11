<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-014 Path settings

- **Plan**: context/changes/fr-014-path-settings/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-11
- **Verdict**: REJECTED
- **Findings**: 1 critical, 4 warnings, 1 observation

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | FAIL |
| Architecture | WARNING |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated criteria were re-run on 2026-12-11: `mvn -q compile` passed and `mvn test` passed 112/112. The user confirmed manual rows 1.3 and 2.2–2.7 in conversation ("go on", "looks ok").

Plan drift: every item is a MATCH. The small extras are a `user.home` fallback, a version check, field-parse messages and additional tests. The verdict is REJECTED because of a safety gap in the plan's rule design, not because of drift. Path rules compare path *text*, while Windows resolves trailing dots and 8.3 names when it opens a path. This was reproduced on the dev machine (JDK 21): `C:\Windows.` and `C:\Windows.\Temp` have `isDirectory=true` and real path `C:\Windows…` but do not start with `C:\Windows`; `C:\PROGRA~1` has real path `C:\Program Files`.

## Findings

### F1 — Trailing dots and 8.3 short names bypass every system-location rule

- **Severity**: ❌ CRITICAL
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/PathValidator.java:77-105, :139-141
- **Detail**: `clean()` only calls `toAbsolutePath().normalize()`, which works on text. Windows strips trailing dots and expands `~` short names when it opens a path. A student who edits `settings.properties` can set `path.screenshots=C:\Windows.\Temp` or `path.working=C:\PROGRA~1\x`, and Przygotuj unlocks. Future deletion steps would then act inside system folders. The same trick bypasses the overlap rules (`C:\AtlasSzablony.` vs `C:\AtlasSzablony`).
- **Fix A ⭐ Recommended**: Two layers. (1) Syntactic: reject any path element that ends in `.` or a space, or contains `~`. (2) Canonical: also run every rule against the real path of the deepest existing ancestor (`toRealPath()` of the longest existing prefix, plus the remaining non-existing elements), so whatever Windows actually opens is what gets checked.
  - Strength: The syntactic layer is deterministic and testable anywhere; the canonical layer catches what text checks miss, including junctions and redirects.
  - Tradeoff: It reverses the plan's "no `toRealPath`" exclusion; there's more code and more tests, and validation does more file I/O.
  - Confidence: HIGH — reproduced on this machine.
  - Blind spot: `toRealPath` on unreachable UNC paths can block (see F5).
- **Fix B**: Syntactic layer only (reject trailing `.`/space and `~` in any element).
  - Strength: Small, pure-text, no extra I/O.
  - Tradeoff: Junctions and other aliases a text check can't see remain open (accepted earlier as out of scope).
  - Confidence: HIGH for the reproduced cases.
  - Blind spot: Aliasing forms not yet thought of.
- **Decision**: FIXED (Fix A): elements ending in "."/space or containing "~" rejected; all system and overlap rules also run on the real path of the deepest existing ancestor (toRealPath). Verified with the real validator: `C:\Windows.`, `C:\Windows.\Temp`, `C:\PROGRA~1\x` rejected; break-check (real-path lookup disabled) turned 3 tests red.

### F2 — Loopback admin shares alias the local drive

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/PathValidator.java:77-105
- **Detail**: `\\localhost\C$\Windows` passes and is a directory here (admin account). UNC was allowed meaning *network* shares; a loopback or admin-share path is just the local drive under another name.
- **Fix**: Reject UNC paths whose host is `localhost`, `127.0.0.1`, `::1`, `.`, `?` or this computer's name, and any share whose name ends in `$`.
- **Decision**: FIXED: UNC hosts localhost/127.0.0.1/::1/./?/COMPUTERNAME and shares ending in $ rejected (other aliases of this machine noted in plan-brief Open Risks).

### F3 — Other user profiles and C:\Users\Public/Default are allowed

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/SystemLocations.java:60-68
- **Detail**: The profiles root (`C:\Users`) is only on the equal-or-contain list, so `C:\Users\Public`, `C:\Users\Default` or another teacher's profile is accepted, even as the screenshots folder, whose contents will be deleted.
- **Fix**: Reject paths inside the profiles root unless they are inside the current user profile (the Desktop defaults keep working).
- **Decision**: FIXED: paths inside the profiles root are rejected unless inside the current user profile (`C:\Users\Public\x` rejected; Desktop defaults pass).

### F4 — Protected locations come only from environment variables

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/settings/SystemLocations.java:23-30
- **Detail**: `WINDIR`/`ProgramFiles` come from the process environment. User-level variables can be edited without admin rights and override them at the next login, for example `WINDIR=C:\nic`. A 32-bit JVM would also see `ProgramFiles` as `(x86)`.
- **Fix**: Protect the union of the environment values and fixed locations: `SystemRoot`, `C:\Windows`, `ProgramW6432`, `C:\Program Files`, `C:\Program Files (x86)`, `C:\ProgramData`, `C:\Users`.
- **Decision**: FIXED: protected locations are the union of env values and fixed `C:\Windows`, `SystemRoot`, `ProgramW6432`, `C:\Program Files`, `C:\Program Files (x86)`, `C:\ProgramData`, `C:\Users`.

### F5 — Blocking file checks on the FX thread on every selection change

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Architecture
- **Location**: src/main/java/pl/atlas/MainController.java:124-137, :205-211
- **Detail**: `refresh()` reloads and revalidates the settings on every exam/part click, with up to 7 `Files.isDirectory` calls (more once F1 adds real-path lookups). An allowed but unreachable UNC path can block for the SMB timeout, freezing the UI on every click.
- **Fix**: Validate only when the main screen opens and again in `prepare()`, not in `refresh()`. Keep the result in a field that `updatePrepareButton` reads.
- **Decision**: FIXED: settings validated on main-screen open and in prepare() only; refresh() no longer touches the disk.

### F6 — Validated paths are discarded before the run

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Architecture
- **Location**: src/main/java/pl/atlas/MainController.java:181-185, :251-257
- **Detail**: `checkSettings()` keeps only a boolean. When handlers start using paths they would re-read the file, reopening a time-of-check/time-of-use gap between validation and deletion.
- **Fix**: Make the pre-run check return the validated `StationPaths` snapshot, and record in plan-brief Open Risks that FR-005+ handlers must receive that snapshot (passed through the run) and never re-read the file.
- **Decision**: FIXED: checkSettings() returns the validated StationPaths snapshot passed to startRun; plan-brief Open Risks requires FR-005+ handlers to use it and never re-read the file.
