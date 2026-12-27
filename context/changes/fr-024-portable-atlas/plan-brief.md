# FR-024 Portable Atlas — Plan Brief

> Full plan: `context/changes/fr-024-portable-atlas/plan.md`

## What & Why

The teacher prepares nothing: the Android offline bundle lives in the repo and every build ships it; `mvn package` makes `target\dist\Atlas`, which is copied to a station where `Atlas.exe` is run.

## Key Decisions Made

| Decision | Choice | Why |
| --- | --- | --- |
| Bundle source | Tracked in git under `offline/android` | No script on any build machine |
| Gradle zip | Two parts < 100 MB, joined + SHA-checked at build | GitHub rejects files over 100 MB |
| Distribution | jpackage app image (portable folder) | No WiX for an installer; copy-and-run |
| Runtime | The full JDK 21 that runs Maven (`--runtime-image ${java.home}`) | FR-019 registers it in IntelliJ |

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Bundle in repo | Builds without the script | Repo +250 MB |
| 2. App folder | `Atlas.exe` with everything | ~750 MB folder; must stay at its path |

**Estimated effort:** small–medium.
