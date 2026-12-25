<!-- PLAN-REVIEW-REPORT -->
# Plan Review: FR-005 MySQL clean

- **Plan**: context/changes/fr-005-mysql-clean/plan.md
- **Mode**: Deep
- **Date**: 2026-12-25
- **Verdict**: SOUND
- **Findings**: 0 critical, 1 warning, 1 observation

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| End-State Alignment | PASS |
| Lean Execution | PASS |
| Architectural Fitness | PASS |
| Blind Spots | WARNING |
| Plan Completeness | WARNING |

## Grounding
5/5 paths ✓ (App, StepHandler, PreparationRunner, StationPaths, C:\xampp\mysql\bin\mysql.exe), 3/3 symbols ✓, brief↔plan ✓. Live check: client 10.4.32-MariaDB, `--raw` supported, stopped server → `ERROR 2002 … Can't connect`, exit 1.

## Findings

### F1 — Client does not read <xampp>\mysql\bin\my.ini

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Plan Completeness
- **Location**: Current State Analysis
- **Detail**: `mysql.exe --help` lists only compiled-in option files (C:\WINDOWS, C:\, C:\xampp\mysql, C:\xampp\mysql\data); the client falls back to localhost:3306, XAMPP's default. A changed port is unsupported.
- **Fix**: Correct the claim; add the localhost:3306 assumption to Open Risks.
- **Decision**: FIXED

### F2 — stderr on a successful call

- **Severity**: OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Blind Spots
- **Location**: Phase 1 — MySQL step
- **Detail**: The client may print warnings to stderr with exit 0; the contract only defined non-zero exits.
- **Fix**: State that success = exit 0 regardless of stderr.
- **Decision**: FIXED
