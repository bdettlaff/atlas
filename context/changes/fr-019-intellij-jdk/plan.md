# FR-019 IntelliJ JDK Implementation Plan

## Overview

Make the INF.04 Java projects open in IntelliJ with no manual setup: a new preparation step "Skonfiguruj JDK 21 w IntelliJ" registers the JDK 21 that ships with Atlas as the IntelliJ SDK named `21` (the name the console and desktop templates reference in `.idea\misc.xml`). JDK 21 ships with Atlas because Atlas itself runs on a full JDK 21; the future jpackage installer must use that full JDK as its runtime image.

## Current State Analysis

- Templates `konsolowa` and `desktopowa` set `project-jdk-name="21"` (`C:\AtlasSzablony\*\.idea\misc.xml`); on the dev machine IntelliJ (IdeaIC2024.3, IntelliJIdea2025.3) has only JDK 26 registered, so the project shows "21 is invalid".
- IntelliJ keeps SDKs per account in `%APPDATA%\JetBrains\<product+version>\options\jdk.table.xml`: `<application><component name="ProjectJdkTable"><jdk version="2">` with `name`, `type=JavaSDK`, `version`, `homePath`, and `roots` (`annotationsPath` → `jar://$APPLICATION_HOME_DIR$/plugins/java/lib/resources/jdkAnnotations.jar!/`; `classPath` → one `jrt://<home>!/<module>` per module; `javadocPath`; `sourcePath` → `jar://<home>/lib/src.zip!/<module>`), each list wrapped in `<root type="composite">`. IntelliJ rewrites the file on exit, so edits made while it runs are lost.
- The JDK's `release` file lists `JAVA_VERSION="21.0.13.1"` and `MODULES="java.base java.compiler …"`; `lib\src.zip` exists in the Microsoft build.
- Atlas runs on JDK 21 in development (`java.home` = `C:\Program Files\Microsoft\jdk-21.0.13.103-hotspot`, a full JDK with `bin\javac.exe`).
- `SystemLocations.appData()` returns `<profile>\AppData` (`SystemLocations.java:76`); Roaming is `appData().resolve("Roaming")`.
- Planner: common steps, then per selected part delete+create (`PreparationPlanner.java:40-50`); `StepKind` holds id prefixes and `perPart` (`StepKind.java`); handlers registered in `App` (`App.java:45-52`).
- PRD Guardrail "Nic poza wskazanymi folderami nie zostaje usunięte ani zmienione na dysku" (`prd.md:40`) and Non-Goal "JDK 21 musi już być na stanowisku" (`prd.md:127`) conflict with the user's decision and must be amended.

## Desired End State

- INF.04 with the console or desktop part: the plan shows "Skonfiguruj JDK 21 w IntelliJ" before the project steps. With IntelliJ closed it ends OK and every IntelliJ config folder of the account has an SDK `21` pointing at Atlas's JDK; opening `Desktop\konsola` or `Desktop\desktop` shows no SDK error and runs.
- IntelliJ open → BŁĄD "Zamknij IntelliJ IDEA i uruchom przygotowanie ponownie", nothing written.
- No IntelliJ config folder → BŁĄD telling to start IntelliJ once on this account.
- Atlas not running on a full JDK 21 → BŁĄD naming `java.home`.
- Re-run with the entry already correct → OK without rewriting the file.
- PRD documents FR-019, the guardrail exception and that JDK 21 ships with Atlas.

## What We're NOT Doing

- No packaging (jpackage installer) — a later change; it must use a full JDK 21 as runtime image (recorded in the PRD).
- No change to project templates, Android Studio or other IDEs.
- No removal of other SDKs, no change to IntelliJ settings other than the `21` entry.
- No JDK path setting (user decision: the JDK ships with Atlas).

## Implementation Approach

`IntellijJdkStep` (pl.atlas.steps) with injectable JetBrains folder, JDK home and "is IntelliJ running" check; a small `JdkTableXml` helper builds and merges the entry with the JDK's DOM; new `StepKind.IDE_JDK_SETUP`, planner insertion, `App` registration and PRD edits.

