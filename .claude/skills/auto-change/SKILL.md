---
name: auto-change
description: Run one change end to end — /10x-new → /10x-plan → /10x-plan-review → /10x-implement (all phases) → /10x-impl-review → /10x-archive — answering every question with its recommended option. The only planned human stop is one batch of manual tests on the final code. Use only when the user invokes /auto-change.
argument-hint: "<change-id> [freeform intent]"
disable-model-invocation: true
allowed-tools:
  - Read
  - Glob
  - Grep
  - Write
  - Edit
  - Bash
  - PowerShell
  - Agent
  - Task
  - Skill
  - AskUserQuestion
  - TaskCreate
  - TaskUpdate
  - TaskList
  - TaskGet
---

# /auto-change — one change, new to archive, on autopilot

Orchestrates the existing 10x skills in sequence. Each stage loads the real skill with the `Skill` tool and follows it **in full**, with one override: the auto-answer policy below replaces the user's answers. This file does not restate those skills; when it is silent, the loaded skill wins.

Running `/auto-change` is the user's standing answer "pick the recommended option and keep going". Do not ask whether to continue between stages.

## Auto-answer policy

Whenever a loaded skill says to ask the user (`AskUserQuestion`, "wait for confirmation", "pause here"):

1. **An option is marked recommended** (`(Recommended)`, `⭐ Recommended`, `⭐`) → pick it without calling the question tool.
2. **No option is marked, but a fixed choice is listed below** → use it.
3. **Neither** → this is a real stop: ask the user (see "Hard stops").

Fixed choices where the skills mark nothing:

| Skill | Question | Auto-answer |
| --- | --- | --- |
| 10x-implement | Next phase decision | "Continue to Phase N+1 — delegate" |
| 10x-implement | Structural mismatch | **Hard stop**, ask |
| 10x-implement / impl-review | Manual verification gate | Defer to the manual-test batch (Stage 6) |
| 10x-impl-review | Proceed options after report | "Triage findings now" |
| 10x-impl-review | Finding with one fix | "Fix now"; for a finding whose fix is "accept/document", apply that documentation fix |
| 10x-impl-review | Plan complete — final review? | "Run full review" (this is Stage 5) |
| 10x-archive | Warnings prompt | "Continue archiving" **only** when every warning is about SHAs not yet on the remote (unpushed local commits) or deferred manual rows; anything else → hard stop |
| 10x-archive | SHA repointing offer | "Archive without repointing", unless the reference verified a real squash mapping → hard stop |
| any | Commit message approval | "Approve as proposed" |
| any | Unrelated dirty paths | "Continue — stage only the planned set" |

Every auto-picked answer that shapes the result (plan design choices, review fixes, skipped items) is appended to `context/changes/<change-id>/auto-decisions.md` as one line: `- <stage> · <question> → <chosen option> (<why recommended, one clause>)`. Commit it with the stage it belongs to. Routine answers (commit approval, continue) are not logged.

## Hard stops — ask the user even on autopilot

