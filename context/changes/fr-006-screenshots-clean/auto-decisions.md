# Auto decisions — fr-006-screenshots-clean

- plan · Complexity / question budget → LOW, 4 decisions (one handler following the BootstrapStep pattern)
- plan · What "clean" means → delete contents, keep folder, create if missing (students and screenshot tools expect the folder)
- plan · Undeletable entry → best effort, BŁĄD with count + first failure (independent files; re-run converges)
- plan · Screenshots folder is a link at run time → BŁĄD, nothing deleted (junction planted after validation must not redirect delete)
- plan · Run-time re-check → real path vs XAMPP/templates/working with FR-014 rules (closes FR-014 open risk)
- plan · Validator rule screenshots ≠ working\bootstrap → not in scope (harmless overlap; keeps change to one step)
- plan · Phases → 1. step + tests, 2. wiring (mirrors FR-015)
- plan-review · F1 folder created before overlap re-check → documented as accepted (harmless, nothing deleted)
- impl-review · F1 two real-path resolutions (TOCTOU) → Fix now: SafeFiles.realDirectoryUnlessLink, one real path for link check, overlap check and listing (same pattern as deleteTree)
- impl-review · F2 containing-working test hit XAMPP branch → Fix now: working one level deeper, full message asserted
- impl-review · F3 parent junction residual risk → documented in class Javadoc (NIO cannot pin ancestors)
- impl-review · F4 deletion message repeated the path → Fix now: FileSystemException.getReason()
- impl-review · F5 deleteTree duplicated link test → Fix now: deleteTree uses realDirectoryUnlessLink
- impl-review · F6 no XAMPP-inside test → Fix now: test added
