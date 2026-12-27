# Implementation Review — fr-024-portable-atlas

**Verdict:** matches the plan; one real defect found by the station simulation and fixed, one guard added.

## Plan conformance

- Phase 1: bundle tracked (556 files), `!offline/**/build/` re-includes Maven `build` groups (`git check-ignore` empty), `offline/** -text`; Gradle zip as `.001`/`.002` (70 000 000 + 66 983 045 B, no tracked file over 100 MB); build joins and checks SHA-256; script splits; README/PRD updated ✓
- Phase 2: `mvn package` → `target\dist\Atlas` (`Atlas.exe`, `runtime` = full JDK 21 with `javac.exe`, `app\mods` = Atlas jar + JavaFX win jars, 476 MB); JDK 21 check; start dialog for template problems; README "Instalacja na stanowisku"; PRD non-goal ✓
- Deviation: jpackage runs from antrun (one execution: check, stage `target/dist-mods`, jpackage) instead of exec-maven-plugin — exec ran before antrun in the same phase and jpackage refuses two module-path entries that both land in `app/mods`.

## Findings

### F1 — Jar dropped the templates' `.gitignore` files (critical, fixed)

maven-jar-plugin applies default excludes, so `mobilna/.gitignore` and `webowa/.gitignore` were in the index but not in the jar; on a station `mobilna` and `webowa` failed to install ("Brak wbudowanego pliku szablonu mobilna/.gitignore"). Unit tests read `target/classes` and could not see it.

- **Fix:** `maven-jar-plugin` 3.4.2 with `addDefaultExcludes=false`; re-run of the station simulation installs all seven units with no errors.

### F2 — No automated guard for jar vs index (important, fixed)

- **Fix:** before jpackage, the build compares the number of template files in the jar with the index lines and fails ("Jar Atlasa ma X plików szablonów, a indeks Y"). Deliberate break (default excludes back on) → 1107 vs 1110, build fails ✓

### O1 — `mvn package` now takes ~1 min more and writes ~480 MB (observation)

Accepted: the app folder is the product; tests and `javafx:run` do not run `package`.

## Verification

- `mvn clean package`: 300 tests, 0 failures; `target\dist\Atlas\Atlas.exe` produced
- Corrupted Gradle part → build fails with the SHA-256 message ✓
- Station simulation: the app folder's own runtime installed all templates into a fresh folder (`android-offline` and `mobilna` with real `file:` URIs); the installed `mobilna` built `assembleDebug testDebugUnitTest` with an empty `GRADLE_USER_HOME` and `--offline` (BUILD SUCCESSFUL, GridLayout in the compiled classes) ✓
