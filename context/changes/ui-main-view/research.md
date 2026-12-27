# Research — ui-main-view

## Pre-audit

- **Value source:** none. No stylesheet in the app (`find src -name "*.css"` → only the bundled web template's own CSS). Modena defaults everywhere.
- **Shared components:** none; every screen builds plain `Label`/`Button`s.
- **Agent rules:** `CLAUDE.md` holds only the 10x lesson text — no UI instructions (nothing inviting one-off values, nothing pointing anywhere either).
- **Hardcoded-value scan** (`#hex|rgb|style="` on FXML, `setStyle|#hex` on controllers): 9 hits — `lock.fxml:11`, `main.fxml:18`, `main.fxml:55`, `settings.fxml:15,37,64,66`, `setup.fxml:11,22`, `MainController.java:236`. Main view: 3.
- **Screenshots (640×480, before):** `scratchpad/shots/before/{main,main-empty,settings,lock,setup}.png`, rendered by a harness that loads the real FXML and controllers (read-only).

## Charges

1. **Missing tokens — error red and title size are literals.** `main.fxml:55` (`-fx-text-fill: #b00020`), `MainController.java:236` (same literal in code), `main.fxml:18` (`-fx-font-size: 18px`), repeated in all four screens. *Effect:* every screen invents its own red and heading; changing the look means hunting literals, and the next screen will copy them.
2. **Missing shared component — the main action looks like any other button.** `main.fxml:69-70`: "Przygotuj" (deletes the previous student's work and rebuilds the station) is styled exactly like "Ustawienia". *Effect:* the teacher's one important action does not stand out, and nothing marks it as the primary action.
3. **Missing shared component — step status is plain text.** `MainController.java:228-236`, `showStatus` (`:350`): "oczekuje / w toku / OK / BŁĄD" are uncoloured words at the row's end. *Effect:* after a run of 15–20 steps the teacher must read every row to find the one that failed; nothing shows which step is running now.
4. **Accidental architecture — layout grown feature by feature.** `main.fxml:26-57` + `App.java:69` (scene 640×480): the exam, parts, three technology rows and the verify option were appended one by one into a single column; two always-managed empty labels (`settingsLabel`, `messageLabel`) leave a ~70 px gap; the steps list — what the teacher watches during a run — is squeezed to ~6 visible rows at the bottom of a fixed 640×480 window. *Effect:* a run of 19 steps must be scrolled to follow, while the top of the window is empty space.
5. **Focus and disabled states never designed.** Modena's default blue focus ring and faded disabled look are all there is (`main.fxml` whole file). *Effect:* acceptable today, but with a new accent colour they would clash — they must follow the tokens (`-fx-focus-color`, `-fx-accent`).

Deferred: none.
