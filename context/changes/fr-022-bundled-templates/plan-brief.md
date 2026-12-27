# FR-022 Bundled Templates — Plan Brief

> Full plan: `context/changes/fr-022-bundled-templates/plan.md`

## What & Why

Templates should not be copied to every station by hand: Atlas carries the console and desktop (JavaFX, Swing) templates and installs them into the templates folder when it starts.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| When | Every start, only missing/empty templates | Covers the first run and new stations; never overwrites the teacher's work |
| What | konsolowa, desktopowa\javafx, desktopowa\swing; empty mobilna/webowa/bootstrap | The three templates exist; the settings need all subfolders |
| JavaFX jars | Copied by Maven at build time | No binaries in git |
| Safety | Templates-path rules from PathValidator; no writes through links; copy-then-move | Same guarantees as the create steps |
| Feedback | stderr only | Existing settings check and step errors already surface problems |

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Resources + installer | Templates appear on start | `.gitignore` hiding template files; module resource access |
| 2. PRD | FR-022 recorded | — |

**Estimated effort:** small–medium.
