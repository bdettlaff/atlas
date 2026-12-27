# Tokens — ui-main-view

Source: chosen for this change (no prior design system; Modena defaults before). Calm light UI, one blue accent, status colours by role. Live in `src/main/resources/pl/atlas/atlas.css` (`.root`).

```css
-atlas-primary: #1f5fae;
-atlas-primary-hover: #184c8c;
-atlas-primary-text: #ffffff;
-atlas-background: #f3f5f8;
-atlas-surface: #ffffff;
-atlas-border: #dbe1e9;
-atlas-text: #1f2933;
-atlas-muted: #5f6b7a;
-atlas-neutral-bg: #eceff3;
-atlas-success: #1e7b45;
-atlas-success-bg: #e2f3e8;
-atlas-danger: #b42318;
-atlas-danger-bg: #fdecea;
-atlas-info: #1f5fae;
-atlas-info-bg: #e5edf8;
-atlas-focus: #2f80ed;
-atlas-focus-faint: #2f80ed33;
```

Kitchen sink: `kitchen-sink/Shots.java` renders the real screens to PNG (read-only; the preparation run uses fake step handlers). Compile it with `javac` against the JavaFX win jars + `target/classes` on the module path (`--add-modules pl.atlas,javafx.controls,javafx.fxml`, `--add-exports` for `pl.atlas.settings|security|preparation`), run with `--add-opens pl.atlas/pl.atlas=ALL-UNNAMED` and `Shots <outDir> [width height]`.