## Critical Implementation Details

- **Order inside the step**: validate JDK (`release` has `JAVA_VERSION="21…"`, `bin\javac.exe` exists) → find config folders → IntelliJ running? → per folder merge. Every check before the first write; a folder whose file cannot be parsed → BŁĄD for that folder after the others were handled (best effort, first failure as reason).
- **Paths in the entry**: absolute JDK home with forward slashes (IntelliJ accepts them; `$USER_HOME$` substitution not needed); `version` value `"JDK 21.0.13.1"` style from `JAVA_VERSION`; sourcePath roots only when `lib\src.zip` exists.
- **Atomic write + backup**: write to `jdk.table.xml.atlas-nowy` then move over `jdk.table.xml`; before the first change copy the original to `jdk.table.xml.atlas-kopia` (only if no backup exists yet).
- **IntelliJ running**: any live process whose command ends with `idea64.exe` or `idea.exe` (`ProcessHandle.allProcesses()`), case-insensitive.

## Phase 1: Step logic (no UI)

### Changes Required:

#### 1. JDK table helper

**File**: `src/main/java/pl/atlas/steps/JdkTableXml.java`

**Intent**: Build IntelliJ's SDK entry for a JDK home and merge it into a `jdk.table.xml` document.

**Contract**: package-private `final class JdkTableXml` with `static String merge(String existingXmlOrNull, JdkInfo jdk, String sdkName)` returning the new document text (skeleton when null; removes `<jdk>` entries whose `name` equals `sdkName`; appends the new one; other entries byte-preserved as DOM nodes); `record JdkInfo(Path home, String version, List<String> modules, boolean hasSources)` with `static JdkInfo read(Path home) throws IOException` (parses `release`; error when not version 21 or `bin\javac.exe` missing). Uses `javax.xml` (module `java.xml` → add `requires java.xml;` to `module-info.java`). Malformed XML → `IOException`.

#### 2. Step

**File**: `src/main/java/pl/atlas/steps/IntellijJdkStep.java`

**Intent**: Register the shipped JDK as SDK `21` in every IntelliJ of the account.

**Contract**: `public final class IntellijJdkStep implements StepHandler`; public no-arg constructor uses `Path.of(System.getProperty("java.home"))`, `<APPDATA>\JetBrains` (env `APPDATA`, fallback `<user.home>\AppData\Roaming`) and the process check; package-private constructor takes `(Path jetBrains, Path jdkHome, BooleanSupplier ideRunning)`. Config folders = direct subfolders of `jetBrains` whose name starts with `IdeaIC` or `IntelliJIdea` (case-insensitive). Messages: "Atlas nie działa na pełnym JDK 21 — nie można skonfigurować IntelliJ (<java.home>: <powód>)"; "Nie znaleziono konfiguracji IntelliJ IDEA na tym koncie — uruchom IntelliJ raz i powtórz przygotowanie"; "Zamknij IntelliJ IDEA i uruchom przygotowanie ponownie"; per-folder failure "Nie udało się skonfigurować JDK w <folder> (<powód>)". Unchanged result (merge equals current text) → no write.

#### 3. Unit tests

**Files**: `src/test/java/pl/atlas/steps/JdkTableXmlTest.java`, `IntellijJdkStepTest.java`

**Intent**: Pin the entry format, the merge and the refusals.

**Contract**: fake JDK home in `@TempDir` (`release`, `bin\javac.exe`, optional `lib\src.zip`). `JdkTableXmlTest`: skeleton from null; entry has name `21`, type, version, homePath, one classPath root per module, sourcePath only with src.zip, annotationsPath; existing `21` replaced; other SDKs kept; malformed XML → error; not-21 release → error; missing javac → error. `IntellijJdkStepTest`: two config folders (one without `options`) both get the entry, `options` created; other products (e.g. `PyCharmCE2024.3`) untouched; backup created once and not overwritten on re-run; second run does not rewrite (mtime/bytes unchanged); IDE running → error, no file written; no config folders → error; invalid JDK → error, nothing written; one folder with malformed XML → error naming it while the other folder is configured.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms only `jdk.table.xml` (+ `.atlas-kopia`, `.atlas-nowy`) in IntelliJ config folders is ever written, and nothing while IntelliJ runs

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Planner, wiring and PRD

