---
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
---

## Why this stack

Atlas is a Windows desktop tool built solo, with a short timeline, that resets exam workstations fully offline. The user chose Java with JavaFX and Maven. That keeps the existing Maven skeleton, and Atlas shares Java 21 and JavaFX 21 with the exam projects it generates, so the stations need one JDK and one offline JavaFX cache. JavaFX has no vetted registry card, so it was assessed directly. It is typed, popular within Java, and has versioned docs. Its conventions come from the official FXML archetype, but layering (preparation steps separate from the UI) must be documented in CLAUDE.md. Access control is a local PIN plus a master password, with no server. Delivery is a jpackage Windows installer with a bundled runtime, so it runs without a separate Java install. GitHub Actions runs JUnit 5 tests and builds the package, and releases are promoted manually because installation on stations is manual. Scaffolding is best-effort.
