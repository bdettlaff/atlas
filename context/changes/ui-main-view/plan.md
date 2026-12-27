# UI Main View Implementation Plan

## Overview

Give Atlas one look from one place: a stylesheet `atlas.css` with role-named colour tokens and a few shared style classes, loaded once for the whole scene; then rebuild the main preparation screen on it (cards, primary action, status badges, steps list that gets the space) and design its states.

## Current State Analysis

See `research.md` → Charges 1–5. No stylesheet, Modena defaults, 9 inline literals, fixed 640×480 window.

## Desired End State

- `atlas.css` is the only place with colour values; FXML and controllers use classes, the scan finds 0 literals in the four screens.
- Main screen: header, "Egzamin" card, "Części INF.04" card (visible for INF.04), steps card that grows with the window, bottom bar with the summary and a primary "Przygotuj"; status badges coloured by role; window 820×680 by default, resizable with a minimum.

## What We're NOT Doing

- No layout work on setup, lock and settings screens (only literals → classes; they inherit the tokens).
- No dark mode, no icons/fonts shipped, no new dependency.

## Phase 1: Tokens and shared classes

**Files**: `src/main/resources/pl/atlas/atlas.css` (new), `App.java`, all four FXML files, `MainController.java`

**Contract**: `.root` defines `-atlas-primary`, `-atlas-primary-hover`, `-atlas-primary-text`, `-atlas-background`, `-atlas-surface`, `-atlas-border`, `-atlas-text`, `-atlas-muted`, `-atlas-success`, `-atlas-success-bg`, `-atlas-danger`, `-atlas-danger-bg`, `-atlas-info`, `-atlas-info-bg`, `-atlas-focus`, radius/spacing via sizes in classes; drives Modena (`-fx-base`, `-fx-background`, `-fx-accent`, `-fx-focus-color`, `-fx-faint-focus-color`, `-fx-default-button`) from them; font Segoe UI 13 px. Classes: `.title`, `.subtitle`, `.card`, `.card-title`, `.muted`, `.error-text`, `.button.primary`, `.status` + `.status-pending|running|ok|error`. `App` adds the sheet to the scene; inline `style=` and `setStyle` literals replaced by classes. Values deposited in `tokens.md` in this change folder.

## Phase 2: Main screen layout

**Files**: `main.fxml`, `MainController.java`, `App.java`

**Contract**: header (title + muted subtitle); cards "Egzamin", "Części egzaminu INF.04" (parts in a wrapping `FlowPane`, technology rows, verify option), "Kroki przygotowania" (`VBox.vgrow`, scroll list, rows with number, name, status badge, reason line); bottom bar: summary (left), "Ustawienia" and primary "Przygotuj" (right). Empty message/settings labels unmanaged. Scene 820×680, stage min 720×600.

## Phase 3: States

**Files**: `MainController.java`, `atlas.css`, kitchen-sink harness (change folder)

**Contract**: status badge classes switched in one helper; rows: pending muted, running info, OK success, BŁĄD danger + reason line with `.error-text`.

### Success Criteria (7-state matrix on the main screen):

| State | Shown by |
| --- | --- |
| default | INF.04 selected, plan listed |
| hover | `:hover` rules on `.button`, `.button.primary`, check/radio (token-driven); not capturable in a snapshot — N/A in the image, rule reviewed |
| focus-visible | focused control shows `-atlas-focus` ring |
| disabled | during a run: options and buttons disabled, technology rows disabled when their part is off |
| error | a failed step: red badge + reason line; invalid settings banner |
| empty | no exam selected: "Wybierz egzamin…" message, no empty list frame |
| loading | a running step: "w toku" info badge; pending rows muted |

#### Automated Verification:

- `mvn -q test` passes
- Hardcoded-value scan on the four FXML files and controllers: 0 hits
- Kitchen sink rendered (desktop 820×680 and narrow 720×600): idle, empty, running (ok/error/running/pending), finished

#### Manual Verification:

- Atlas.exe: the main screen looks as in the kitchen sink; a real preparation shows coloured statuses; window resizes

## Progress

> Convention: `- [ ]` pending, `- [x]` done. Append ` — <commit sha>` when a step lands. Do not rename step titles. See `references/progress-format.md`.

### Phase 1: Tokens and shared classes

- [x] 1.1 Tests pass, scan 0 hits — 218b1e9

### Phase 2: Main screen layout

- [x] 2.1 Layout rendered at both sizes — 218b1e9

### Phase 3: States

- [x] 3.1 Kitchen sink shows all seven states — 218b1e9
- [x] 3.2 Manual check in Atlas.exe — manual OK
