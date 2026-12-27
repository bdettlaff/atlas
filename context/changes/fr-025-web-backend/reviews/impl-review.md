# Implementation Review — fr-025-web-backend

**Verdict:** matches the plan; no blocking findings.

## Plan conformance

- Domain: `Inf04Part.templateFolder()`, WEB = "webowa frontend" / `webowa`, WEB_BACKEND = "webowa backend" / `webowa-backend`; `BackendFramework` (NODE default, DJANGO); `PreparationStep.backend` only on the backend create step (invariant tested); planner 4-arg form; ids `project-*:web_backend` ✓
- Settings: default name `backend`, key `project.web_backend` (old files without it load with the default), `UiPreferences` key `web.backend`, settings field "Część webowa backend", `TEMPLATE_SUBFOLDERS` + `webowa-backend` ✓
- Main view: backend check + Node.js/Django radios bound to it, disabled while running, choice saved/restored, confirmation names the framework ✓
- Create step: frameworks resolved under `webowa-backend`; `DjangoEnvironment` (`py -3 -m venv`, fallback `python`, pip `--no-index --find-links`, Polish errors incl. the Python 3.10 hint); project kept on failure ✓
- Bundling: units `webowa-backend/node`, `webowa-backend/django`, `python-offline`; `npm ci` for the Node template at build; jar-vs-index guard passes ✓

## Findings

### O1 — The settings and main screens grew by one row (observation)

The window stays 640×480; the steps list scrolls, the settings form gains one name row. Checked in the manual test.

### O2 — `pip` writes nothing outside the project (observation)

`--no-cache-dir` and `--disable-pip-version-check` keep pip from writing a cache or reaching the network; `--no-index` forbids PyPI. Accepted as is.

## Verification

- `mvn test`: 312 tests, 0 failures; deliberate break (pip without `--no-index`) → `djangoBackendGetsVenvWithDjangoFromBundledWheels` fails ✓
- `mvn package`: app folder built (492 MB), jar-vs-index guard passed ✓
- Station simulation from the app folder runtime: all ten units installed into a fresh folder; the real create step made `django` (venv + Django 5.2.20 in 19 s; `manage.py check` clean; `runserver` → 200 "The install worked successfully!") and `node` (1.7 s; `node index.js` → "Hello World!", no `npm install`) ✓

## Phase 2 (both technologies at once)

- Checkboxes replace the radios; preferences store sets (old single value still read) ✓
- Planner: one delete, one create per technology; `variantFolder` only with more than one; ids `project-create:desktop:swing` unique ✓
- Create: base name checked, folder `<name>-<technology>`; delete: every folder of `ProjectNames.folders(part)` with the unchanged per-folder safety logic ✓
- Validator: names compared with other parts' technology folders; link/system/overlap checks per folder (messages deduplicated) ✓

### Verification

- `mvn test`: 321 tests, 0 failures; deliberate break (delete only the plain folder) → `everyTechnologyFolderOfThePartIsDeleted` fails ✓
- App folder rebuilt; simulation from its runtime: both checked → `backend-django` (+.venv), `backend-node`, `desktop-javafx`, `desktop-swing`; then Swing + Django only → `backend` (+.venv), `desktop`, old folders gone ✓
