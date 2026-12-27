# FR-021 Remember Desktop Toolkit — Plan Brief

> Full plan: `context/changes/fr-021-remember-toolkit/plan.md`

## What & Why

The teacher should not re-select Swing every time Atlas starts: the last JavaFX/Swing choice is remembered.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| Storage | User preferences node `pl/atlas`, key `desktop.toolkit` | Already used for the setup marker; `settings.properties` is a validated path schema |
| When saved | On every change of the radio | "Last chosen" without needing a run |
| Bad/missing value | JavaFX | Same default as before |
| Write failure | Logged, ignored | A UI convenience must not block preparation |

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Store and restore | Choice survives restarts | Tests touch the user registry (unique node, removed) |

**Estimated effort:** very small.
