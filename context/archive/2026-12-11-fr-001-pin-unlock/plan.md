# FR-001 PIN unlock Implementation Plan

## Overview

Gate the whole Atlas app behind a shared teacher PIN (PRD FR-001, Access Control). On a fresh station the first launch asks a teacher to set the PIN and the master password (the latter is consumed later by FR-002). Every later launch shows a lock screen; no other view — and therefore no cleaning or project-creating operation — is reachable without the correct PIN. The goal from the PRD: a student cannot start the cleanup during the exam.

## Current State Analysis

- The repo is the untouched `javafx-archetype-fxml` skeleton: `App.java` loads `primary.fxml` and switches views with `App.setRoot(String fxml)` (`src/main/java/pl/atlas/App.java:19-29`); `PrimaryController`/`SecondaryController` and their FXML are placeholders.
- No settings/storage layer, no `src/test/` tree. JUnit (BOM 6.1.3) and surefire 3.6.1 are already declared in `pom.xml:15,44-47,60-63`.
- `module-info.java` requires only `javafx.controls` and `javafx.fxml`.
- Students work on the same Windows account ("egzamin") as Atlas, so anything Atlas writes is readable/deletable by the student — the storage design must fail closed when files disappear.
- `tech-stack.md` requires logic layered apart from the UI; the security logic therefore lives in a JavaFX-free package that JUnit can test directly.
- Maven is not on PATH and there is no `mvnw`; use IntelliJ's bundled Maven 3.9.11 with JDK 21 (verified: `mvn -q compile` succeeds). In a shell, `mvn` in the commands below means:
  `JAVA_HOME="C:/Users/bartl/.jdks/ms-21.0.10" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4.1/plugins/maven/lib/maven3/bin/mvn.cmd"`

## Desired End State

- First launch on a station (no stored PIN and no "initialized" marker) → setup screen: PIN (6–8 digits, entered twice) and master password (≥ 8 chars, ≠ PIN, entered twice). On save, only salted PBKDF2 hashes are stored, then the main view opens.
- Every later launch → lock screen. Correct PIN → main view. Wrong PIN → "Nieprawidłowy PIN"; from the 3rd consecutive failure the input is disabled for a growing time (5 s, 10 s, then 30 s for every further failure) with a visible countdown; the counter resets on success or app restart.
- If the marker exists but the security file is missing or corrupt → lock screen shows a tamper error, input disabled, no setup offered. README documents the teacher recovery procedure.
- The app stays unlocked until it is closed (no re-lock).

### Key Discoveries:

- `App.setRoot` (`src/main/java/pl/atlas/App.java:25-27`) is the existing navigation mechanism — reuse it, keep `main` reachable only from successful setup/unlock.
- JDK provides everything: `SecretKeyFactory` `PBKDF2WithHmacSHA256`, `SecureRandom`, `java.util.prefs.Preferences` (Windows backend = `HKCU\Software\JavaSoft\Prefs`), `Properties` — no new dependencies, stays offline.
- A missing file alone cannot distinguish "fresh install" from "student deleted it"; a second, independent marker (registry via `Preferences`) is what makes "stay locked" possible.

## What We're NOT Doing

- No re-locking: no idle timeout, no manual "Zablokuj" button — the app locks only at start (user decision during planning).
- No PIN change / master-password flow (FR-002 — separate change); this change only *creates* the master-password hash at setup.
- No persistent attempt counter or hard lockout — the delay is in-memory and resets on restart.
- No protection against a user who deletes both the file and the registry marker, or who edits the registry (accepted limitation, see brief risks).
- No settings, exam selection or preparation logic (FR-003+); the main view is a placeholder.
- No jpackage/installer changes.

## Implementation Approach

A JavaFX-free `pl.atlas.security` package holds all rules, hashing, storage and throttling, fully unit-tested with a temp directory, an in-memory marker and a fixed `Clock`. Thin FXML controllers sit on top and receive the services through an `FXMLLoader` controller factory set up in `App`. `App.start` routes on the store's state: `FIRST_RUN` → setup, `READY` / `TAMPERED` → lock.

## Critical Implementation Details

- **State sequencing**: `initialize` must write the security file (atomically: temp file + `Files.move` with `ATOMIC_MOVE`/`REPLACE_EXISTING`) *before* setting the marker. The reverse order would leave a marker without a file after a crash → permanent TAMPERED on a station that was never set up.
- **Fail closed**: any exception or unparsable value while reading the file when the marker is set must yield `TAMPERED`, never `FIRST_RUN`.

## Phase 1: Security core (no UI)

### Overview

Rules, hashing, storage with state detection, and attempt throttling as plain Java, covered by JUnit.

### Changes Required:

#### 1. Module descriptor

**File**: `src/main/java/module-info.java`

**Intent**: Allow use of the Preferences API and expose the new package to the app/tests.

**Contract**: add `requires java.prefs;`; `pl.atlas.security` is a normal package of module `pl.atlas` (export not needed unless tests require it).

#### 2. PIN / master-password rules

**File**: `src/main/java/pl/atlas/security/PinPolicy.java`

