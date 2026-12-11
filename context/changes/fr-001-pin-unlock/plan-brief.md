# FR-001 PIN unlock — Plan Brief

> Full plan: `context/changes/fr-001-pin-unlock/plan.md`

## What & Why

Atlas must open behind a shared teacher PIN so that a student cannot start the irreversible station cleanup during the exam (PRD FR-001, Access Control). Without the correct PIN no other view — and so no cleaning or project-creating operation — is reachable.

## Starting Point

The repo is the bare JavaFX FXML archetype: `App` with `setRoot(fxml)` navigation and two placeholder views. No storage layer, no tests yet (JUnit already in `pom.xml`).

## Desired End State

First launch asks a teacher to set a PIN (6–8 digits) and a master password; only salted hashes are stored. Every later launch shows a lock screen; the right PIN opens the (placeholder) main view, wrong PINs trigger a growing delay. Deleting the security file does not reopen setup — the app stays locked until an admin resets it per README.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Initial PIN | First-run setup screen (PIN + master password) | No guessable default PIN; FR-002's master password exists from day one |
| Missing/corrupt PIN file | Stay locked (fail closed) | Students share the Windows account and could otherwise delete the file to reset the PIN |
| How "after setup" is detected | Hashes in `%PROGRAMDATA%\Atlas\security.properties` + "initialized" marker in registry (`java.util.prefs`); setup only if both absent | A single file cannot tell a fresh install from a deleted file |
| Wrong attempts | Growing delay: 3rd failure 5 s, 4th 10 s, then 30 s; in-memory | Makes guessing impractical without ever locking teachers out |
| Re-lock | None — locked only at start | User decision during planning (dropped idle timeout and lock button) |
| PIN format | 6–8 digits; master ≥ 8 chars, ≠ PIN | Fast to type at every station, strong enough with the delay |
| Hashing | PBKDF2-HMAC-SHA256, 16-byte salt, 210k iterations (JDK only) | No new dependencies, fully offline |

## Scope

**In scope:** security rules, hashing, storage + state detection, attempt throttle, setup/lock/main-placeholder views, JUnit tests, README reset procedure.

**Out of scope:** PIN change (FR-002), re-locking, persistent lockout, exam/preparation features (FR-003+), installer changes, defence against registry editing.

## Architecture / Approach

JavaFX-free package `pl.atlas.security` (`PinPolicy`, `PasswordHasher`, `SecurityStore` + `SetupMarker`, `AttemptThrottle`) tested with JUnit. `App` builds the services, injects them via an `FXMLLoader` controller factory and routes: `FIRST_RUN` → setup, `READY`/`TAMPERED` → lock; `main` is reachable only after successful setup or unlock.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Security core (no UI) | Tested rules, hashing, fail-closed storage, throttle | Write order file→marker must hold, or a crash leaves a station permanently locked |
| 2. Setup & lock screens | Working first-run, unlock and tamper screens; placeholders removed | Countdown/disabled UI state and FX-thread hashing latency |

**Prerequisites:** IntelliJ's bundled Maven 3.9.11 with `JAVA_HOME` = `C:/Users/bartl/.jdks/ms-21.0.10` (JDK 21); verified that `compile` succeeds. Full invocation in the plan's Current State Analysis.
**Estimated effort:** ~1–2 sessions across 2 phases.

## Open Risks & Assumptions

- No re-lock: a teacher who leaves Atlas open on a station leaves it unprotected until the window is closed (accepted).
- A student who deletes both the file and the registry key (or edits the registry) can re-run setup; protection targets casual tampering only. Swapping in a foreign `security.properties` is detected (registry marker holds a SHA-256 fingerprint of the hashes — impl-review F1).
- The PIN hash is readable by the student and can be brute-forced offline (10^6 PINs ≈ hours on CPU, faster on GPU); no secret storage is available on a shared account. Accepted; setup recommends 8 digits (impl-review F2).
- Assumes the "egzamin" account can create `%PROGRAMDATA%\Atlas\` (default ProgramData ACL allows users to create folders).
- PBKDF2 cost on old station hardware may need moving verification off the FX thread.

## Success Criteria (Summary)

- A fresh station forces setup; afterwards nothing beyond the lock screen opens without the PIN.
- Repeated wrong PINs slow down, correct PIN always works after the delay.
- Deleting the security file never grants access.
