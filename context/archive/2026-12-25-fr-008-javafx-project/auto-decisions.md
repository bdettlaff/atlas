# Auto decisions — fr-008-javafx-project

- setup · Desktop template form → user chose: copy as-is (folder name only); template self-contained, no internet or .m2 on stations
- setup · Where JavaFX comes from → JavaFX 21.0.13 win jars (natives included) bundled in <template>\lib, from the local Maven cache; javac-checked offline
- plan · Complexity → LOW: enable DESKTOP on the existing console copy path of ProjectCreateStep
- plan · Phases → one phase (code + tests); wiring already exists (PROJECT_CREATE registered in FR-017)
