# FR-010 React Project — Plan Brief

> Full plan: `context/changes/fr-010-react-project/plan.md`

## What & Why

INF.04 web sessions need a fresh React 19 (Vite) project that works with no internet. Atlas copies a template with `node_modules` already installed, under the web project name from the settings.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| Generator | Copy as-is (folder name only) | Same safe path as console/desktop; npm does not need the name changed |
| Template | create-vite `react` (JavaScript), React 19.3 + Vite 8.4, `node_modules` installed | Matches the PRD (Vite, React 19); JS is the exam default |
| Versions | Exact versions in `package.json` + lock | "Frozen" versions, reproducible |
| Bundling into Atlas | Not now | `node_modules` is thousands of files; separate decision |

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Web part | Web project created from the template; template prepared | Station Node older than 20.19 |

**Estimated effort:** small.