**Intent**: Single place that validates the formats agreed in planning and returns Polish, user-facing messages.

**Contract**: PIN valid iff matches `^\d{6,8}$`. Master password valid iff length ≥ 8 and not equal to the PIN. Validation returns an empty result or an error message (e.g. `Optional<String>`); inputs are `char[]`.

#### 3. Hashing

**File**: `src/main/java/pl/atlas/security/PasswordHasher.java`

**Intent**: Derive and verify salted hashes so the PIN and master password are never stored in clear text.

**Contract**: `String hash(char[] secret)` → `"pbkdf2-sha256:<iterations>:<saltB64>:<hashB64>"` with 16-byte `SecureRandom` salt, 210 000 iterations, 256-bit key; `boolean verify(char[] secret, String encoded)` re-derives using the stored parameters and compares with `MessageDigest.isEqual`; malformed `encoded` → `false` (never throws to the caller).

#### 4. Storage and state detection

**Files**: `src/main/java/pl/atlas/security/SecurityStore.java`, `SecurityState.java`, `SetupMarker.java`, `PreferencesSetupMarker.java`

**Intent**: Persist the two hashes and decide whether the app is in first run, ready, or tampered.

**Contract**:
- `enum SecurityState { FIRST_RUN, READY, TAMPERED }`.
- `interface SetupMarker { boolean isSet(); void set(); }`; production impl `PreferencesSetupMarker` uses `Preferences.userRoot().node("pl/atlas")`, key `initialized=true` (flush after write).
- `SecurityStore(Path securityFile, SetupMarker marker, PasswordHasher hasher)`; production file = `%PROGRAMDATA%\Atlas\security.properties` (fallback `C:\ProgramData` if the variable is missing), parent dir created on write.
- File format (`Properties`): `version=1`, `pin.hash=…`, `master.hash=…`.
- `state()`: marker not set and file absent → `FIRST_RUN`; file present and both hashes parse → `READY` (also sets marker if missing, self-healing); marker set and file missing/unreadable/incomplete → `TAMPERED`; marker not set but file present-but-corrupt → `TAMPERED`.
- `initialize(char[] pin, char[] master)`: allowed only in `FIRST_RUN` (else `IllegalStateException`); validates via `PinPolicy`; writes file atomically, then sets marker.
- `verifyPin(char[] pin)`: `true` only in `READY` and on hash match.

#### 5. Attempt throttle

**File**: `src/main/java/pl/atlas/security/AttemptThrottle.java`

**Intent**: Make guessing impractical without ever locking teachers out permanently.

**Contract**: constructed with a `java.time.Clock`. `recordFailure()`, `recordSuccess()` (resets), `Duration remainingLockout()`. Consecutive failures 1–2 → no delay; 3rd → 5 s; 4th → 10 s; 5th and later → 30 s each. In-memory only.

#### 6. Unit tests

**Files**: `src/test/java/pl/atlas/security/{PinPolicyTest,PasswordHasherTest,SecurityStoreTest,AttemptThrottleTest}.java`

**Intent**: Pin down the agreed rules and the fail-closed state table.

**Contract**: `SecurityStoreTest` uses `@TempDir` and an in-memory `SetupMarker`; covers every row of the `state()` table, `initialize` refusing outside `FIRST_RUN`, the file containing no plain PIN, and file-before-marker ordering. `AttemptThrottleTest` uses a mutable/fixed `Clock`. Boundary cases: PIN of 5, 6, 8, 9 digits, PIN with a letter, master of 7/8 chars, master equal to PIN.

### Success Criteria:

#### Automated Verification:

- Project compiles: `mvn -q compile`
- All security unit tests pass: `mvn -q test`
- Security file written by tests contains neither the plain PIN nor the plain master password (asserted in `SecurityStoreTest`)

#### Manual Verification:

- Reviewer confirms the `state()` table in tests matches the "Desired End State" fail-closed rules

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful before proceeding to the next phase.

---

## Phase 2: Setup & lock screens

### Overview

Replace the archetype placeholder views with setup, lock and main views and route `App` by security state.

### Changes Required:

#### 1. App routing and service wiring

**File**: `src/main/java/pl/atlas/App.java`

**Intent**: Build the production `SecurityStore` and `AttemptThrottle` once, inject them into controllers, and pick the first view by state.

**Contract**: `start()` → `FIRST_RUN` ⇒ `setup`, `READY`/`TAMPERED` ⇒ `lock`. `loadFXML` uses an `FXMLLoader` controller factory that passes the services to controllers. Window title "Atlas". `main` is loaded only from successful setup/unlock.

#### 2. Setup view

**Files**: `src/main/resources/pl/atlas/setup.fxml`, `src/main/java/pl/atlas/SetupController.java`

**Intent**: First-run form for PIN and master password.

**Contract**: four `PasswordField`s (PIN, powtórz PIN, hasło główne, powtórz hasło główne), "Zapisz" button, error label. Shows `PinPolicy` messages and "Wartości się nie zgadzają" on mismatch. On success → `SecurityStore.initialize` → `App.setRoot("main")`. Polish labels; short note that the master password is needed to change the PIN.

#### 3. Lock view

