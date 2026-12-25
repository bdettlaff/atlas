# FR-013 Project names Implementation Plan

## Overview

Let the teacher define the folder name of each INF.04 part's project (PRD FR-013), with defaults `konsola`, `desktop`, `mobile`, `web`. Names are stored with the station paths, validated so that `<working>\<name>` can later be deleted (FR-007) and created (FR-017, FR-008–FR-010) without touching anything else, and edited on the settings screen.

## Current State Analysis

- `StationPaths(xampp, screenshots, templates, working)` is the validated snapshot every `StepHandler` receives (`src/main/java/pl/atlas/settings/StationPaths.java`, `StepHandler.java:17`); it is constructed in 3 main files and 6 test files.
- `SettingsStore` persists the four paths in `%PROGRAMDATA%\Atlas\settings.properties` (`version=1`, `path.*` keys); a missing file means defaults, an incomplete one fails closed (`SettingsStore.java:46-72`).
- `PathValidator.validate(StationPaths)` returns Polish messages; `MainController.checkSettings` and `SettingsController.save` both call it (`MainController.java:204-213`, `SettingsController.java:130`).
- Settings screen: a `GridPane` of four path fields, "Zapisz / Przywróć domyślne / Wróć" (`settings.fxml`, `SettingsController.java`).
- Bootstrap step owns `<working>\bootstrap` (FR-015); screenshots default to `<working>\screeny` (FR-014).
- PRD FR-007 Socrates note: only folders of the selected parts, named from the settings, inside the configured location are deleted.
- Defaults decided by the user (2026-12-25): `konsola`, `desktop`, `mobile`, `web`.

## Desired End State

- Settings screen has a "Nazwy projektów (INF.04)" section with four fields (konsolowa, desktopowa, mobilna, webowa); "Przywróć domyślne" restores the default names too; "Zapisz" validates and saves names with the paths.
- Invalid names (empty, illegal characters, duplicates, colliding with `bootstrap` or another configured folder) are rejected with a Polish message, both on save and on the main screen's settings check (Przygotuj stays disabled).
- A settings file written before this change (no name keys) loads with the default names and no error.
- Every handler receives the names in its snapshot (`paths.names().forPart(part)`), ready for FR-007.

### Key Discoveries:

- Keeping the names inside `StationPaths` leaves the `StepHandler` contract and the runner untouched; a 4-argument constructor with default names keeps every existing construction compiling.
- `Properties` stores ASCII names unchanged; the allowed-character rule makes names safe for Java, Gradle/Android (project and module names) and npm (FR-010 lowercases for `package.json`).

## What We're NOT Doing

- No deletion or creation of projects (FR-007, FR-017, FR-008–FR-010).
- No per-exam or per-session names; one name per part per station.
- No renaming of existing project folders when a name changes (the next Przygotuj of that part deletes under the new name only).
- No settings file version bump; name keys are optional.

## Implementation Approach

A `ProjectNames` value type (one name per `Inf04Part`, defaults, rules), carried as a fifth component of `StationPaths`; `SettingsStore` reads/writes `project.<part>` keys; `PathValidator` adds name checks; the settings screen gets four fields.

## Critical Implementation Details

- **Collision rule uses the same real-path logic as the folder rules**: `<working>\<name>` must not equal `<working>\bootstrap` (case-insensitive) and must not equal, contain or lie inside XAMPP, screenshots or templates — otherwise a future FR-007 delete could remove another configured folder.
- **Old files stay valid**: a missing `project.*` key means the default for that part; a present but blank key is reported by the validator (not a corrupt file), so the teacher can fix it on the settings screen.

## Phase 1: Names model, storage and rules (no UI)

### Overview

`ProjectNames`, its place in `StationPaths`, persistence and validation, fully unit-tested.

### Changes Required:

#### 1. Names value type

**File**: `src/main/java/pl/atlas/settings/ProjectNames.java`

**Intent**: One validated-later name per INF.04 part with defaults.

**Contract**: `public record ProjectNames(Map<Inf04Part, String> byPart)` — compact constructor requires an entry for every part (copied to an unmodifiable `EnumMap`); `static ProjectNames defaults()` → konsola/desktop/mobile/web; `String forPart(Inf04Part part)`; `ProjectNames with(Inf04Part part, String name)`. Values stored as given (stripped by callers); rules live in the validator.

#### 2. Snapshot carries names

**File**: `src/main/java/pl/atlas/settings/StationPaths.java`

**Intent**: Give every handler the names without changing the `StepHandler` contract.

**Contract**: `record StationPaths(Path xampp, Path screenshots, Path templates, Path working, ProjectNames names)`; additional constructor `StationPaths(xampp, screenshots, templates, working)` using `ProjectNames.defaults()`; `defaults(locations)` includes default names.

#### 3. Persistence

**File**: `src/main/java/pl/atlas/settings/SettingsStore.java`

**Intent**: Save and load names with the paths, compatible with existing files.

