---
change_id: fr-019-intellij-jdk
title: Register Atlas's bundled JDK 21 in IntelliJ as SDK "21" before INF.04 Java projects (FR-019)
status: archived
created: 2026-12-25
updated: 2026-12-27
archived_at: 2026-12-27T14:24:39Z
---

## Notes

Decyzje użytkownika 2026-12-25: aplikacja ma zapewniać pełną konfigurację, bez ręcznych kroków na stanowisku. JDK 21 dostarczany razem z Atlasem (Atlas działa na pełnym JDK 21 — w instalatorze jpackage jako runtime image), osobny krok „Skonfiguruj JDK 21 w IntelliJ” rejestruje to JDK jako SDK „21” w IntelliJ konta (szablony konsolowa/desktopowa używają project-jdk-name="21"). Wymaga wyjątku od reguły PRD „nic poza wskazanymi folderami”.
