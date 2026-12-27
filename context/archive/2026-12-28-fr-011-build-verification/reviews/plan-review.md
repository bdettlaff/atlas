# Plan Review — fr-011-build-verification

**Verdict:** sound; one fix applied.

## Findings

### F1 — Gradle daemon would linger for hours (important)

A daemon started by the verify step keeps ~1 GB and file locks on the student's machine.

- **Fix (applied):** `--no-daemon` (already in the contract) and the copy is built in temp, so a lock never blocks the next delete of the real project.

### F2 — First Android verify unpacks Gradle into the account's `.gradle` (minor)

~300 MB written once to `%USERPROFILE%\.gradle`; Android Studio would do the same on first sync, so it even speeds up the student's first sync.

- **Fix:** accept, note in README.

### F3 — Vite build writes into node_modules? (minor)

Vite bundles its config into a temporary file next to it and removes it; nothing persists in the project. Checked in the real run (project listing before/after).

- **Fix:** covered by success criterion 1.2.
