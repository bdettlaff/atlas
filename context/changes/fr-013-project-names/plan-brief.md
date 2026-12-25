# FR-013 Project names — Plan Brief

> Full plan: `context/changes/fr-013-project-names/plan.md`

## What & Why

INF.04 project steps delete and recreate `<working folder>\<project name>` per part (PRD FR-007, FR-017, FR-008–FR-010), with names "z ustawień" (FR-013). This change adds those names, with defaults, so FR-007 can be built on a fixed contract.

## Starting Point

Settings hold four paths (FR-014) in `settings.properties`; handlers get them as the `StationPaths` snapshot. No project names exist anywhere yet.

## Desired End State

The settings screen has four name fields (defaults `konsola`, `desktop`, `mobile`, `web`). Invalid or colliding names are rejected on save and block Przygotuj. Old settings files keep working with default names. Handlers read `paths.names().forPart(part)`.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Order vs FR-007 | FR-013 first (user) | FR-007 deletes folders named from the settings, so the names must exist first |
| Default names | konsola, desktop, mobile, web (user) | Short, ASCII-only, safe for every toolchain |
| Where names live | Fifth component of `StationPaths` + 4-arg constructor with defaults | No change to the `StepHandler` contract or existing constructions |
| Allowed names | `[A-Za-z][A-Za-z0-9_-]{0,49}`, no Windows device names, unique ignoring case | Valid as Java/Gradle/Android/npm project names and as Windows folders |
| Collisions | `<working>\<name>` ≠ `bootstrap`, never overlapping XAMPP/screenshots/templates | A future FR-007 delete must never remove another configured folder |
| Old settings files | Missing name keys → defaults; no version bump | Stations already have version-1 files |

## Scope

**In scope:** `ProjectNames`; names in `StationPaths`, `SettingsStore`, `PathValidator`; four fields on the settings screen.

**Out of scope:** deleting/creating projects, per-exam names, renaming existing folders.

## Architecture / Approach

`ProjectNames` maps each `Inf04Part` to a name. `SettingsStore` reads/writes `project.<part>` keys; `PathValidator` adds name rules after the path rules; `SettingsController` gets four fields and builds the five-component snapshot.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Names model, storage and rules (no UI) | Tested model, persistence, rules | A rule gap lets a project folder overlap another folder |
| 2. Settings screen | Teacher edits names | Fields not wired into save/restore |

**Prerequisites:** FR-014 archived.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- Deep working folders plus project contents may exceed 260 characters; FR-007 and the generators must handle long paths and report partial failures (impl-review F3).
- Changing a name leaves the old project folder on the desktop; the next Przygotuj only manages the new name.
- npm requires lowercase package names; FR-010 will lowercase the name for `package.json`.

## Success Criteria (Summary)

- Names are editable, persisted, validated, and default to konsola/desktop/mobile/web.
- Old settings files load without error; invalid names block Przygotuj with a clear message.
