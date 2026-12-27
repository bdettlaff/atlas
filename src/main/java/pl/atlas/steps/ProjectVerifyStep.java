package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import pl.atlas.preparation.BackendFramework;
import pl.atlas.preparation.DesktopToolkit;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.StationPaths;

/**
 * Proves that a created INF.04 project builds on this station with no internet (FR-011), with the station's own tools
 * and without adding anything to the project: the Java projects are compiled by Atlas's JDK ({@code javac}, which is
 * always there because Atlas runs on a full JDK 21) into a temporary folder, the JavaFX one against its {@code lib}
 * jars; the Android project is copied to a short temporary folder (AAPT2 fails under long paths) and built there by
 * its Gradle wrapper on Atlas's JVM with {@code --offline --no-daemon}, with {@code local.properties} pointing at the
 * SDK {@link AndroidSdk} finds; the web frontend is built by Vite into a temporary folder; the Node.js backend loads
 * Express, Underscore.js and sqlite3 (opening an in-memory database, which checks the native binary on this Node);
 * the Django backend runs {@code manage.py check} on its {@code .venv} without writing bytecode. Temporary folders are
 * deleted afterwards (best effort). A failed build fails the step with the tool's last output line.
 */
public final class ProjectVerifyStep implements StepHandler {

    private static final Duration JAVA_TIMEOUT = Duration.ofMinutes(3);
    private static final Duration GRADLE_TIMEOUT = Duration.ofMinutes(15);
    private static final Duration WEB_TIMEOUT = Duration.ofMinutes(3);
    private static final String NODE_CHECK = "const r = require('module').createRequire(process.argv[1]);"
            + " r('express'); r('underscore');"
            + " const db = new (r('sqlite3').Database)(':memory:', e => { if (e) { throw e; } db.close(); });";

    private final CommandRunner runner;
    private final Path javaHome;
    private final Supplier<Optional<Path>> androidSdk;

    public ProjectVerifyStep() {
        this(new ProcessCommandRunner(), Path.of(System.getProperty("java.home")),
                () -> AndroidSdk.fromEnvironment().find());
    }

