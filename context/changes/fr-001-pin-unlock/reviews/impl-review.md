<!-- IMPL-REVIEW-REPORT -->
# Implementation Review: FR-001 PIN unlock

- **Plan**: context/changes/fr-001-pin-unlock/plan.md
- **Scope**: Full plan
- **Reviewed phases**: 1, 2
- **Date**: 2026-12-11
- **Verdict**: NEEDS ATTENTION
- **Findings**: 0 critical, 4 warnings, 4 observations

## Verdicts

| Dimension | Verdict |
|-----------|---------|
| Plan Adherence | PASS |
| Scope Discipline | PASS |
| Safety & Quality | WARNING |
| Architecture | PASS |
| Pattern Consistency | PASS |
| Success Criteria | PASS |

Automated criteria re-run on 2026-12-11: `mvn -q compile` ✓, `mvn test` 36/36 ✓, `grep -rE "primary|secondary" src/` finds nothing ✓. Manual rows 1.4 and 2.3–2.8 are all ticked. The user confirmed them in conversation ("I think it's working"); there is no separate evidence.

Plan drift: every planned item is MATCH. There are two small supporting additions that are not in the plan: `PasswordHasher.isWellFormed` and a non-atomic move fallback.

## Findings

### F1 — Lock bypass by swapping in a known-PIN security file

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/security/SecurityStore.java:44-60, PreferencesSetupMarker.java:17
- **Detail**: `state()` accepts any well-formed file as READY, and the registry marker is a plain boolean. A student can copy a `security.properties` with a PIN they know (from Atlas at home, or hand-computed PBKDF2) over `%PROGRAMDATA%\Atlas\security.properties` and unlock. No registry editing is needed, so this is easier than the limitations the plan accepted.
- **Fix A ⭐ Recommended**: Store a fingerprint of the file (SHA-256 of the `pin.hash` value) as the marker value instead of `true`; return TAMPERED when it doesn't match.
  - Strength: Raises the bypass to registry editing, the level the plan already accepted; a small change confined to SetupMarker and SecurityStore.
  - Tradeoff: The self-healing READY branch must go (a file without a matching marker is TAMPERED), and the tests need updating.
  - Confidence: HIGH — the marker already sits on its own channel.
  - Blind spot: Doesn't help if the registry is writable by students, which is likely.
- **Fix B**: Accept the risk and add it to the plan/brief's Open Risks.
  - Strength: No code change; on a shared account no local scheme is really tamper-proof.
  - Tradeoff: Leaves the easiest bypass path in place.
  - Confidence: MEDIUM — depends on how capable the students are.
  - Blind spot: Whether students can reach `C:\ProgramData` in Explorer.
- **Decision**: FIXED (Fix A): marker stores SHA-256 fingerprint of pin.hash+master.hash; mismatch or missing marker → TAMPERED; self-heal removed; test swappedInValidFileFromAnotherStationIsTampered (break-checked).

### F2 — PIN hash can be cracked offline from a readable file

- **Severity**: ⚠️ WARNING
- **Impact**: 🔎 MEDIUM — real tradeoff; pause to reason through it
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/security/PinPolicy.java:21-31, PasswordHasher.java:19
- **Detail**: A 6-digit PIN has 10^6 candidates. With 210k-iteration PBKDF2 that is roughly 14 h on one CPU core, and far less on a GPU. The student can read the file, and the in-memory throttle does nothing against offline guessing. Under a shared Windows account there's no practical place to keep a secret the student can't read.
- **Fix**: Record it as an accepted risk in plan-brief Open Risks and in the README. Optionally recommend 8-digit PINs in the setup note.
  - Strength: Makes the trust model explicit for whoever writes FR-002.
  - Tradeoff: No technical mitigation.
  - Confidence: HIGH — the same-account constraint is a fact from the PRD.
  - Blind spot: None significant.
