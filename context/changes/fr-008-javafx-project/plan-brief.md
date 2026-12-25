# FR-008 JavaFX project — Plan Brief

> Full plan: `context/changes/fr-008-javafx-project/plan.md`

## What & Why

INF.04 desktop sessions need a fresh JavaFX (Java 21) project that builds with no internet (PRD FR-008). The user wants everything prepared now, so stations need nothing downloaded.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Generator | Copy as-is, folder name only (user) | Same safe path as the console part |
| JavaFX offline | Win jars (natives included) bundled in the template's `lib\` | No `.m2`/Gradle cache or internet needed on stations |
| Code change | `case CONSOLE, DESKTOP` in `ProjectCreateStep` | `copyTemplate` is already part-generic |

## Scope

**In scope:** desktop part in `ProjectCreateStep`, tests; template prepared in `C:\AtlasSzablony\desktopowa`.

**Out of scope:** renames in files, build tools, FR-011 verification, shipping templates with the installer.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Desktop part | Desktop project created from the template | Template not copied to stations |

## Open Risks & Assumptions

- Templates live outside the repo; they must be copied to every station (or packaged later).
- JavaFX jars are Windows-only (`-win` classifier) — matches the exam stations.
