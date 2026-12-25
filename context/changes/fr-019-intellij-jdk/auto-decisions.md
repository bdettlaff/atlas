# Auto decisions — fr-019-intellij-jdk

- setup · Who configures IntelliJ's JDK → user chose: Atlas, as a separate step (PRD guardrail exception)
- setup · Where JDK 21 comes from → user chose: shipped with Atlas; design: Atlas runs on a full JDK 21 (installer: jpackage --runtime-image <full JDK 21>), the step registers java.home
- plan · Complexity → MEDIUM (new step kind, IntelliJ config format, process check, planner + PRD change)
- plan · When the step runs → INF.04 when the console or desktop part is selected, right before the project steps
- plan · IntelliJ open → BŁĄD "zamknij IntelliJ", nothing written (IntelliJ overwrites jdk.table.xml on exit)
- plan · Which IntelliJ → every %APPDATA%\JetBrains\IdeaIC* / IntelliJIdea* config folder; none → BŁĄD (start IntelliJ once on this account)
- plan · Existing SDK "21" → replaced by Atlas's entry; other SDKs untouched; one backup jdk.table.xml.atlas-kopia before the first change; unchanged entry → no write
- plan · Phases → 1. step logic + tests, 2. planner, wiring, PRD
- impl-review · W1 text-based no-rewrite → Fix now: semantic isCurrent check (IntelliJ-formatted test)
- impl-review · W2 process check limits → documented in Javadoc
- impl-review · W3 folders without options → only folders with options; never create it
- impl-review · O1 version string → "<IMPLEMENTOR> OpenJDK <version>"
- impl-review · O2 BOM / O3 installer runtime → accepted (safe failure; recorded in PRD)
