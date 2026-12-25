package pl.atlas.steps;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.StationPaths;

/**
 * Drops every database of the XAMPP MySQL server except the system ones ({@link #SYSTEM_DATABASES}).
 * <p>
 * Uses XAMPP's own command-line client ({@code <xampp>\mysql\bin\mysql.exe}) as {@code root} over TCP to the local
 * server, so no settings are needed. SQL travels only through the client's standard input; the command line
 * carries fixed options. Names are listed hex-encoded, so any character in a name (even a line break) survives
 * the round trip. Users, grants and configuration are never touched. Every drop is
 * {@code DROP DATABASE IF EXISTS}, so an interrupted run converges on the next one; one database that cannot be
 * dropped does not stop the others.
 */
public final class MysqlCleanStep implements StepHandler {

    /** Databases that are never dropped, compared case-insensitively. */
    static final Set<String> SYSTEM_DATABASES =
            Set.of("mysql", "information_schema", "performance_schema", "phpmyadmin", "sys");

    static final Duration TIMEOUT = Duration.ofSeconds(30);

    static final String SERVER_DOWN = "Serwer MySQL nie działa — uruchom MySQL w panelu XAMPP";

    static final String LIST_SQL = "SELECT HEX(SCHEMA_NAME) FROM information_schema.SCHEMATA;";

    private final CommandRunner runner;

    public MysqlCleanStep() {
        this(new ProcessCommandRunner());
    }

    MysqlCleanStep(CommandRunner runner) {
        this.runner = Objects.requireNonNull(runner, "runner");
    }

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(paths, "paths");
        Path client = paths.xampp().resolve("mysql").resolve("bin").resolve("mysql.exe");
        if (!Files.isRegularFile(client)) {
            throw new IOException("Nie znaleziono klienta MySQL (" + client + ")");
        }
        List<String> command = List.of(client.toString(), "-u", "root", "--host=127.0.0.1", "--protocol=TCP",
                "--batch", "--raw", "--skip-column-names", "--connect-timeout=5",
                "--default-character-set=utf8mb4");

        dropAll(command, userDatabases(command));
    }

    /** Names of all databases on the server except the system ones. */
    private List<String> userDatabases(List<String> command) throws IOException {
        CommandResult result;
        try {
            result = runner.run(command, LIST_SQL, TIMEOUT);
        } catch (InterruptedIOException e) {
            throw e;
        } catch (IOException e) {
            throw new IOException("Nie można pobrać listy baz MySQL (" + reasonOf(e) + ")", e);
        }
        if (result.exitCode() != 0) {
            String stderr = result.stderr();
            if (stderr.contains("ERROR 2002") || stderr.contains("ERROR 2003") || stderr.contains("Can't connect")) {
                // The client's own text adds nothing the teacher can act on and makes the report line long
                throw new IOException(SERVER_DOWN);
            }
            throw new IOException("Nie można pobrać listy baz MySQL (" + failureOf(result) + ")");
        }
        List<String> all = new ArrayList<>();
        for (String line : result.stdout().split("\n")) {
            String hex = line.strip();
            if (!hex.isEmpty()) {
                all.add(decode(hex));
            }
        }
        // A server always reports information_schema; without it the answer cannot be trusted to be complete
        if (all.stream().noneMatch(name -> name.equalsIgnoreCase("information_schema"))) {
            throw new IOException("Nie można pobrać listy baz MySQL (brak information_schema w odpowiedzi serwera)");
        }
        List<String> names = new ArrayList<>();
        for (String name : all) {
            if (!SYSTEM_DATABASES.contains(name.toLowerCase(Locale.ROOT))) {
                names.add(name);
            }
        }
        return names;
    }

    private static String decode(String hex) throws IOException {
        try {
            return new String(HexFormat.of().parseHex(hex), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new IOException("Nie można pobrać listy baz MySQL (nieoczekiwana odpowiedź: " + hex + ")", e);
        }
    }

    /** Drops each database; the first failure is the reason, the others are suppressed. */
    private void dropAll(List<String> command, List<String> names) throws IOException {
        IOException first = null;
        String firstName = null;
        int failed = 0;
        for (String name : names) {
            IOException failure;
            try {
                CommandResult result = runner.run(command, "DROP DATABASE IF EXISTS " + quote(name) + ";", TIMEOUT);
                if (result.exitCode() == 0) {
                    continue;
                }
                failure = new IOException(failureOf(result));
            } catch (InterruptedIOException e) {
                throw e;
            } catch (IOException e) {
                failure = e;
            }
            failed++;
            if (first == null) {
                first = failure;
                firstName = name;
            } else {
                first.addSuppressed(failure);
            }
        }
        if (first != null) {
            throw new IOException("Nie usunięto baz: " + failed + " (pierwsza: " + firstName + ": " + reasonOf(first)
                    + ")", first);
        }
    }

    /** A backtick-quoted identifier; a backtick inside the name is doubled. */
    static String quote(String name) {
        return "`" + name.replace("`", "``") + "`";
    }

    /** First line of stderr, or the exit code when the client printed nothing. */
    private static String failureOf(CommandResult result) {
        String line = firstLine(result.stderr());
        return line.isEmpty() ? "kod wyjścia " + result.exitCode() : line;
    }

    private static String firstLine(String text) {
        for (String line : text.split("\\R")) {
            if (!line.isBlank()) {
                return line.strip();
            }
        }
        return "";
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
