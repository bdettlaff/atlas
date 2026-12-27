# Plan Review — fr-024-portable-atlas

**Verdict:** sound, with one fix applied to the plan.

## Findings

### F1 — Template install problems become invisible in the app folder (important)

`App.installBundledTemplates` reports only on stderr. `Atlas.exe` has no console, so on a station a failed install (disk full, link, bad templates path) would be silent until a preparation step fails later with a less direct message.

- **Fix (applied):** Phase 2 item 3: when the install reports problems, Atlas shows them in a warning dialog after its window opens (stderr output kept). The plan was updated.

### F2 — Two Atlas instances started at once on a fresh station (minor)

The first start copies ~300 MB before the window appears; a teacher may start Atlas twice. The second instance deletes the first's `.atlas-nowy` and installs the unit itself; the first reports an error for that unit. The end state is still a complete template (move into place is atomic per unit), and the next start repairs anything left empty.

- **Fix:** accept; README says the first start takes up to a minute and Atlas should be started once.

### F3 — Repository growth (minor)

The bundle adds ~250 MB of binaries to git history; refreshing it adds another copy each time.

- **Fix:** accept (user: the bundle must ship with the app); the parts keep every file under GitHub's 100 MB limit.

## Checks

- Paths, phases and success criteria are concrete and testable ✓
- FR-019 (full JDK runtime) preserved via `--runtime-image ${java.home}` + javac check ✓
- No change to installer rules (teacher templates untouched) ✓
