# Implementation Review — fr-011-build-verification

**Verdict:** matches the plan; one improvement made during review.

## Plan conformance

- `PROJECT_VERIFY` kind; technology rules shared by create and verify steps; `projectVerify(create)`; planner adds a verify after each create when asked; option checkbox remembered (`verify.builds`, default on), disabled while running; handler registered in `App` ✓
- `ProjectVerifyStep`: javac (JavaFX with `lib\*`), Gradle wrapper on Atlas's JVM over a temp copy with `--offline --no-daemon`, Vite to a temp `--outDir`, Node `createRequire` check incl. an in-memory sqlite3 database, Django `-B manage.py check`; temp folders removed; missing project / link / SDK / `.venv` errors ✓
- `AndroidSdk`: `ANDROID_HOME`, `ANDROID_SDK_ROOT`, newest Android Studio `android.sdk.path.xml`, `%LOCALAPPDATA%\Android\Sdk`, first with `platforms` ✓
- Deviation: the Windows classpath wildcard is built as a string (`<lib>\*`), since `Path.resolve("*")` is invalid on Windows.

## Findings

### F1 — "1 error" said nothing (improved)

javac and Gradle print the useful line first; the last line was "1 error" or Gradle's help link.

- **Fix:** the message is the first `File.java:N: error: …` line (path stripped to the file name), else the line after Gradle's "What went wrong:", else the last line.

## Verification

- `mvn test`: 339 tests, 0 failures
- Real run from the app folder runtime on this machine, all parts with both technologies: 19 steps OK (Android verify 39 s, Django create 12 s, others ≤ 1 s); file snapshot of the working folder before/after the verify steps identical ✓
- Deliberate breaks in real projects: console type error → "Kompilacja nie powiodła się (Main.java:1: error: incompatible types: String cannot be converted to int)"; Android missing layout → "Build Androida nie powiódł się (MainActivity.java:17: error: cannot find symbol)"; Django bad import → "… (ModuleNotFoundError: No module named 'nieistniejacy_modul')" ✓
