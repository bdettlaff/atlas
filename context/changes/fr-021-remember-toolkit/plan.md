# FR-021 Remember Desktop Toolkit Implementation Plan

## Overview

The JavaFX/Swing choice on the main screen (FR-020) survives restarts: Atlas selects the toolkit chosen last time.

## Current State Analysis

- `MainController.initialize` selects `DesktopToolkit.defaultToolkit()` and refreshes on change (`src/main/java/pl/atlas/MainController.java`, toolkit wiring from FR-020).
- `settings.properties` (`SettingsStore`) is a strict schema of station paths and project names, validated as a whole; a UI choice does not belong there.
- `PreferencesSetupMarker` already stores a value in `Preferences.userRoot().node("pl/atlas")` (`src/main/java/pl/atlas/security/PreferencesSetupMarker.java`); `java.prefs` is required in `module-info.java`.

## Desired End State

- Choosing Swing, closing and restarting Atlas → Swing is selected; same for JavaFX.
- Nothing stored, or an unknown stored value → JavaFX.
- A failed write never blocks the UI (choice still applies to the current plan).

## What We're NOT Doing

- No change to `settings.properties` or the Settings screen; no remembering exam or part selection.

## Phase 1: Store and restore the toolkit

### Changes Required:

#### 1. Preference store

**File**: `src/main/java/pl/atlas/settings/UiPreferences.java` (new)

**Intent**: Read and write the last desktop toolkit.

**Contract**: `public class UiPreferences` with constructor `(Preferences node)` and `static UiPreferences createDefault()` (node `pl/atlas`); `DesktopToolkit desktopToolkit()` — stored key `desktop.toolkit` matched to an enum name, else `DesktopToolkit.defaultToolkit()`; `void setDesktopToolkit(DesktopToolkit)` — put + flush, a `BackingStoreException`/`IllegalStateException` is printed and swallowed.

#### 2. Wiring

**Files**: `src/main/java/pl/atlas/MainController.java`, `src/main/java/pl/atlas/App.java`

**Contract**: `MainController` constructor gains `UiPreferences`; `initialize` selects `uiPreferences.desktopToolkit()`; the toolkit listener saves the new selection before refreshing. `App` creates `UiPreferences.createDefault()` once and passes it.

#### 3. Tests

**File**: `src/test/java/pl/atlas/settings/UiPreferencesTest.java` (new)

**Contract**: on a fresh unique user node (removed after each test): empty → JAVAFX; round-trip SWING and JAVAFX; garbage value → JAVAFX; a second instance on the same node reads the saved value.

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`

#### Manual Verification:

- Select Swing, close Atlas, start again: Swing is selected and the step label says "(Swing)"; then JavaFX survives a restart too

## References

- FR-020: `context/archive/2026-12-27-fr-020-desktop-toolkit/plan.md`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Store and restore the toolkit

#### Automated

- [x] 1.1 All unit tests pass: `mvn -q test` — 6d2cc38

#### Manual

- [x] 1.2 Swing and JavaFX choices survive a restart — 6d2cc38
