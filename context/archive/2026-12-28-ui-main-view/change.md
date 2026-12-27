---
change_id: ui-main-view
title: Atlas look — design tokens (atlas.css) and the main preparation screen
status: archived
created: 2026-12-28
updated: 2026-12-28
archived_at: 2026-12-27T23:32:17Z
---

## Notes

Użytkownik (2026-12-28): „Czy możemy poprawić jakoś wygląd tej aplikacji?” (autopilot, opcje rekomendowane).

- **View:** the main preparation screen (`main.fxml` + `MainController`) — the screen the teacher uses at every station.
- **Token source:** new `src/main/resources/pl/atlas/atlas.css` — JavaFX looked-up colours on `.root` (`-atlas-*`, role names) plus the Modena colours they drive; shared look as style classes in the same file.
- **Contract variant:** *no design system* → introducing the contract is the change. (1) No new dependency: plain JavaFX CSS. (2) Scoped to one token block and the classes this view uses (title, card, primary button, status badge, error text, muted). (3) Nothing existing to lose to: the app uses Modena defaults and inline `style=` literals.
- The other three screens only swap their inline literals for the same classes (no layout work); they get their own change if wanted.
