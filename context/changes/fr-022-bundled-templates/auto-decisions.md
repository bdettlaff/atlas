# Auto decisions — fr-022-bundled-templates

- plan · When to install → every start, only missing or file-less templates (covers first run, never overwrites teacher's changes)
- plan · Content → konsolowa, desktopowa/javafx, desktopowa/swing; other required subfolders created empty
- plan · JavaFX jars → maven-dependency-plugin copy at build (no binaries in git)
- plan · Safety → new PathValidator.validateTemplatesLocation (field + overlap rules), link refusal, .atlas-nowy copy-then-move
- plan · Feedback → stderr only
- plan-review · F1 .gitignore hides *.iml/.idea files → nested .gitignore re-includes them + criterion 1.2 (applied)
