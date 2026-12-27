# FR-024 Portable Atlas Implementation Plan

## Overview

The teacher must not prepare anything. The Android offline bundle becomes part of the repository, so every build ships it without running a script. The Maven build produces a ready app folder `target\dist\Atlas` (`Atlas.exe` + full JDK 21 runtime + JavaFX + all templates) that is copied to any station and run. On first start Atlas creates the templates folder and installs every template, as today.

## Current State Analysis

- `offline/` is gitignored; the build fails with "Uruchom raz: py tools\prepare_android_offline.py" when `offline/android/gradle-8.13-bin.zip` is missing (`pom.xml`, antrun `android-offline-check`). A fresh clone cannot build Atlas.
- The repo has a GitHub remote: a single file over 100 MB would make a future push fail; `gradle-8.13-bin.zip` is 136 983 045 B (sha256 `20f1b117…0aed78`). Everything else in the bundle is under 40 MB (555 files).
- Root `.gitignore` ignores any `build/` folder, which would hide `repo/com/android/tools/build/**`.
- No packaging exists; Atlas runs only through `mvn javafx:run`, which needs Maven, internet and the sources. FR-019 requires Atlas to run on a full JDK 21 (its `java.home` is registered in IntelliJ as SDK "21").
- Spike (2026-12-27): `jpackage --type app-image --runtime-image <ms-21 JDK> --module-path <atlas jar + JavaFX win jars> --module pl.atlas/pl.atlas.App --app-version 1.0.0` builds a 476 MB folder whose runtime is the full JDK (javac included); Atlas starts from it. A `-SNAPSHOT` version is rejected, so `--app-version` is explicit. WiX is not installed, so an `.msi/.exe` installer is out; the app image is a portable folder.

## Desired End State

- `git clone` + `mvn package` on a machine with JDK 21 and npm builds everything; no Python, no Android SDK, no script.
- `target\dist\Atlas\Atlas.exe` runs on a computer with no Java and no internet; first start installs all templates (incl. `android-offline`, and `mobilna` pointing at it).

## What We're NOT Doing

- No `.msi/.exe` installer (needs WiX), no auto-update, no code signing.
- Bootstrap and the web `node_modules` still come from npm at build time (developer machine, not station).
- The preparation script stays, for refreshing the bundle when the template's dependencies change.

## Phase 1: Android offline bundle in the repository

### Changes Required:

#### 1. Tracked bundle

**Files**: `.gitignore`, `.gitattributes`, `offline/android/**`

**Contract**: `offline/` no longer ignored; `!offline/**/build/` re-includes Maven `build` groups; `offline/** -text` keeps bytes exact; the Gradle distribution is stored as `gradle-8.13-bin.zip.001` and `.002` (each < 100 MB, GitHub limit), not as one zip.

#### 2. Build join + check

**File**: `pom.xml`

**Contract**: copy-resources excludes `*.zip.0*`; antrun at process-resources concatenates the parts (binary) into `${templates.dir}/android-offline/gradle-8.13-bin.zip` and verifies SHA-256 = property `gradle.dist.sha256`, failing with a Polish message otherwise; the missing-bundle check looks for the parts.

#### 3. Script

**File**: `tools/prepare_android_offline.py`

**Contract**: writes the two parts instead of the zip (same sha check); doc says it is only for refreshing the bundle.

#### 4. Docs

**Files**: `README.md`, `context/foundation/prd.md`

**Contract**: README: the bundle is in the repo, script only after changing `mobilna` dependencies; PRD FR-009 note updated.

### Success Criteria:

#### Automated Verification:

- `mvn -q test` passes (installer tests read the joined zip)
- `git check-ignore` finds nothing under `offline/android`; no tracked file > 100 MB
- A corrupted part makes the build fail with the SHA message

## Phase 2: Ready app folder (jpackage app image)

### Changes Required:

#### 1. Packaging

**File**: `pom.xml`

**Contract**: at `package`: copy the JavaFX win jars to `target/dist-mods`; delete `target/dist/Atlas`; fail when `${java.home}` is not a full JDK (no `bin/javac.exe` / `bin/jpackage.exe`); run `${java.home}/bin/jpackage --type app-image --name Atlas --app-version 1.0.0 --dest target/dist --runtime-image ${java.home} --module-path <dist-mods>;<atlas jar> --module pl.atlas/pl.atlas.App`.

#### 2. Visible install problems

**File**: `src/main/java/pl/atlas/App.java`

**Contract**: `installBundledTemplates` returns its problems (templates-location rules, install errors, exception); when any, a warning dialog "Problemy z instalacją szablonów" lists them after the window opens; stderr output kept.

#### 3. Docs

**Files**: `README.md`, `context/foundation/prd.md`

**Contract**: README "Instalacja na stanowisku" (first start takes up to a minute; start Atlas once): copy `target\dist\Atlas` to `C:\Atlas` (it stays there: IntelliJ uses its `runtime` as JDK 21), run `Atlas.exe`; nothing else to prepare beyond the PRD non-goal software. PRD non-goal: portable app folder instead of an installer.

### Success Criteria:

#### Automated Verification:

- `mvn package` produces `target\dist\Atlas\Atlas.exe`, `runtime\bin\javac.exe`, `app\mods\atlas-*.jar`
- Station simulation: the image's own runtime installs the bundled templates into a fresh folder; the installed `mobilna`, copied to a short path, builds `assembleDebug` with an empty `GRADLE_USER_HOME` and `--offline`

#### Manual Verification:

- Copy `target\dist\Atlas` to `C:\Atlas`, rename `C:\AtlasSzablony` away, start `Atlas.exe` (internet off): templates folder created with all templates; INF.04 mobile part → Android Studio sync + run OK

## References

- Archived FR-009 (offline bundle), FR-019 (full JDK 21 runtime), FR-022/FR-023 (bundled templates)

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Android offline bundle in the repository

#### Automated

- [x] 1.1 Unit tests pass with the joined Gradle zip — cb3c5fe
- [x] 1.2 Bundle tracked, nothing ignored, no file over 100 MB — cb3c5fe
- [x] 1.3 Corrupted part fails the build — cb3c5fe

### Phase 2: Ready app folder (jpackage app image)

#### Automated

- [x] 2.1 `mvn package` produces the app folder with full JDK runtime — 67e71ad
- [x] 2.2 Station simulation from the app folder builds Android offline — 67e71ad

#### Manual

- [x] 2.3 Atlas.exe on a fresh templates folder, internet off: templates created, mobile project runs — manual OK
