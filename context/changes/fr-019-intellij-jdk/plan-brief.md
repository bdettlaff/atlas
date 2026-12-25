# FR-019 IntelliJ JDK — Plan Brief

> Full plan: `context/changes/fr-019-intellij-jdk/plan.md`

## What & Why

The console and desktop templates need an IntelliJ SDK named `21`; without it IntelliJ shows "21 is invalid". The user wants Atlas to provide complete configuration with no manual steps on stations, with JDK 21 shipped together with Atlas.

## Starting Point

Templates reference SDK `21`; IntelliJ keeps SDKs per account in `jdk.table.xml`; Atlas runs on a full JDK 21 in development; no packaging yet.

## Desired End State

A new INF.04 step "Skonfiguruj JDK 21 w IntelliJ" (when console or desktop is selected) registers Atlas's JDK 21 as SDK `21` in every IntelliJ of the account; projects open and run with no setup. IntelliJ open, no IntelliJ config, or Atlas not on a full JDK 21 → BŁĄD with a clear instruction.

## Key Decisions Made

| Decision | Choice | Why (1 sentence) |
| --- | --- | --- |
| Who configures IntelliJ | Atlas, separate step (user) | Complete configuration without manual work |
| JDK source | Atlas's own runtime = full JDK 21 (user: ships with Atlas) | One JDK serves Atlas and students; installer bundles it |
| PRD guardrail | Exception for the SDK `21` entry | The only file touched outside configured folders |
| IntelliJ running | BŁĄD, nothing written | IntelliJ overwrites the file on exit |
| Existing `21` | Replaced; others untouched; one backup | Predictable result, recoverable original |

## Scope

**In scope:** `IntellijJdkStep`, `JdkTableXml`, step kind + planner + wiring, PRD amendments.

**Out of scope:** installer (must later use a full JDK 21 runtime image), template changes, other IDEs, JDK path setting.

## Phases at a Glance

| Phase | What it delivers | Key risk |
| --- | --- | --- |
| 1. Step logic (no UI) | Tested XML merge and step | Entry format IntelliJ rejects |
| 2. Planner, wiring and PRD | Step in the list and running | IntelliJ open during preparation |

**Prerequisites:** FR-017/FR-008 templates with SDK name `21`.
**Estimated effort:** ~1 session across 2 phases.

## Open Risks & Assumptions

- Installer size grows to ~300 MB (full JDK runtime).
- IntelliJ must have been started once on the exam account (config folder exists).
- Atlas must run on the same account as the students (its `%APPDATA%` is configured).

## Success Criteria (Summary)

- Java projects open in IntelliJ with SDK `21` resolved and run offline, with no manual step.
- Nothing but the `21` entry (and a backup) changes in IntelliJ's configuration.
