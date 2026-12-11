# FR-014 Path settings — Plan Brief

> Full plan: `context/changes/fr-014-path-settings/plan.md`

## What & Why

Every deleting step needs to know where it may delete — and must never delete anywhere else (PRD Guardrails). This change adds per-station path settings (XAMPP, screenshots, templates, working folder) with defaults, rejects dangerous paths (PRD FR-014, resolves Open Question 5), and blocks "Przygotuj" when the stored settings are invalid.

## Starting Point

Atlas has PIN lock, exam/part selection and a "Przygotuj" run whose steps are still unimplemented. The only stored data is `%PROGRAMDATA%\Atlas\security.properties`; there are no settings.

## Desired End State

An "Ustawienia" screen shows the four paths with defaults, folder pickers, reset and save. Saving refuses system locations, overlapping folders and missing inputs, with clear Polish reasons. If the stored settings become invalid (e.g. a student edits the file), the main screen says why and Przygotuj stays disabled.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Template layout | One templates root with fixed subfolders konsolowa, desktopowa, mobilna, webowa, bootstrap | One path per station; identical layout everywhere |
| Defaults | `C:\xampp`, `Desktop\screeny`, working = `Desktop`, `C:\AtlasSzablony` | Matches where students find things on exam stations |
| Dangerous paths | Drive roots, Windows, Program Files, ProgramData, Users/profile root, AppData, `.gradle`/`.m2`/`.android`, `ProgramData\Atlas` — equal, containing, or (for system/caches) inside | Blocks the "C:\ wipes the system" case and protects offline caches and the PIN file |
| Overlaps | Templates and XAMPP overlap nothing; screenshots may sit inside the working folder (not equal, not containing) | Keeps desktop defaults while deletion stays bounded |
| Existence | XAMPP and templates (with all 5 subfolders) must exist; screenshots/working may be missing | Catches typos in what Atlas reads; outputs get created |
| Invalid settings at run time | Przygotuj blocked with the reason; re-checked right before each run | Nothing destructive ever runs on bad paths |
| Storage (derived) | `%PROGRAMDATA%\Atlas\settings.properties`, atomic write; corrupt file = invalid, missing = defaults | Same pattern as the security file; fails closed |

## Scope

**In scope:** `pl.atlas.settings` (SystemLocations, StationPaths, PathValidator, SettingsStore) + tests; settings screen; "Ustawienia" button; gating of Przygotuj.

**Out of scope:** project names (FR-013), steps using the paths (FR-005+), restrictions on genuine network shares (loopback and admin `$` shares are rejected — impl-review F2).

## Architecture / Approach

JavaFX-free validator and store with an injectable `SystemLocations` (tests use a temp tree). `App` creates them and injects into `MainController` and a new `SettingsController`. The main screen validates on open and once more right before starting a run (not on every selection change — impl-review F5). Rules are checked on both the path text and the real path of its deepest existing folder (impl-review F1).

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Settings model & rules (no UI) | Tested rules and storage | A rule gap lets a dangerous path through |
| 2. Settings screen & gating | Ustawienia screen; Przygotuj blocked on invalid settings | Gating missed on one path to `startRun` |

**Prerequisites:** FR-004 done (archived); for manual tests a `C:\AtlasSzablony` with the 5 subfolders and an existing XAMPP folder (or settings pointing at existing folders).
**Estimated effort:** ~1–2 sessions across 2 phases.

## Open Risks & Assumptions

- Real paths are resolved only for the existing part of a path; a junction created *after* validation (between the check and a step) is not caught — FR-005+ handlers must re-check right before deleting. Other aliases of this machine (its LAN IP, full DNS name, other 127.x addresses) are not recognised by the UNC rule.
- FR-013 (project names) must add "screenshots folder ≠ a project folder name"; FR-015 must make sure the desktop "bootstrap" folder is not the screenshots folder.
- Steps don't use the paths yet; FR-005+ handlers must take `StationPaths` from the validated settings, not re-read raw values.
- FR-005+ handlers must receive the `StationPaths` snapshot validated right before the run (impl-review F6) and never re-read `settings.properties`; validation must use the same two-layer (text + real path) rules (impl-review F1).

## Success Criteria (Summary)

- No setting can point a deleting step at a system location, an offline cache, the Atlas data folder or another configured folder.
- A teacher sees immediately why preparation is blocked and where to fix it.
- A fresh station works with sensible defaults once templates are in place.
