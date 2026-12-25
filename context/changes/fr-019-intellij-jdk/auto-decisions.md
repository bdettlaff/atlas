# Auto decisions — fr-019-intellij-jdk

- setup · Who configures IntelliJ's JDK → user chose: Atlas, as a separate step (PRD guardrail exception)
- setup · Where JDK 21 comes from → user chose: shipped with Atlas; design: Atlas runs on a full JDK 21 (installer: jpackage --runtime-image <full JDK 21>), the step registers java.home
- plan · Complexity → MEDIUM (new step kind, IntelliJ config format, process check, planner + PRD change)
- plan · When the step runs → INF.04 when the console or desktop part is selected, right before the project steps
- plan · IntelliJ open → BŁĄD "zamknij IntelliJ", nothing written (IntelliJ overwrites jdk.table.xml on exit)
- plan · Which IntelliJ → every %APPDATA%\JetBrains\IdeaIC* / IntelliJIdea* config folder; none → BŁĄD (start IntelliJ once on this account)
- plan · Existing SDK "21" → replaced by Atlas's entry; other SDKs untouched; one backup jdk.table.xml.atlas-kopia before the first change; unchanged entry → no write
- plan · Phases → 1. step logic + tests, 2. planner, wiring, PRD
