---
bootstrapped_at: 2026-11-25T10:35:59Z
starter_id: custom
starter_name: JavaFX (Maven, javafx-archetype-fxml)
project_name: atlas
language_family: java
package_manager: maven
cwd_strategy: subdir-then-move
bootstrapper_confidence: best-effort
phase_3_status: ok
audit_command: "null"
---

## Hand-off

```yaml
starter_id: custom
custom_starter:
  name: JavaFX (Maven, javafx-archetype-fxml)
  docs_url: https://openjfx.io/openjfx-docs/
package_manager: maven
project_name: atlas
hints:
  language_family: java
  team_size: solo
  deployment_target: windows-installer-jpackage
  ci_provider: github-actions
  ci_default_flow: manual-promotion
  bootstrapper_confidence: best-effort
  path_taken: custom
  quality_override: false
  self_check_answers:
    typed: true
    from_official_starter: true
    conventions: true
    docs_current: true
    can_judge_agent: true
  has_auth: true
  has_payments: false
  has_realtime: false
  has_ai: false
  has_background_jobs: false
```

**Why this stack** (verbatim from hand-off):

Atlas is a Windows desktop tool built solo, with a short timeline, that resets exam workstations fully offline. The user chose Java with JavaFX and Maven. That keeps the existing Maven skeleton, and Atlas shares Java 21 and JavaFX 21 with the exam projects it generates, so the stations need one JDK and one offline JavaFX cache. JavaFX has no vetted registry card, so it was assessed directly. It is typed, popular within Java, and has versioned docs. Its conventions come from the official FXML archetype, but layering (preparation steps separate from the UI) must be documented in CLAUDE.md. Access control is a local PIN plus a master password, with no server. Delivery is a jpackage Windows installer with a bundled runtime, so it runs without a separate Java install. GitHub Actions runs JUnit 5 tests and builds the package, and releases are promoted manually because installation on stations is manual. Scaffolding is best-effort.

## Pre-scaffold verification

| Signal             | Value                                                        | Severity | Notes                                                        |
| ------------------ | ------------------------------------------------------------ | -------- | ------------------------------------------------------------ |
| npm package        | not run                                                      | —        | non-JS starter                                               |
| GitHub repo        | not run (docs_url)                                           | —        | custom_starter.docs_url (openjfx.io) is not a GitHub URL     |
| Maven archetype    | org.openjfx:javafx-archetype-fxml 0.0.6 published 2021-04-14 | stale    | latest version on Maven Central; extra check                 |
| Archetype repo     | openjfx/javafx-maven-archetypes last pushed 2023-08-20       | stale    | extra check via gh api                                       |
| JavaFX 21 line     | org.openjfx:javafx-controls 21.0.13                          | fresh    | newest 21.x GA in Maven Central metadata; used in scaffold   |

## Scaffold log

**Resolved invocation**: `JAVA_HOME=~/.jdks/openjdk-26.0.1 mvn -B archetype:generate -DarchetypeGroupId=org.openjfx -DarchetypeArtifactId=javafx-archetype-fxml -DarchetypeVersion=0.0.6 -DgroupId=pl.atlas -DartifactId=atlas -Dversion=1.0-SNAPSHOT -Djavafx-version=21.0.13 -DinteractiveMode=false -DoutputDirectory=.bootstrap-scaffold` (Maven 3.9.15 from `~/.m2/wrapper/dists`; no `java`/`mvn` on PATH)
**Strategy**: subdir-then-move (archetype output in `.bootstrap-scaffold/atlas/`, moved up from there)
**Exit code**: 0
**Files moved**: 6 — `src/main/java/module-info.java`, `src/main/java/pl/atlas/App.java`, `src/main/java/pl/atlas/PrimaryController.java`, `src/main/java/pl/atlas/SecondaryController.java`, `src/main/resources/pl/atlas/primary.fxml`, `src/main/resources/pl/atlas/secondary.fxml`
**Conflicts (.scaffold siblings)**: `pom.xml` → `pom.xml.scaffold`
**.gitignore handling**: absent in scaffold (cwd `.gitignore` untouched)
**.bootstrap-scaffold cleanup**: deleted

## Post-scaffold audit

**Tool**: skipped — no built-in audit tool for java
**Recommended external tool**: OWASP Dependency-Check (Maven plugin `org.owasp:dependency-check-maven`) or Snyk.

## Hints recorded but not acted on

| Hint                       | Value                        |
| -------------------------- | ---------------------------- |
| bootstrapper_confidence    | best-effort                  |
| quality_override           | false                        |
| path_taken                 | custom                       |
| self_check_answers         | typed, from_official_starter, conventions, docs_current, can_judge_agent: all true |
| team_size                  | solo                         |
| deployment_target          | windows-installer-jpackage   |
| ci_provider                | github-actions               |
| ci_default_flow            | manual-promotion             |
| has_auth                   | true                         |
| has_payments               | false                        |
| has_realtime               | false                        |
| has_ai                     | false                        |
| has_background_jobs        | false                        |

## Next steps

Next: a future skill will set up agent context (CLAUDE.md, AGENTS.md). For now, your project is scaffolded and verified — happy hacking.

Useful manual steps in the meantime:
- `git init` (if you have not already) to start your own repo history.
- Review any `.scaffold` siblings the conflict policy created and decide which version of each file to keep.
- Address audit findings per your project's risk tolerance — the full breakdown is in this log.

Run-specific follow-ups:
- `pom.xml` is still the old IntelliJ skeleton (Java 26, no JavaFX). The JavaFX build lives in `pom.xml.scaffold`, which targets Java 11 (`maven.compiler.source/target` and `<release>11</release>`) and needs updating to 21.
- The old `src/main/java/org/example/Main.java` sits alongside the new `pl.atlas` package.
- Only JDK 26.0.1 is installed locally (`~/.jdks`); install JDK 21 for jpackage with a Java 21 runtime.
