# FR-020 Desktop Toolkit — Plan Brief

> Full plan: `context/changes/fr-020-desktop-toolkit/plan.md`

## What & Why

On INF.04 the candidate chooses the desktop technology. The teacher picks JavaFX or Swing before preparing the station, and the desktop project is created from the matching self-contained template, offline.

## Starting Point

The desktop part copies `<templates>\desktopowa` (a JavaFX project with bundled jars) unchanged (FR-008). Handlers get only the step and the paths, so the choice has to travel in the step.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Where to choose | Main screen, JavaFX/Swing radios next to the parts, default JavaFX, not persisted | Choice is per candidate, made right before preparing |
| Template layout | `desktopowa\javafx`, `desktopowa\swing` | Keeps the required template subfolders unchanged |
| Swing template | IntelliJ project, no libraries, SDK "21", run config Main | Same shape as the console template |
| Step label / id | Label "… desktopowa (Swing)"; id unchanged | Visible choice; stable ids |
| Carrying the choice | Optional `DesktopToolkit` in `PreparationStep` (desktop create only) | Handler interface unchanged |

## Scope

**In scope:** toolkit enum, step + planner + create step, main-screen choice, Swing template, moving the JavaFX template, PRD FR-020.

**Out of scope:** remembering the choice, other parts, settings validation of variant folders, renames inside templates.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Toolkit in plan and create step | Desktop create copies the chosen variant (tests) | Record change ripples into callers |
| 2. UI, templates, PRD | Teacher chooses; both templates exist | Old template layout on other stations |

**Prerequisites:** JDK 21 + IntelliJ's Maven (see memory); templates folder `C:\AtlasSzablony`.
**Estimated effort:** small (two short phases).

## Open Risks & Assumptions

- Stations with the old `desktopowa\` layout fail with a clear "nie istnieje" error until templates are updated.

## References

- PRD FR-008, FR-019; archived plans of fr-008 and fr-019.