    ProjectVerifyStep(CommandRunner runner, Path javaHome, Supplier<Optional<Path>> androidSdk) {
        this.runner = Objects.requireNonNull(runner, "runner");
        this.javaHome = Objects.requireNonNull(javaHome, "javaHome");
        this.androidSdk = Objects.requireNonNull(androidSdk, "androidSdk");
    }

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(paths, "paths");
        Inf04Part part = step.part().orElseThrow(() -> new IllegalArgumentException(
                "Krok " + step.kind() + " wymaga części"));
        Path project = projectFolder(step, part, paths);
        switch (part) {
            case CONSOLE -> compileJava(project, false);
            case DESKTOP -> compileJava(project, step.toolkit().orElseThrow() == DesktopToolkit.JAVAFX);
            case MOBILE -> buildAndroid(project);
            case WEB -> buildWeb(project);
            case WEB_BACKEND -> {
                if (step.backend().orElseThrow() == BackendFramework.DJANGO) {
                    checkDjango(project);
                } else {
                    checkNode(project);
                }
            }
        }
    }

    /** The real folder the step's create step made; a missing folder or a link is an error. */
    private static Path projectFolder(PreparationStep step, Inf04Part part, StationPaths paths) throws IOException {
        String name = paths.names().forPart(part);
        if (!ProjectNames.isValidName(name)) {
            throw new IOException("Nieprawidłowa nazwa projektu „" + name + "”");
        }
        if (step.variantFolder()) {
            name = ProjectNames.variantFolder(name, step.technologyFolder().orElseThrow());
        }
        Path folder = paths.working().resolve(name);
        if (!Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Brak projektu „" + name + "” do sprawdzenia (" + folder + ")");
        }
        String projectName = name;
        return SafeFiles.realDirectoryUnlessLink(folder).orElseThrow(() -> new IOException(
                "Projekt „" + projectName + "” jest dowiązaniem — nie sprawdzono"));
    }

    private void compileJava(Path project, boolean javafx) throws IOException {
        List<String> sources;
        try (Stream<Path> walk = Files.walk(project.resolve("src"))) {
            sources = walk.filter(p -> p.toString().endsWith(".java") && Files.isRegularFile(p))
                    .map(Path::toString).sorted().toList();
        } catch (IOException e) {
            throw new IOException("Nie można odczytać źródeł projektu (" + reasonOf(e) + ")", e);
        }
        if (sources.isEmpty()) {
            throw new IOException("Projekt nie ma plików .java w folderze src");
        }
        Path out = Files.createTempDirectory("atlas-build");
        try {
            List<String> command = new ArrayList<>(List.of(tool("javac"), "-encoding", "UTF-8", "-d", out.toString()));
            if (javafx) {
                command.addAll(List.of("-cp", project.resolve("lib") + "\\*"));
            }
            command.addAll(sources);
            expectSuccess(command, JAVA_TIMEOUT, "Kompilacja nie powiodła się");
        } finally {
            deleteQuietly(out);
        }
    }

    private void buildAndroid(Path project) throws IOException {
        Path sdk = androidSdk.get().orElseThrow(() -> new IOException(
                "Nie znaleziono Android SDK (ANDROID_HOME ani ustawień Android Studio) — nie sprawdzono buildu"));
        Path copy = Files.createTempDirectory("atlas-and");
        try {
            Path build = copy.resolve("p");
            SafeFiles.copyTree(project, build);
            // Gradle reads local.properties as a properties file; forward slashes need no escaping
            Files.writeString(build.resolve("local.properties"),
                    "sdk.dir=" + sdk.toString().replace('\\', '/').replace(":", "\\:") + System.lineSeparator());
            Path wrapper = build.resolve("gradle").resolve("wrapper").resolve("gradle-wrapper.jar");
            expectSuccess(List.of(tool("java"), "-cp", wrapper.toString(), "org.gradle.wrapper.GradleWrapperMain",
                    "-p", build.toString(), "--offline", "--no-daemon", "--quiet", "assembleDebug"),
                    GRADLE_TIMEOUT, "Build Androida nie powiódł się");
        } finally {
            deleteQuietly(copy);
        }
    }

    private void buildWeb(Path project) throws IOException {
        Path out = Files.createTempDirectory("atlas-web");
        try {
            Path vite = project.resolve("node_modules").resolve("vite").resolve("bin").resolve("vite.js");
            expectSuccess(List.of("node", vite.toString(), "build", project.toString(), "--outDir", out.toString(),
                    "--emptyOutDir", "--logLevel", "error"), WEB_TIMEOUT, "Build projektu webowego nie powiódł się");
        } finally {
            deleteQuietly(out);
        }
    }

    private void checkNode(Path project) throws IOException {
        expectSuccess(List.of("node", "-e", NODE_CHECK, project.resolve("index.js").toString()), WEB_TIMEOUT,
                "Biblioteki backendu Node.js nie działają");
    }

    private void checkDjango(Path project) throws IOException {
        Path python = project.resolve(".venv").resolve("Scripts").resolve("python.exe");
        if (!Files.isRegularFile(python)) {
            throw new IOException("Projekt Django nie ma środowiska .venv (" + python + ")");
        }
        expectSuccess(List.of(python.toString(), "-B", project.resolve("manage.py").toString(), "check"),
                WEB_TIMEOUT, "Sprawdzenie projektu Django nie powiodło się");
    }

    private String tool(String name) {
        return javaHome.resolve("bin").resolve(name + ".exe").toString();
    }

    private void expectSuccess(List<String> command, Duration timeout, String failure) throws IOException {
        CommandResult result;
        try {
            result = runner.run(command, "", timeout);
        } catch (IOException e) {
            throw new IOException(failure + " (" + reasonOf(e) + ")", e);
        }
        if (result.exitCode() != 0) {
            throw new IOException(failure + " (" + lastLine(result) + ")");
        }
    }

    /**
     * The first compiler error ({@code File.java:3: error: …}), else Gradle's reason after "What went wrong:", else the
     * last non-blank line printed, preferring stderr.
     */
    private static String lastLine(CommandResult result) {
        for (String output : List.of(result.stderr(), result.stdout())) {
            Optional<String> compilerError = output.lines().map(String::strip)
                    .filter(line -> line.contains(".java:") && line.contains(": error:")).findFirst();
            if (compilerError.isPresent()) {
                String line = compilerError.get();
                // Keep the file name, not the temporary or project path in front of it
                int slash = Math.max(line.lastIndexOf('\\', line.indexOf(".java:")),
                        line.lastIndexOf('/', line.indexOf(".java:")));
                return line.substring(slash + 1);
            }
        }
        for (String output : List.of(result.stderr(), result.stdout())) {
            List<String> all = output.lines().map(String::strip).toList();
            int marker = all.indexOf("* What went wrong:");
            if (marker >= 0) {
                Optional<String> reason = all.stream().skip(marker + 1L).filter(line -> !line.isBlank()).findFirst();
                if (reason.isPresent()) {
                    return reason.get();
                }
            }
        }
        for (String output : List.of(result.stderr(), result.stdout())) {
            List<String> lines = output.lines().filter(line -> !line.isBlank()).toList();
            if (!lines.isEmpty()) {
                return lines.get(lines.size() - 1).strip();
            }
        }
        return "kod wyjścia " + result.exitCode();
    }

    private static void deleteQuietly(Path folder) {
        try {
            SafeFiles.deleteTree(folder);
        } catch (IOException e) {
            System.err.println("Nie udało się usunąć folderu tymczasowego " + folder + ": " + e.getMessage());
        }
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
