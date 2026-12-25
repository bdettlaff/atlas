# FR-005 MySQL clean — Plan Brief

> Full plan: `context/changes/fr-005-mysql-clean/plan.md`

## What & Why

Both exams start with an empty MySQL in XAMPP (PRD FR-005); today a teacher drops the previous student's databases by hand on every station. This change makes the "Wyczyść bazy MySQL" step real, while the system databases, users and XAMPP configuration stay untouched (PRD Guardrails).

## Starting Point

FR-015 gave handlers the validated `StationPaths` snapshot (incl. the XAMPP folder). Screenshots and bootstrap steps are registered; the MySQL step ends "niezaimplementowany". Atlas has no JDBC driver.

## Desired End State

With MySQL running in XAMPP, Przygotuj drops every database except `mysql`, `information_schema`, `performance_schema`, `phpmyadmin`, `sys` and shows OK. A stopped server gives a BŁĄD telling the teacher to start MySQL in the XAMPP panel; a database that cannot be dropped gives BŁĄD with the count while the rest are still dropped.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| How to talk to MySQL | XAMPP's `mysql.exe` via ProcessBuilder, SQL through stdin | No new dependency or settings; uses XAMPP's own client config, works offline |
| Server not running | BŁĄD with "uruchom MySQL w panelu XAMPP", no auto-start | Atlas never changes services; the teacher sees exactly what to do |
| A drop fails | Best effort: drop the rest, BŁĄD with count + first failure | Databases are independent; `DROP … IF EXISTS` makes a re-run converge |
| Which databases survive | Exactly the PRD's five system databases (case-insensitive); XAMPP's `test` is dropped | PRD lists the system set; `test` is sample data a student may have used |
| Testability (derived) | `CommandRunner` seam with a fake in tests | Step logic and guardrail tested without a real server |

## Scope

**In scope:** `CommandRunner` + `ProcessCommandRunner`; `pl.atlas.steps.MysqlCleanStep` with tests; registering it in `App`.

**Out of scope:** JDBC, host/port/password settings, starting/stopping MySQL, backups, users/grants, project steps.

## Architecture / Approach

`MysqlCleanStep` checks `<xampp>\mysql\bin\mysql.exe`, runs `SHOW DATABASES;` through it, filters out the system set, then runs one ``DROP DATABASE IF EXISTS `name`;`` per remaining database, collecting failures into one error. `App` adds it to the runner map.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. MySQL clean step (no UI) | Tested handler + command seam | Quoting/parsing letting a system database through |
| 2. Wiring | Step runs from Przygotuj | Real XAMPP client output differs from the fake |

**Prerequisites:** FR-015 archived; XAMPP with MySQL installed for manual tests.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- A root password set in XAMPP without a `[client]` entry makes the step fail with "Access denied" — reported as BŁĄD, no password setting added.
- The server is assumed at XAMPP's default localhost:3306 (client defaults / compiled-in option files); a changed port is not supported.
- Manual tests drop every non-system database on the test machine — back up anything worth keeping first.

## Success Criteria (Summary)

- After Przygotuj only the system databases remain and the step shows OK.
- A stopped server or a failing drop is visible in the report with its reason; a re-run converges.
