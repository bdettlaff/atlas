# Auto decisions — fr-007-project-delete

- plan · Complexity / question budget → LOW, 4 decisions (one handler following ScreenshotsCleanStep / SafeFiles)
- plan · Project folder missing → OK, nothing to do (re-run convergence)
- plan · Project folder is a link at run time → delete only the link entry, target untouched (SafeFiles.deleteTree semantics)
- plan · Run-time re-check → real path must be <real working>\<name>, not bootstrap, not overlapping XAMPP/screenshots/templates; else BŁĄD, nothing deleted (closes the FR-014/FR-013 window)
- plan · Locked file → stop at the first failure (SafeFiles.deleteTree), BŁĄD naming the project and entry with a hint to close the IDE; re-run converges
- plan · Phases → 1. step + tests, 2. wiring (mirrors FR-006/FR-005)
- plan-review · O1 JDK 26 junction detection → documented in Open Risks (safe failure)
- impl-review · F1 tautological re-check / working-folder junction → Fix now: checked real working path (link → BŁĄD), ancestor risk documented
- impl-review · F2 step trusted the name → Fix now: shared ProjectNames.isValidName, step refuses invalid names and bootstrap
- impl-review · F3 deleteTree re-resolves → documented residual risk
- impl-review · F4 misleading link message → reworded
- impl-review · F5 fail-open existence check → skip only on notExists
- impl-review · F6 test gaps → junction-on-Desktop and invalid-name tests
