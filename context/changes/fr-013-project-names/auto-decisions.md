# Auto decisions — fr-013-project-names

- setup · FR-007 needs names from settings that do not exist → user chose: FR-013 first, FR-007 after
- setup · Default project names → user chose: konsola, desktop, mobile, web
- plan · Complexity / question budget → MEDIUM (model, storage, validation, UI)
- plan · Where names live → fifth component of StationPaths + 4-arg constructor with defaults (StepHandler contract unchanged)
- plan · Allowed names → [A-Za-z][A-Za-z0-9_-]{0,49}, no Windows device names, unique ignoring case (safe for all toolchains)
- plan · Collisions → <working>\<name> ≠ bootstrap and never overlapping XAMPP/screenshots/templates (FR-007 delete safety)
- plan · Old settings files → missing name keys = defaults, no version bump (stations have version-1 files)
- plan · Phases → 1. model/storage/rules, 2. settings screen
- implement · duplicate-name message grammar → quoted part name: "taka sama jak dla części „desktopowa”"
- impl-review · F1 project folder not pinned inside working → Fix now: real path must equal <real working>\<name>, system rules applied; junction tests
- impl-review · F2 COM0/LPT0 → Fix now: reserved
- impl-review · F3 MAX_PATH for project contents → documented for FR-007/generators (plan-brief Open Risks)
- impl-review · F4 name errors hidden behind path parse errors → accepted (pre-existing flow, no safety effect)
- impl-review · F5 typed path edits keep "Zapisano" → Fix now: listener on path fields too