**Contract**: keys `project.console`, `project.desktop`, `project.mobile`, `project.web` (lower-case enum name). `save` writes all four. `load`: missing key → default name for that part; present value → stripped value as is (blank allowed through to the validator). Version stays `1`.

#### 4. Name rules

**File**: `src/main/java/pl/atlas/settings/PathValidator.java`

**Intent**: Reject names that are unusable or would make a project folder overlap something else.

**Contract**: `validate` appends, after the path messages, per part in `Inf04Part` order: blank → "Nazwa projektu (część <x>): nazwa jest wymagana"; not matching `[A-Za-z][A-Za-z0-9_-]{0,49}` → "Nazwa projektu (część <x>): dozwolone litery, cyfry, „_” i „-”, na początku litera, do 50 znaków"; equal to an earlier part's name ignoring case → "Nazwa projektu (część <x>): taka sama jak dla części <y>"; equal to `bootstrap` ignoring case → "…: zarezerwowana dla folderu „bootstrap”"; `<working>\<name>` equal to / containing / inside XAMPP, screenshots or templates (same normalised forms the path rules use) → "…: folder projektu pokrywa się z <folderem XAMPP | folderem ze screenami | folderem szablonów>". Windows reserved device names (CON, PRN, AUX, NUL, COM1–9, LPT1–9) are rejected with the character-rule message.

#### 5. Unit tests

**Files**: `src/test/java/pl/atlas/settings/ProjectNamesTest.java`, `SettingsStoreTest.java`, `PathValidatorTest.java`

**Intent**: Pin defaults, compatibility and every rule.

**Contract**: `ProjectNamesTest`: defaults, missing part rejected, `with` replaces one part, map unmodifiable. `SettingsStoreTest`: round-trip of custom names; a version-1 file without name keys loads with defaults; a blank name key loads (validator reports it). `PathValidatorTest`: default settings valid; each rule above with its exact message; screenshots at `<working>\screeny` and a name `Screeny` → overlap message; names with digits/underscore/hyphen accepted; `CON` rejected.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Reviewer confirms that no accepted name can make `<working>\<name>` reach `bootstrap`, XAMPP, screenshots or templates

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Settings screen

### Overview

Edit the names on the settings screen.

### Changes Required:

#### 1. Screen and controller

**Files**: `src/main/resources/pl/atlas/settings.fxml`, `src/main/java/pl/atlas/SettingsController.java`

**Intent**: Teacher edits, saves and restores the names.

**Contract**: title "Ustawienia"; below the path grid a heading "Nazwy projektów (INF.04)" and a grid with four rows "Część konsolowa / desktopowa / mobilna / webowa" + `TextField` each (`consoleNameField`, `desktopNameField`, `mobileNameField`, `webNameField`). `fill` shows names; `restoreDefaults` restores names; `save` builds `ProjectNames` from stripped field values and passes the 5-component `StationPaths` to the validator and store. Editing any field clears "Zapisano" like the path choosers do.

### Success Criteria:

#### Automated Verification:

- Project compiles and all tests pass: `mvn -q test`

#### Manual Verification:

- Settings screen shows the four default names; changing the web name to `strona` and saving shows "Zapisano" and the value survives an app restart
- Saving the name `bootstrap` or two equal names shows the matching error and nothing is saved
- "Przywróć domyślne" restores konsola/desktop/mobile/web

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `ProjectNames`, `SettingsStore` compatibility and round-trip, every name rule in `PathValidator`.

### Integration Tests:

- None automated (JavaFX screen); manual steps below.

### Manual Testing Steps:

1. `mvn javafx:run`, unlock, Ustawienia: check the default names.
2. Change and save a name, restart, check it persisted; try `bootstrap` and duplicates.
3. Przywróć domyślne → Zapisz.

## Performance Considerations

None.

## Migration Notes

Existing `settings.properties` (version 1, no name keys) keeps working with default names; the next save adds the keys.

## References

- PRD: `context/foundation/prd.md` (FR-013, FR-007 Socrates note, FR-010)
- FR-014 rules: `context/archive/2026-12-11-fr-014-path-settings/plan-brief.md`
- Code: `src/main/java/pl/atlas/settings/StationPaths.java`, `SettingsStore.java`, `PathValidator.java`, `src/main/java/pl/atlas/SettingsController.java`, `src/main/resources/pl/atlas/settings.fxml`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Names model, storage and rules (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — bacb584
- [x] 1.2 All unit tests pass: `mvn -q test` — bacb584

#### Manual

- [x] 1.3 Reviewer confirms no accepted name can make the project folder reach bootstrap, XAMPP, screenshots or templates — 59503a2

### Phase 2: Settings screen

#### Automated

- [x] 2.1 Project compiles and all tests pass: `mvn -q test` — 7bc7f40

#### Manual

- [x] 2.2 Default names shown; a changed web name is saved and survives a restart — 59503a2
- [x] 2.3 Name bootstrap or duplicate names: error, nothing saved — 59503a2
- [x] 2.4 Przywróć domyślne restores konsola/desktop/mobile/web — 59503a2