**Files**: `src/main/resources/pl/atlas/lock.fxml`, `src/main/java/pl/atlas/LockController.java`

**Intent**: PIN entry that is the only path to the main view.

**Contract**: `PasswordField` (Enter submits) + "Odblokuj" button + message label. Wrong PIN → "Nieprawidłowy PIN". While `remainingLockout()` > 0 the field and button are disabled and the label counts down (JavaFX `Timeline`, 1 s ticks). In `TAMPERED` state: field/button disabled, message "Brak lub uszkodzony plik zabezpieczeń. Skontaktuj się z administratorem (zob. README)." Field cleared after each attempt.

#### 4. Main placeholder view

**Files**: `src/main/resources/pl/atlas/main.fxml`, `src/main/java/pl/atlas/MainController.java`

**Intent**: Destination after unlock; holds the place for FR-003+.

**Contract**: label "Atlas odblokowany — przygotowanie stanowiska (wkrótce)". No operations.

#### 5. Remove archetype placeholders

**Files**: `PrimaryController.java`, `SecondaryController.java`, `primary.fxml`, `secondary.fxml`

**Intent**: Delete so nothing bypasses the lock.

**Contract**: files removed; no references left.

#### 6. Recovery docs

**File**: `README.md`

**Intent**: Tell a teacher/admin how to reset a station that shows the tamper error.

**Contract**: section "Reset zabezpieczeń": delete `%PROGRAMDATA%\Atlas\security.properties` and run `reg delete "HKCU\Software\JavaSoft\Prefs\pl\atlas" /f`, then start Atlas to run setup. (Rewrite README as UTF-8; it is currently UTF-16.)

### Success Criteria:

#### Automated Verification:

- Project compiles and tests pass: `mvn -q test`
- No references to the removed placeholder views remain: `grep -rE "primary|secondary" src/` returns nothing

#### Manual Verification:

- Fresh station (no file, no marker): `mvn javafx:run` shows setup; invalid PIN (5 digits, letters) and mismatches show messages; valid input opens the main view
- Restart: lock screen appears; correct PIN opens main view, wrong PIN shows "Nieprawidłowy PIN"
- Three wrong PINs in a row disable input with a 5 s countdown; next failure 10 s; then 30 s; correct PIN afterwards works and resets
- Delete `security.properties` (marker kept) and restart: tamper message, input disabled, no setup
- Follow the README reset procedure: setup appears again
- `%PROGRAMDATA%\Atlas\security.properties` contains only hashes (no plain PIN)

**Implementation Note**: After completing this phase and all automated verification passes, pause here for manual confirmation from the human that the manual testing was successful.

---

## Testing Strategy

### Unit Tests:

- `PinPolicy` boundaries (5/6/8/9 digits, non-digits, master 7/8 chars, master == PIN)
- `PasswordHasher` round-trip, wrong secret, distinct salts for equal input, malformed encoded string → `false`
- `SecurityStore` full state table, `initialize` guard, atomic write order, no plain text on disk
- `AttemptThrottle` delay sequence and reset with a controlled `Clock`

### Integration Tests:

- None automated (JavaFX UI); covered by the manual steps.

### Manual Testing Steps:

1. Remove `%PROGRAMDATA%\Atlas\` and the registry key, run `mvn javafx:run`, complete setup.
2. Restart, test correct/wrong PIN and the delay sequence.
3. Delete only the security file, restart, confirm tamper lock; apply README reset.

## Performance Considerations

PBKDF2 with 210 000 iterations costs roughly 100–300 ms per verification; acceptable for a manual unlock. Run it on the FX thread only if it stays under ~300 ms on station hardware; otherwise move to a `Task`.

## Migration Notes

None — no existing stored data.

## References

- PRD: `context/foundation/prd.md` (FR-001, FR-002, Access Control)
- Tech stack: `context/foundation/tech-stack.md`
- Navigation pattern: `src/main/java/pl/atlas/App.java:19-29`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Security core (no UI)

#### Automated

- [x] 1.1 Project compiles: `mvn -q compile` — f81aad3
- [x] 1.2 All security unit tests pass: `mvn -q test` — f81aad3
- [x] 1.3 Security file written by tests contains neither the plain PIN nor the plain master password — f81aad3

#### Manual

- [x] 1.4 Reviewer confirms the `state()` table in tests matches the fail-closed rules — f81aad3

### Phase 2: Setup & lock screens

#### Automated

- [x] 2.1 Project compiles and tests pass: `mvn -q test` — 0594469
- [x] 2.2 No references to the removed placeholder views remain — 0594469

#### Manual

- [x] 2.3 Fresh station shows setup; invalid input and mismatches show messages; valid input opens main view — 0594469
- [x] 2.4 Restart shows lock screen; correct PIN opens main, wrong PIN shows error — 0594469
- [x] 2.5 Wrong-attempt delay sequence 5 s / 10 s / 30 s works and resets on success — 0594469
- [x] 2.6 Deleted security file with marker kept shows tamper lock, no setup — 0594469
- [x] 2.7 README reset procedure brings back setup — 0594469
- [x] 2.8 Security file contains only hashes — 0594469
