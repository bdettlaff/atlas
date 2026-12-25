# FR-005 MySQL clean Implementation Plan

## Overview

Implement the "Wyczyść bazy MySQL" preparation step (PRD FR-005) as the handler for `StepKind.MYSQL_CLEAN`. The step drops every MySQL database of the station's XAMPP except the system ones (`mysql`, `information_schema`, `performance_schema`, `phpmyadmin`, `sys` — PRD Guardrails), using XAMPP's own command-line client from the validated `StationPaths.xampp()` snapshot, and converges on re-run.

## Current State Analysis

- Contract from FR-015: `StepHandler.run(PreparationStep step, StationPaths paths)` (`src/main/java/pl/atlas/preparation/StepHandler.java:17`); handlers use only the given snapshot and must be safe to re-run after interruption. Any exception = BŁĄD with its message (`PreparationRunner.java:44-56`).
- `App` registers `SCREENSHOTS_CLEAN` and `BOOTSTRAP_RECREATE` (`src/main/java/pl/atlas/App.java:44-46`); `MYSQL_CLEAN` ends "Krok jeszcze niezaimplementowany".
- `StationPaths.xampp()` defaults to `C:\xampp` and must exist (`PathValidator.java:74-78`). XAMPP ships MariaDB (10.4.32 here) with the client at `<xampp>\mysql\bin\mysql.exe`. Its option files are compiled-in paths (`C:\WINDOWS\my.ini`, `C:\my.ini`, `C:\xampp\mysql\my.ini`, `C:\xampp\mysql\data\my.ini` — not `bin\my.ini`); without them it connects to localhost:3306 as `-u root`, which is XAMPP's default — so Atlas needs no host/port settings. With the server stopped the client prints `ERROR 2002 (HY000): Can't connect to MySQL server on 'localhost' (10061)` and exits 1 (verified).
- The module has no `java.sql` and no JDBC driver (`module-info.java`); the app is packaged with jpackage and must work offline.
- Style set by `BootstrapStep` / `ScreenshotsCleanStep`: Polish messages "<what failed> (<reason>)", best-effort loop with first failure as reason and the rest suppressed.
- PRD FR-005 Socrates note: the stations hold no other databases worth keeping; Guardrails: system databases, users and XAMPP configuration stay untouched.

## Desired End State

- With the XAMPP MySQL server running, Przygotuj drops every non-system database (incl. XAMPP's sample `test`) and the step shows OK; system databases, users and grants are untouched.
- No non-system databases → OK (nothing to do).
- Server not running → BŁĄD "Serwer MySQL nie działa — uruchom MySQL w panelu XAMPP (…)"; nothing changed.
- Client missing → BŁĄD naming the expected `mysql.exe` path.
- One database cannot be dropped → the others are still dropped; BŁĄD with the count and the first failure. A re-run finishes the job.
- Project steps still end "Krok jeszcze niezaimplementowany".

### Key Discoveries:

- `mysql.exe --batch --raw --skip-column-names` prints one database name per line, unescaped; SQL fed through stdin avoids Windows command-line quoting of backticks entirely.
- `DROP DATABASE IF EXISTS` makes every drop idempotent, so an interrupted run converges on the next one.

## What We're NOT Doing

- No JDBC driver, no host/port/user/password settings — XAMPP's client and its own option file are used as-is.
- No starting or stopping the MySQL server (the teacher starts it in the XAMPP panel; Atlas never changes services).
- No backup/export of dropped databases (PRD: work is secured separately, before Atlas runs).
- No touching users, grants or configuration; only `DROP DATABASE`.
- No other step handlers (projects).

## Implementation Approach

A small `CommandRunner` seam (run a command with stdin and a timeout, return exit code + output) with a `ProcessBuilder` implementation, and `MysqlCleanStep` in `pl.atlas.steps` that lists databases through the client, filters out the system ones, and drops the rest one by one, collecting failures. `App` registers it.

## Critical Implementation Details

- **SQL via stdin, never via `-e`**: names are quoted with backticks (a backtick inside a name doubled) and written to the client's stdin; the command line carries only fixed options.
- **System names compared case-insensitively** (`Locale.ROOT`), since Windows MariaDB lowercases names but the guard must not depend on that.
- **Both streams drained** while the process runs (or stderr merged into a separate buffer read on its own thread) so a chatty client cannot block; a timed-out process is destroyed forcibly.

## Phase 1: MySQL clean step (no UI)

### Overview

Command seam, the MySQL handler, fully unit-tested without a real server.

### Changes Required:

#### 1. Command seam

**File**: `src/main/java/pl/atlas/steps/CommandRunner.java` (+ `ProcessCommandRunner.java`)

**Intent**: Let the step run XAMPP's client while tests substitute a fake.

**Contract**: `@FunctionalInterface interface CommandRunner { CommandResult run(List<String> command, String stdin, Duration timeout) throws IOException; }` with `record CommandResult(int exitCode, String stdout, String stderr)`. `ProcessCommandRunner` starts the process without a shell, writes `stdin` as UTF-8 and closes it, drains stdout/stderr as UTF-8 concurrently, waits up to `timeout`; on timeout destroys the process forcibly and throws `IOException("Klient MySQL nie odpowiedział w ciągu <n> s")`. Failure to start → `IOException` with the OS reason.

#### 2. MySQL step

**File**: `src/main/java/pl/atlas/steps/MysqlCleanStep.java`

**Intent**: Drop every non-system database of the XAMPP MySQL server.

**Contract**: `public final class MysqlCleanStep implements StepHandler`; public no-arg constructor uses `ProcessCommandRunner`, a package-private constructor takes a `CommandRunner`. `static final Set<String> SYSTEM_DATABASES = {mysql, information_schema, performance_schema, phpmyadmin, sys}`. Sequence:
1. Client = `<xampp>\mysql\bin\mysql.exe`; not a regular file → "Nie znaleziono klienta MySQL (<ścieżka>)".
2. Command: `[client, -u, root, --batch, --raw, --skip-column-names, --connect-timeout=5, --default-character-set=utf8mb4]`, timeout 30 s per call.
3. List: stdin `SHOW DATABASES;`. Non-zero exit: stderr contains error 2002/2003 or "Can't connect" → "Serwer MySQL nie działa — uruchom MySQL w panelu XAMPP (<pierwsza linia stderr>)"; otherwise "Nie można pobrać listy baz MySQL (<pierwsza linia stderr lub kod wyjścia>)".
   Success of any call = exit code 0, regardless of stderr (warnings are ignored).
4. Names = non-blank stdout lines (trimmed of `\r`), minus `SYSTEM_DATABASES` (case-insensitive).
5. For each name: stdin ``DROP DATABASE IF EXISTS `<name with ` doubled>`;``; non-zero exit or `IOException` = failure; continue. Any failure → "Nie usunięto baz: <n> (pierwsza: <nazwa>: <powód>)", the remaining failures suppressed.