### Changes Required:

#### 1. Step kind and planner

**Files**: `src/main/java/pl/atlas/preparation/StepKind.java`, `PreparationStep.java`, `PreparationPlanner.java`, `src/test/java/pl/atlas/preparation/PreparationPlannerTest.java`

**Intent**: Show and run the step when an INF.04 Java project is prepared.

**Contract**: `StepKind.IDE_JDK_SETUP("intellij-jdk", false)`; `PreparationStep.IDE_JDK_SETUP` labelled "Skonfiguruj JDK 21 w IntelliJ"; planner adds it after BOOTSTRAP_RECREATE for INF.04 when CONSOLE or DESKTOP is selected; planner tests updated (INF.04 web-only has no such step).

#### 2. Wiring

**File**: `src/main/java/pl/atlas/App.java`

**Contract**: `StepKind.IDE_JDK_SETUP → new IntellijJdkStep()`.

#### 3. PRD

**File**: `context/foundation/prd.md`

**Intent**: Record the decision.

**Contract**: FR-019 "Aplikacja przy INF.04 (części konsolowa/desktopowa) rejestruje dostarczane z nią JDK 21 w IntelliJ IDEA jako SDK „21”, tak aby projekty otwierały się bez ręcznej konfiguracji. Priority: must-have" with a Socrates note; Guardrail amended: "…poza wskazanymi folderami oraz wpisem SDK „21” w konfiguracji IntelliJ IDEA…"; Non-Goal amended: JDK 21 ships with Atlas (installer runtime = full JDK 21).

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- IntelliJ closed, INF.04 desktop part: "Skonfiguruj JDK 21 w IntelliJ" OK; opening `Desktop\desktop` shows no SDK error and "Main" opens the JavaFX window offline
- IntelliJ open: the step shows BŁĄD "Zamknij IntelliJ IDEA…"
- INF.04 web part only: the step is not in the list

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- XML format/merge, step refusals, idempotence, backups.

### Integration Tests:

- None automated against a real IntelliJ; manual steps above.

### Manual Testing Steps:

1. Close IntelliJ; INF.04 desktop part; Przygotuj; open `Desktop\desktop`; run Main.
2. Open IntelliJ; Przygotuj again.
3. Select web only; check the list.

## Performance Considerations

A few small XML files; negligible.

## Migration Notes

The first run backs up each `jdk.table.xml` to `jdk.table.xml.atlas-kopia`.

## References

- PRD: `context/foundation/prd.md` (Guardrails, Non-Goals, FR-008, FR-017)
- Templates: `C:\AtlasSzablony\konsolowa`, `C:\AtlasSzablony\desktopowa`
- Code: `src/main/java/pl/atlas/preparation/PreparationPlanner.java`, `StepKind.java`, `src/main/java/pl/atlas/App.java`, `src/main/java/pl/atlas/settings/SystemLocations.java:76`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Step logic (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — afbc6e1
- [x] 1.2 All unit tests pass: `mvn -q test` — afbc6e1

#### Manual

- [x] 1.3 Reviewer confirms only jdk.table.xml (+ .atlas-kopia, .atlas-nowy) is written, and nothing while IntelliJ runs

### Phase 2: Planner, wiring and PRD

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 809d361

#### Manual

- [x] 2.2 IntelliJ closed, desktop part: step OK; Desktop\desktop opens without SDK error and Main runs offline — 40d4c26
- [x] 2.3 IntelliJ open: BŁĄD "Zamknij IntelliJ IDEA…" — 40d4c26
- [x] 2.4 Web part only: the step is not in the list — 40d4c26
