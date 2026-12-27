# FR-010 React Project Implementation Plan

## Overview

"Utwórz projekt — część webowa" creates `<working>\<web name>` as an exact copy of `<templates>\webowa`: a Vite + React 19 project with its `node_modules` installed, so `npm run dev` and `npm run build` work with no internet. The template is prepared now on this machine with `create-vite` and exact (frozen) versions.

## Current State Analysis

- `ProjectCreateStep.run` copies the console template and the chosen desktop variant; MOBILE and WEB throw "Tworzenie projektu dla części … nie jest jeszcze zaimplementowane" (`src/main/java/pl/atlas/steps/ProjectCreateStep.java`, `switch (part)`).
- `copyTemplate(part, template, label, paths)` is part-generic: existence/empty checks, name and overlap checks, `.atlas-nowy` copy-then-move, links inside the template skipped (`SafeFiles.copyTree`).
- `ProjectDeleteStep` already handles every part; `PreparationPlanner` already plans delete+create for WEB (no IntelliJ step for web).
- `ProjectCreateStepTest.otherPartsAreNotImplementedAndNothingCreated` asserts MOBILE and WEB are not implemented.
- `C:\AtlasSzablony\webowa` exists and is empty (created by FR-022's installer); Node v22.22.2 / npm 10.9.7 here; `create-vite` 9.4.2 scaffolds React 19.3 + Vite 8.4 non-interactively (`--template react --no-interactive`); Vite 8 needs Node `^20.19.0 || >=22.12.0`.
- PRD: FR-010 (`context/foundation/prd.md:89`); Non-Goal "Node … musi już być na stanowisku" (`:133`); open question 4 about freezing versions (`:141`).

## Desired End State

- INF.04 web part: delete and create both OK; `Desktop\web` is an exact copy of the template (including `node_modules`); with no internet `npm run dev` serves the React page and `npm run build` succeeds.
- Empty or missing `webowa` template → BŁĄD "Szablon części webowa jest pusty/nie istnieje (…)", nothing created.
- Template `C:\AtlasSzablony\webowa`: create-vite `react` (JavaScript) template, exact versions in `package.json`, `package-lock.json`, installed `node_modules`.

## What We're NOT Doing

- No renaming inside the project (`package.json` name stays) — same rule as console/desktop.
- No bundling of the web template into Atlas (thousands of files in `node_modules`; separate decision).
- No running `npm` from Atlas; no FR-011 build verification; no mobile part.

## Phase 1: Web part

### Changes Required:

#### 1. Create step

**File**: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`

**Intent**: Generate the web project like the console one.

**Contract**: WEB → `copyTemplate(part, <templates>\webowa, "webowa", paths)`; only MOBILE stays "nie jest jeszcze zaimplementowane"; class Javadoc mentions FR-010.

#### 2. Tests

**File**: `src/test/java/pl/atlas/steps/ProjectCreateStepTest.java`

**Contract**: web project is an exact copy of `webowa` (nested `node_modules` files and bytes, `package.json`); custom web name used; empty `webowa` → "Szablon części webowa jest pusty (…)", nothing created; the not-implemented test covers only MOBILE.

#### 3. Template (outside the repo, this machine)

**Folder**: `C:\AtlasSzablony\webowa`

**Contract**: `npm create vite@9.4.2 web -- --template react --no-interactive`, `npm install`, dependency ranges replaced by the installed exact versions, `npm install` again to sync the lock; contents moved into `webowa`; a throw-away copy passes `npm run build` (then deleted).

#### 4. PRD

**File**: `context/foundation/prd.md`

**Contract**: FR-010 note: template = create-vite `react`, React 19.3 + Vite 8.4, exact versions; requires Node ≥ 20.19 on the station.

### Success Criteria:

#### Automated Verification:

- All unit tests pass: `mvn -q test`
- Template builds: `npm run build` in a copy of `C:\AtlasSzablony\webowa`

#### Manual Verification:

- INF.04 web part: delete and create OK; with internet off, `npm run dev` in `Desktop\web` shows the React page and `npm run build` succeeds

## References

- PRD FR-010; archived FR-017/FR-008 plans (copy pattern)
- Code: `src/main/java/pl/atlas/steps/ProjectCreateStep.java`, `src/test/java/pl/atlas/steps/ProjectCreateStepTest.java`

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Web part

#### Automated

- [x] 1.1 All unit tests pass: `mvn -q test` — 6734080
- [x] 1.2 Template builds — 390852f

#### Manual

- [x] 1.3 Web part: delete and create OK; Desktop\web runs and builds offline — 6734080
