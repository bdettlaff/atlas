# Implementation Review — ui-main-view

**Verdict:** charges 1–5 addressed; two findings deferred with reasons.

## Charges → result

1. Literals → `atlas.css` tokens; scan on the four FXML files and controllers: 9 → 0 hits ✓
2. Primary action → `button.primary` on "Przygotuj" (filled accent, hover and focus from tokens) ✓
3. Status text → badges `status-pending|running|ok|error` via `MainController.setStatus`; reason line in `error-text` ✓
4. Layout → BorderPane: header, "Egzamin" and "Części" cards, steps card with `vgrow`, bottom bar; empty notices unmanaged (gap gone); 820×680, min 720×600 ✓
5. Focus/disabled → Modena driven by `-atlas-focus` / `-atlas-primary`; focus ring and disabled run state visible in the kitchen sink ✓

## 7-state matrix (kitchen-sink/)

| State | Evidence |
| --- | --- |
| default | `main-2-default-focus.png` |
| hover | N/A in a snapshot; `:hover` rule on `.button.primary`, Modena hover for the rest (token-driven) |
| focus-visible | `main-2-default-focus.png` (ring on "mobilna"), `main-4-finished.png` (INF.04 radio) |
| disabled | `main-3-running-disabled-error.png` (options and buttons during a run) |
| error | `main-3…`/`main-4…` (BŁĄD badge + reason line) |
| empty | `main-1-empty.png` (centred "Wybierz egzamin, aby zobaczyć kroki przygotowania.") |
| loading | `main-3…` ("w toku" badge, pending rows muted) |

Narrow width (720×600): `narrow-main-3-running.png` — everything fits, the list keeps ~4 rows and scrolls.

## Findings

### D1 — Dialogs keep Modena's look (deferred)

`Alert`s (confirmation, close-while-running, template problems) are separate windows and do not get the scene's stylesheet. They inherit nothing broken, only the old accent. Deferred: one-line fix per dialog (`getDialogPane().getStylesheets()`), better done once through a small dialog helper in a later change.

### D2 — Setup, lock and settings screens: tokens only (deferred, by plan)

They read the tokens (settings screenshot shows the new primary "Zapisz"), but their layout was not redesigned — out of scope for one view.

## Verification

- `mvn test`: 339 tests, 0 failures
- App folder rebuilt (`target\dist\Atlas`)
