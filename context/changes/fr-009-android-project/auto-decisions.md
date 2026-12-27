# Auto decisions — fr-009-android-project

- plan · Language/UI → Java + XML views (user: students write Java; CKE forbids Compose)
- plan · Target → API 36 (user: Android 16 Baklava), minSdk 24 (wizard default)
- plan · Toolchain → AGP 8.12.3 + Gradle 8.13 (present in this Android Studio's cache)
- plan · Renaming → none, copy as-is (consistent with other parts)
- plan · local.properties → omitted (Android Studio writes it with the station's SDK)
- plan · Delivery → bundled template (FR-022 pattern); Gradle cache stays a one-time manual online build per account (PRD)
- plan-review · SOUND, no findings