#### 3. Unit tests

**Files**: `src/test/java/pl/atlas/steps/MysqlCleanStepTest.java`, `src/test/java/pl/atlas/steps/ProcessCommandRunnerTest.java`

**Intent**: Pin the guardrail and the error handling.

**Contract**: `MysqlCleanStepTest` uses a `@TempDir` XAMPP with an empty `mysql\bin\mysql.exe` file and a recording fake runner. Cases: system databases (also in upper case) never dropped while others are; exact command line and `SHOW DATABASES;` / quoted `DROP` stdin (incl. a name with a backtick and one with a space); no user databases → OK with only the list call; missing client → error naming the path, runner never called; connect error (2003 stderr) → "Serwer MySQL nie działa" message, no drops; other list error → "Nie można pobrać listy baz MySQL"; one drop failing → others still dropped, error with count and first name; runner `IOException` on a drop counted as a failure. `ProcessCommandRunnerTest` (via `cmd.exe /c`): stdout captured, stdin delivered (`findstr` / `more` echo), non-zero exit code returned, timeout destroys the process and throws.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms system databases can never reach a `DROP` statement and SQL travels only through stdin

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Wiring

### Overview

Register the handler so Przygotuj runs it.

### Changes Required:

#### 1. Handler registration

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Make the MySQL step real in the app.

**Contract**: the runner map contains `StepKind.MYSQL_CLEAN → new MysqlCleanStep()` next to the other entries.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- With MySQL running in XAMPP and throwaway databases created, Przygotuj (INF.03) shows "Wyczyść bazy MySQL" as OK; the throwaway databases are gone and the system databases remain
- With MySQL stopped in XAMPP, the step shows BŁĄD "Serwer MySQL nie działa — uruchom MySQL w panelu XAMPP"
- Running Przygotuj again with no user databases shows OK

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `MysqlCleanStep` all outcomes through a fake `CommandRunner`; `ProcessCommandRunner` against `cmd.exe`.

### Integration Tests:

- None automated against a real server (would need a running MariaDB); covered by the manual steps.

### Manual Testing Steps:

1. Back up any database you want to keep — the step drops every non-system database.
2. Start MySQL in the XAMPP panel; create `atlas_test1`, `atlas_test2` (phpMyAdmin or `mysql.exe -u root`).
3. `mvn javafx:run`, unlock, INF.03, Przygotuj → confirm; check `SHOW DATABASES`.
4. Stop MySQL and run Przygotuj again.

## Performance Considerations

A handful of databases, one short client call each (~100 ms); runs on the background thread already.

## Migration Notes

None.

## References

- PRD: `context/foundation/prd.md` (FR-005, Guardrails)
- FR-015 contract: `context/archive/2026-12-11-fr-015-bootstrap-folder/plan.md`
- Style: `src/main/java/pl/atlas/steps/ScreenshotsCleanStep.java`, `src/main/java/pl/atlas/steps/BootstrapStep.java`
- Code: `src/main/java/pl/atlas/App.java:44`, `src/main/java/pl/atlas/settings/StationPaths.java`, `src/main/java/pl/atlas/preparation/PreparationRunner.java`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: MySQL clean step (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — 36e9f4a
- [x] 1.2 All unit tests pass: `mvn -q test` — 36e9f4a

#### Manual

- [x] 1.3 Reviewer confirms system databases can never reach a DROP and SQL travels only through stdin — 9b3f30c

### Phase 2: Wiring

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 1ea6fdd

#### Manual

- [x] 2.2 MySQL running with throwaway databases: step OK, they are gone, system databases remain — 6fbb704
- [x] 2.3 MySQL stopped: BŁĄD "Serwer MySQL nie działa" — 6fbb704
- [x] 2.4 Re-run with no user databases: step OK — 6fbb704
