<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-005 MySQL clean

- **Plan**: context/changes/fr-005-mysql-clean/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-25
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 3 warnings, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated: `mvn -q compile` PASS, `mvn -q test` PASS (177 tests). Manual: 1.3 (code-reading) covered by this review; 2.2–2.4 pending (runtime batch).
Plan drift: all planned changes MATCH; accepted adaptations (CommandResult own file, package-private seam, list-call IOException message, descendant kill on timeout, extra tests) are benign EXTRA.

## Findings

### F1 — Target server not pinned to the local XAMPP

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/MysqlCleanStep.java:51
- **Detail**: MYSQL_HOST in the environment or `[client] host=` in C:\Windows\my.ini / C:\my.ini could send SHOW/DROP to another server.
- **Fix**: Pass `--host=127.0.0.1 --protocol=TCP` on the fixed command line.
- **Decision**: FIXED

### F2 — Database names split on newlines with --raw

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/MysqlCleanStep.java:73-79
- **Detail**: A database named "x\nmysql" is printed as two lines; the step drops `x` (a different database) and leaves the real one, reporting OK. System databases stay safe (exact match), but the dropped set differs from the listed one.
- **Fix**: List with `SELECT HEX(SCHEMA_NAME) FROM information_schema.SCHEMATA;` and decode UTF-8 in Java — names become unambiguous one-token lines.
  - Strength: Removes the parsing ambiguity entirely, independent of escaping modes.
  - Tradeoff: Slightly less readable SQL; tests feed hex.
  - Confidence: HIGH — HEX of a utf8 identifier column returns its bytes.
  - Blind spot: None significant.
- **Decision**: FIXED

### F3 — Empty listing treated as "nothing to drop"

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/MysqlCleanStep.java:65-80
- **Detail**: Exit 0 with empty/truncated stdout reports OK, though a real server always lists information_schema.
- **Fix**: Fail with "Nie można pobrać listy baz MySQL (…)" unless the listing contains information_schema.
- **Decision**: FIXED

### F4 — stdin write failure swallowed

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProcessCommandRunner.java:34-36
- **Detail**: A failed write with a live process makes mysql see EOF, run nothing and exit 0 — looks like success.
- **Fix**: If the write failed and the exit code is 0, throw IOException with the write error.
- **Decision**: FIXED

### F5 — Interrupt treated as an ordinary drop failure

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/MysqlCleanStep.java:62, 96-97
- **Detail**: InterruptedIOException is wrapped/collected and the loop keeps spawning clients; latent (app never interrupts).
- **Fix**: Rethrow InterruptedIOException unchanged from both the list and drop calls.
- **Decision**: FIXED

### F6 — Stream readers awaited without a timeout

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/steps/ProcessCommandRunner.java:41
- **Detail**: A grandchild holding the pipe would hang `get()` forever after exit; theoretical for mysql.exe.
- **Fix**: Wait for the readers with the remaining timeout and treat expiry as a timeout.
- **Decision**: FIXED

### F7 — Generic runner hard-codes "Klient MySQL"

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Pattern Consistency
- **Location**: src/main/java/pl/atlas/steps/ProcessCommandRunner.java:39,45
- **Detail**: The seam is generic but its timeout message names MySQL.
- **Fix**: Neutral message "Polecenie nie zakończyło się w ciągu <n> s"; the step's wrapping supplies the MySQL context.
- **Decision**: FIXED