- A question with no recommended option and no fixed choice above.
- Structural mismatch during implementation, or a gate that fails a third time (10x-implement's two-attempt budget).
- Any outward or hard-to-reverse action: `git push`, opening a PR, deleting or overwriting files outside the change's own scope, changing system state (registry, services, databases, `%PROGRAMDATA%`).
- A manual test the user reports as failed when the fix is not obvious from their description.
- A hard refusal from a loaded skill (archived path, pre-existing staged changes, uncommitted files in the change folder).

When stopping, say in one line which stage you are in and what you need, then ask. After the answer, continue on autopilot.

## Stages

Before Stage 1, create one task per stage (TaskCreate) and keep them updated. Between stages print one status line, e.g. `▶ Stage 3/7: implementing phase 2 of 3`.

### Stage 1 — new change (`10x-new`)

Load `10x-new` with this skill's arguments. Skip its next-step suggestion. No change-id given but an intent is → derive a kebab-case id in the repo's style (e.g. `fr-016-screenshots-clean`) and say which one you picked. Nothing given → hard stop (ask for the intent).

### Stage 2 — plan (`10x-plan`)

Load `10x-plan` for the new change, treating the intent stored in `change.md` as the task. Its complexity/question-budget confirmation, interview questions and structure approval are answered by the policy (always the `⭐ Recommended` option). If the intent needs codebase exploration that `10x-plan`'s own research sub-agents cannot cover, run `10x-research` first and say so in one line.

### Stage 3 — plan review (`10x-plan-review`)

Load `10x-plan-review` on the new plan. Apply each finding's recommended fix to `plan.md` / `plan-brief.md`. Commit the plan and the review together before implementing (`chore(<change-id>): plan + plan review`).

### Stage 4 — implement all phases (`10x-implement`)

Load `10x-implement <change-id>` and run every phase consecutively, execution mode "delegate" (the recommended one). Gates, staging, deliberate-break check and the per-phase commit run exactly as the skill prescribes, including the two-attempt fix budget.

Manual verification rows are **deferred**, not skipped:

- Do not pause at the phase's manual gate. Commit the phase once its automated gates are green, leaving its manual rows `- [ ]`.
- Code-reading manual rows ("reviewer confirms … matches the plan") are covered by Stage 5's impl-review; flip them when Stage 5 finishes with no open finding against them.
- Runtime rows (run the app, click, check files on disk) go to the Stage 6 batch.
- Skip 10x-implement's "After all phases" stragglers prompt and its epilogue for now; Stage 6 runs the epilogue.

### Stage 5 — implementation review (`10x-impl-review`)

Load `10x-impl-review <change-id>` (full plan). Triage now, applying each finding's recommended fix (Fix A ⭐, or the single "Fix now"). For every fix that adds or changes a test, run the deliberate-break check the way 10x-implement does (break production code in the working tree only, confirm red, restore with `git checkout --` after staging). Run the full test suite, then commit fixes, report and `change.md` together: `fix(<change-id>): address impl-review findings`.

### Stage 6 — manual test batch (the one planned human stop)

Manual tests run **after** review fixes, so the user tests the code that will be archived, not an earlier version.

1. Prepare whatever the tests need that is safe and reversible (e.g. build, test data inside the project). Anything outside the repo or that changes system state → ask first.
2. Print every pending runtime manual row from `## Progress`, in order, as numbered steps with exact paths, inputs and expected results. Add the code-reading rows Stage 5 did not cover.
3. Ask once and wait. Plain text is fine; this is the only question the user expects.
4. Answers like "ok", "git", "działa" for all → flip all rows. Any failure → fix it, rerun the gates, commit as `fix(<change-id>): <what>`, then re-ask only the failed rows.
5. Write the closing commit's SHA onto the newly flipped rows (10x-implement's SHA write-back). Commit as `chore(<change-id>): close out plan (epilogue)`. Leave `change.md.status` at `impl_reviewed`; don't regress it to `implemented`.

**Test-only scaffolding** (e.g. bypassing a lock screen so the user can reach the feature) is allowed only as an **unstaged working-tree edit** marked `TEMP-<reason>`. Stage the real change first, so `git checkout -- <file>` restores exactly the staged version. Restore it before any commit and verify with `grep -rn "TEMP-" src` that nothing remains.

### Stage 7 — archive (`10x-archive`)

Load `10x-archive <change-id>` and follow it, with the archive warnings answered by the policy table. Never push.

## Closing

Print a short summary:

- the commits made, oldest first (`git log --oneline <first>^..HEAD`)
- the test count from the last full run
- the auto-decisions worth a second look: plan design choices and review fixes, at most 8 lines, pointing to `auto-decisions.md` in the archived folder
- `main` is N commits ahead of `origin/main`; pushing is the user's call
- the next likely change (from the PRD / roadmap, if one is obvious)

## Project notes (atlas)

- Maven: `JAVA_HOME="C:/Users/bartl/.jdks/ms-21.0.10" "/c/Program Files/JetBrains/IntelliJ IDEA Community Edition 2024.3.4.1/plugins/maven/lib/maven3/bin/mvn.cmd"` (`mvn` is not on PATH).
- Work on the current branch (`main`); the user chose no worktrees for single changes.
- Manual app tests start at the PIN lock screen. If the user can't get past it, the allowed scaffolding is `String first = "main"; // TEMP-NO-LOCK` in `App.start`, under the rule above.

## What this skill does NOT do

- Does not weaken any gate of the loaded skills: commit only on green, explicit-path staging, deliberate-break checks, no `--no-verify` or `--amend`.
- Does not push, open PRs, or create branches or worktrees.
- Does not write into `context/archive/` except through `10x-archive`'s own move.
