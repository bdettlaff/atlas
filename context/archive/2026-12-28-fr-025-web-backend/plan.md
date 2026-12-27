# FR-025 Web Backend Implementation Plan

## Overview

INF.04 gets a fifth part, "webowa backend", whose project is created from a bundled template chosen like the desktop toolkit: **Node.js** (Express 5.3.0, Underscore.js 1.13.9, sqlite3 6.0.1 with `node_modules` installed at build) or **Django** (5.2 LTS, `startproject backend`; Atlas creates `.venv` with the station's Python and installs Django from bundled wheels, no internet). The old part "webowa" is shown as "webowa frontend"; its template folder, enum constant, step id and settings key stay `webowa` / `WEB` / `web` so existing stations keep working.

## Current State Analysis

- `Inf04Part` = CONSOLE, DESKTOP, MOBILE, WEB; the template folder is `displayName()` (`ProjectCreateStep.run`).
- Desktop toolkit pattern (FR-020/021): `DesktopToolkit` enum, `PreparationStep.toolkit` present only on the desktop create step, `PreparationPlanner.plan(exam, parts, toolkit)`, radios in `main.fxml` bound to the desktop check, `UiPreferences` key `desktop.toolkit`.
- Names (`ProjectNames`, `SettingsStore`, `PathValidator`, `SettingsController`) iterate `Inf04Part.values()`; missing keys fall back to defaults, so old settings files stay valid.
- `CommandRunner` / `ProcessCommandRunner` run external programs without a shell, with timeout.
- Spike (2026-12-27): Python 3.13 here has no global pip, but `py -3 -m venv .venv` (ensurepip) + `.venv\Scripts\python.exe -m pip install --no-index --find-links <wheels> django` installs Django 5.2.20 offline in ~17 s; wheels: django, asgiref, sqlparse, tzdata (11 MB, all pure Python). Node template: `npm install` → `node index.js` answers "Hello World!" on port 3000; sqlite3 ships a N-API prebuilt binary (independent of the Node version).

## Desired End State

- INF.04 parts: konsolowa, desktopowa, mobilna, webowa frontend, webowa backend; backend radios Node.js / Django, enabled with the backend check, remembered.
- Backend create: `<working>\backend` from `<templates>\webowa-backend\node` or `…\django`; Django also gets a working `.venv` (Django importable), else the step fails with the reason.
- Fresh station: `webowa-backend\node` (with `node_modules`), `webowa-backend\django` and `python-offline\wheels` installed on start.

## What We're NOT Doing

- No Python or Node installation (PRD non-goal; Python ≥ 3.10 must be on the station for Django — added to the non-goal list).
- No database setup (`migrate`), no IDE project files, no renaming inside templates.

## Phase 1: Backend part, templates and Django environment

### Changes Required:

#### 1. Domain

**Files**: `preparation/Inf04Part.java`, `preparation/BackendFramework.java` (new), `preparation/PreparationStep.java`, `preparation/PreparationPlanner.java`

**Contract**: `Inf04Part` gains `templateFolder()`; WEB = ("webowa frontend", "webowa"), new WEB_BACKEND = ("webowa backend", "webowa-backend"). `BackendFramework` NODE("Node.js","node") / DJANGO("Django","django"), default NODE. `PreparationStep` gains `Optional<BackendFramework> backend`, present exactly on the WEB_BACKEND create step; label "Utwórz projekt — część webowa backend (Django)"; ids unchanged. `plan(exam, parts, toolkit, backend)`; shorter forms default.

#### 2. Settings and preferences

**Files**: `settings/ProjectNames.java`, `settings/UiPreferences.java`, `settings/StationPaths.java`, `SettingsController.java`, `settings.fxml`

**Contract**: default name `backend` (key `project.web_backend`); `UiPreferences.backendFramework()/setBackendFramework` (key `web.backend`); `TEMPLATE_SUBFOLDERS` adds `webowa-backend`; settings view field "Część webowa backend" (label of web → "Część webowa frontend").

#### 3. Main view

**Files**: `MainController.java`, `main.fxml`

**Contract**: `webBackendCheck`, backend radios in `backendBox` (disabled unless the backend part is checked or while running), selection saved and restored; confirmation shows "webowa backend (Django)".

#### 4. Create step

**Files**: `steps/ProjectCreateStep.java`, `steps/DjangoEnvironment.java` (new)

**Contract**: templates resolved by `templateFolder()`; WEB_BACKEND → `webowa-backend\<framework folder>`. For Django, after the project is in place: wheels folder `<templates>\python-offline\wheels` must hold `.whl` files; `py -3 -m venv <project>\.venv` (falls back to `python -m venv` when `py` cannot start; neither → "Nie znaleziono Pythona…"), then `<project>\.venv\Scripts\python.exe -m pip install --no-index --find-links <wheels> --disable-pip-version-check --no-cache-dir django`; a non-zero exit fails the step with the last output line (pip failure adds "(Django 5.2 wymaga Pythona 3.10 lub nowszego)"); the project stays (the next delete step removes it). Commands go through `CommandRunner` (tests use a fake).

#### 5. Bundling

**Files**: `atlas-templates/webowa-backend/{node,django}/**`, `atlas-templates/python-offline/wheels/*.whl`, `steps/BundledTemplates.java`, `pom.xml`

**Contract**: `UNITS` adds `webowa-backend/node`, `webowa-backend/django`, `python-offline`; build runs `npm ci` in `${templates.dir}/webowa-backend/node`.

#### 6. Tests and docs

**Files**: tests of planner, step, create step, bundled templates, preferences, names/settings; `README.md`, `context/foundation/prd.md`

**Contract**: planner places backend delete/create after web; create step copies node/django templates, runs the two Django commands with the right arguments (fake runner), falls back to `python`, reports missing wheels / failed pip; bundled index contains `webowa-backend/node/node_modules/express/package.json`, sqlite3 binary, Django `manage.py`, the four wheels. PRD: FR-025 + non-goal Python ≥ 3.10; README lists the new templates.

### Success Criteria:

#### Automated Verification:

- `mvn -q test` passes
- `mvn package` app folder passes the jar-vs-index guard
- Station simulation from the app folder: templates install into a fresh folder; the Django create (real `py`) yields `.venv` where `python -m django --version` prints 5.2.x; the installed Node template's `node index.js` answers "Hello World!" with no `npm install`

#### Manual Verification:

- INF.04 with "webowa backend": Node.js → `Pulpit\backend`, `npm start`, http://localhost:3000 shows "Hello World!"; Django → `Pulpit\backend`, `.venv\Scripts\python manage.py runserver`, start page shows; choice remembered after restart; "webowa frontend" still creates `Pulpit\web`

## Phase 2: Both technologies at once (user feedback after Phase 1)

### Overview

User (2026-12-27): "a możesz dodać tak, że utworzę na raz oba foldery? … i django i node.js i to samo JavaFX i swing?" The toolkit and backend choices become checkboxes; every checked technology gets its own project. One checked → `<name>` as before; both → `<name>-<folder>` (`desktop-javafx` + `desktop-swing`, `backend-node` + `backend-django`). The part's delete step removes `<name>` and every `<name>-<folder>` (and their `.atlas-nowy`), so switching between one and both never leaves an old folder behind.

### Changes Required:

#### 1. Domain

**Files**: `Inf04Part.java`, `PreparationStep.java`, `PreparationPlanner.java`, `ProjectNames.java`

**Contract**: `Inf04Part.variantFolders()` (desktop: `javafx`, `swing`; backend: `node`, `django`; else empty). `PreparationStep` gains `boolean variantFolder` (allowed only with a toolkit or backend); id then ends with `:<folder>` (`project-create:desktop:swing`). `validate(exam, parts, toolkits, backends)`: a checked desktop/backend part with no technology → "Zaznacz co najmniej jedną technologię części desktopowa." / "… webowa backend."; `plan(exam, parts, Set<DesktopToolkit>, Set<BackendFramework>)`: one delete, then one create per checked technology in enum order, `variantFolder` = more than one. `ProjectNames.folders(part)` = name plus `name-<folder>` per variant; `ProjectNames.variantFolder(name, folder)`.

#### 2. Steps

**Files**: `ProjectCreateStep.java`, `ProjectDeleteStep.java`

**Contract**: create: base name checked, folder = base or `base-<folder>`; delete: the existing per-folder logic runs for every folder of `ProjectNames.folders(part)`.

#### 3. Settings check

**File**: `PathValidator.java`

**Contract**: names unique against every other part's folders (incl. variant folders); the link/system/overlap checks run for each folder of a part.

#### 4. UI and preferences

**Files**: `MainController.java`, `main.fxml`, `UiPreferences.java`

**Contract**: `CheckBox` per technology (no toggle groups), saved as a set (`desktop.toolkit` = `JAVAFX,SWING`; an old single value still reads); confirmation "desktopowa (JavaFX, Swing)".

### Success Criteria:

#### Automated Verification:

- `mvn -q test` passes (planner, ids, validation, create/delete of variant folders, preferences sets)
- App folder builds; station simulation creates `backend-node` and `backend-django` (with `.venv`) in one run

#### Manual Verification:

- Both JavaFX and Swing + both Node.js and Django checked → `desktop-javafx`, `desktop-swing`, `backend-node`, `backend-django`; then only Swing → old folders gone, `desktop` created; choices remembered

## References

- Archived FR-020/FR-021 (toolkit choice), FR-010/FR-023 (web template + npm at build), FR-024 (app folder)

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Backend part, templates and Django environment

#### Automated

- [x] 1.1 Unit tests pass — eeac9ce
- [x] 1.2 App folder builds with the jar-vs-index guard — eeac9ce
- [x] 1.3 Station simulation: Django venv and Node server work offline — eeac9ce

#### Manual

- [x] 1.4 Backend part (Node.js and Django) and frontend part work from Atlas — manual OK

### Phase 2: Both technologies at once (user feedback after Phase 1)

#### Automated

- [x] 2.1 Unit tests pass — 0611a1f
- [x] 2.2 Station simulation creates both backends in one run — 0611a1f

#### Manual

- [x] 2.3 Both technologies at once, switching back, choices remembered — manual OK
