# Auto decisions — fr-005-mysql-clean

- setup · JDK 26 on this machine fails 2 junction tests → user chose: install JDK 21 (project target); JDK 26 compatibility deferred
- plan · Complexity / question budget → LOW, 4 decisions (one handler following the existing step pattern)
- plan · How to talk to MySQL → XAMPP's mysql.exe via ProcessBuilder, SQL via stdin (no new dependency or settings, offline)
- plan · Server not running → BŁĄD with "uruchom MySQL w panelu XAMPP", no auto-start (Atlas never changes services)
- plan · A drop fails → best effort, BŁĄD with count + first failure (independent databases; DROP IF EXISTS converges)
- plan · Surviving databases → exactly the PRD's five system databases, case-insensitive; `test` dropped (PRD defines the system set)
- plan · Phases → 1. step + seam + tests, 2. wiring (mirrors FR-006)
- plan-review · F1 client option files are compiled-in, not bin\my.ini → Fix in plan: corrected claim, localhost:3306 assumption in Open Risks
- plan-review · F2 stderr with exit 0 → Fix in plan: success = exit 0, stderr ignored
