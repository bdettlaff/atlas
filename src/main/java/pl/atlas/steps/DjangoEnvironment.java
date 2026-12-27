package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Prepares {@code <project>\.venv} of a Django project with no internet (FR-025): a virtual environment made by the
 * station's Python ({@code py -3}, or {@code python} when the launcher cannot start) and Django installed into it by
 * pip from the wheels Atlas ships in {@code <templates>\python-offline\wheels} ({@code --no-index}). A virtual
 * environment holds absolute paths, so it is made in the project's final place, never copied.
 */
final class DjangoEnvironment {

    /** Folder of the bundled wheels, relative to the templates folder. */
    static final String WHEELS = "python-offline/wheels";

    private static final Duration VENV_TIMEOUT = Duration.ofMinutes(3);
    private static final Duration PIP_TIMEOUT = Duration.ofMinutes(5);

    private final CommandRunner runner;

    DjangoEnvironment(CommandRunner runner) {
        this.runner = Objects.requireNonNull(runner, "runner");
    }

    /** Makes {@code project\.venv} and installs Django from {@code wheels}; a failure says why, in Polish. */
    void create(Path project, Path wheels) throws IOException {
        if (!hasWheels(wheels)) {
            throw new IOException("Brak paczek Django (" + wheels + ") — środowisko .venv nie zostało utworzone");
        }
        Path venv = project.resolve(".venv");
        CommandResult created = createVenv(venv);
        if (created.exitCode() != 0) {
            throw new IOException("Nie udało się utworzyć środowiska .venv (" + lastLine(created) + ")");
        }
        Path python = venv.resolve("Scripts").resolve("python.exe");
        CommandResult installed;
        try {
            installed = runner.run(List.of(python.toString(), "-m", "pip", "install", "--no-index", "--find-links",
                    wheels.toString(), "--disable-pip-version-check", "--no-cache-dir", "django"), "", PIP_TIMEOUT);
        } catch (IOException e) {
            throw new IOException("Nie udało się zainstalować Django w .venv (" + reasonOf(e) + ")", e);
        }
        if (installed.exitCode() != 0) {
            throw new IOException("Nie udało się zainstalować Django w .venv (" + lastLine(installed)
                    + ") (Django 5.2 wymaga Pythona 3.10 lub nowszego)");
        }
    }

    /** {@code py -3 -m venv}, or {@code python -m venv} when the launcher is missing. */
    private CommandResult createVenv(Path venv) throws IOException {
        List<IOException> failures = new ArrayList<>();
        for (List<String> python : List.of(List.of("py", "-3"), List.of("python"))) {
            List<String> command = new ArrayList<>(python);
            command.addAll(List.of("-m", "venv", venv.toString()));
            try {
                return runner.run(command, "", VENV_TIMEOUT);
            } catch (IOException e) {
                failures.add(e);
            }
        }
        IOException error = new IOException(
                "Nie znaleziono Pythona (py ani python) — zainstaluj Pythona 3.10 lub nowszego na stanowisku");
        failures.forEach(error::addSuppressed);
        throw error;
    }

    private static boolean hasWheels(Path wheels) throws IOException {
        if (!Files.isDirectory(wheels)) {
            return false;
        }
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(wheels, "*.whl")) {
            return entries.iterator().hasNext();
        }
    }

    /** The last non-blank line the command printed, preferring stderr. */
    private static String lastLine(CommandResult result) {
        for (String output : List.of(result.stderr(), result.stdout())) {
            List<String> lines = output.lines().filter(line -> !line.isBlank()).toList();
            if (!lines.isEmpty()) {
                return lines.get(lines.size() - 1).strip();
            }
        }
        return "kod wyjścia " + result.exitCode();
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