- **Decision**: FIXED: accepted risk documented in README (Ograniczenia zabezpieczeń) and plan-brief Open Risks; setup note recommends 8-digit PIN.

### F3 — Setup gets stuck if the marker write fails after the file is written

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/security/SecurityStore.java:79-82, SetupController.java:46-54
- **Detail**: If `marker.set()` throws after a successful write, setup shows the generic error. Every retry then hits "already configured", which shows the same error, so the teacher is stuck on setup until a restart. It fails closed, but the teacher is never told the cause.
- **Fix**: In `initialize`, treat a failure of `marker.set()` after the file write as success (best effort, as in `state()`); the next `state()` call self-heals the marker.
- **Decision**: FIXED (adapted to F1): marker.set() failure rolls back the file and rethrows, so retry starts from FIRST_RUN; test failedMarkerWriteRollsBackFileAndAllowsRetry.

### F4 — Tampering while the lock screen is open shows up as a wrong PIN

- **Severity**: ⚠️ WARNING
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/LockController.java:51-71
- **Detail**: If the file is deleted or corrupted while the lock screen is showing, `verifyPin` returns false and the teacher gets "Nieprawidłowy PIN" plus growing delays even with the correct PIN. The tamper message never appears.
- **Fix**: In `unlock()`, check `securityStore.state()` first; on TAMPERED, show the tamper message, disable input, and don't record a failure.
- **Decision**: FIXED: unlock() re-checks state(); TAMPERED shows tamper message, disables input, no recordFailure.

### F5 — Window between the state check and the file write in initialize

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/security/SecurityStore.java:67, 114-116
- **Detail**: `initialize` checks FIRST_RUN, hashes for about 0.5 s, then moves with `REPLACE_EXISTING`. If two Atlas instances run setup at once, the later one silently overwrites the earlier one's file.
- **Fix**: Drop `REPLACE_EXISTING` from both moves, so the move fails if the file has appeared in the meantime.
- **Decision**: FIXED: final move is Files.move(temp, file) without options (ATOMIC_MOVE dropped too — on Windows it always replaces); existing file → FileAlreadyExistsException.

### F6 — An exception in the unlock handler skips the throttle and leaves no message

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/LockController.java:51-66, SetupController.java:35,65
- **Detail**: If `verifyPin` throws (for example `marker.isSet()` on a broken prefs node), `recordFailure()` is skipped. An FXML load failure in `setRoot("main")` escapes to the FX thread with no message. Neither path unlocks the app.
- **Fix**: Catch a RuntimeException in `unlock()`: record a failure and show a generic error.
- **Decision**: FIXED: RuntimeException from verifyPin counts as a failure with message "Nie udało się sprawdzić PIN-u."; unreadable marker → TAMPERED (test unreadableMarkerIsTampered).

### F7 — Uncapped PBKDF2 iteration count read from the file

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/security/PasswordHasher.java:43
- **Detail**: Known since Phase 1. A file edited to hold a huge iteration count freezes the lock screen (still fail-closed).
- **Fix**: Have `isWellFormed`/`verify` reject an iteration count above 10× the default.
- **Decision**: FIXED: iterations > 10× default rejected by parse (test iterationCountAboveCapIsRejected).

### F8 — Clearing the char[] copies only partly protects the PIN in memory

- **Severity**: 💡 OBSERVATION
- **Impact**: 🏃 LOW — quick decision; fix is obvious and narrowly scoped
- **Dimension**: Safety & Quality
- **Location**: src/main/java/pl/atlas/LockController.java:55, SetupController.java:36-39, PasswordHasher.java:28,43
- **Detail**: `PasswordField.getText()` returns an immutable String, so zeroing the copied char[] doesn't remove the PIN from the heap. The arrays holding the derived hashes are never zeroed either. This matters little for a local desktop app.
- **Fix**: Zero the derived-key arrays in PasswordHasher; don't count on the char[] clearing as a guarantee.
- **Decision**: FIXED: derived-key arrays zeroed in hash() and verify().
