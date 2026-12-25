# Auto decisions — fr-017-console-project

- setup · Console template form → user chose: IntelliJ project without a build tool (src, .iml, .idea)
- setup · Name handling → user chose: folder name only, contents copied unchanged
- plan · Complexity / question budget → LOW (one handler on the BootstrapStep copy pattern)
- plan · One handler for PROJECT_CREATE (runner maps kinds, not parts) → ProjectCreateStep; console = plain copy, other parts end "niezaimplementowany dla części <x>" until FR-008/009/010
- plan · Target already exists (failed delete) → BŁĄD, nothing overwritten (FR-007 open risk)
- plan · Copy strategy → copy to <name>.atlas-nowy, then move into place; leftover .atlas-nowy deleted first (BootstrapStep pattern, converges after interruption)
- plan · Empty or missing template → BŁĄD (as bootstrap)
- plan · Phases → 1. step + tests, 2. wiring
- impl-review · F1 fresh copy swapped for a junction → Fix now: post-move real-path check, entry removed, residual risks documented
- impl-review · F2 leftover .atlas-nowy after rename → Fix now: ProjectDeleteStep removes <name>.atlas-nowy too
- impl-review · F3 working folder created before overlap check → Fix now: projected real-path check before creation
- impl-review · F4/F5/F6 message, cleanup scope, move hint → Fix now
- impl-review · F7 link test gaps → tests added
