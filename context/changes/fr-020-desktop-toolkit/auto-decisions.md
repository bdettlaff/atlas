# Auto decisions — fr-020-desktop-toolkit

- plan · Complexity → LOW, 4 questions (one enum, one step field, small UI change, one template)
- plan · Where to choose → main screen radios JavaFX/Swing, default JavaFX, not persisted (choice is per candidate, right before preparing)
- plan · Template layout → `desktopowa\javafx` + `desktopowa\swing` (required template subfolders stay unchanged)
- plan · Swing template → IntelliJ project without libraries, SDK "21", run config Main (same shape as console template)
- plan · Step label → "Utwórz projekt — część desktopowa (<toolkit>)", id unchanged (visible choice, stable ids)
- plan · Phases → 2: model + create step (tests), then UI + templates + PRD
