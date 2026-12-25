package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.StationPaths;

class MysqlCleanStepTest {

    @TempDir
    Path root;

    private Path xampp;
    private Path client;
    private StationPaths paths;
    private FakeRunner runner;
    private MysqlCleanStep step;

    /** Records every call and answers with the queued results; an {@link IOException} in the queue is thrown. */
    private static final class FakeRunner implements CommandRunner {

        final List<List<String>> commands = new ArrayList<>();
        final List<String> inputs = new ArrayList<>();
        final List<Duration> timeouts = new ArrayList<>();
        final Deque<Object> answers = new ArrayDeque<>();

        FakeRunner answer(Object... results) {
            answers.addAll(List.of(results));
            return this;
        }

        @Override
        public CommandResult run(List<String> command, String stdin, Duration timeout) throws IOException {
            commands.add(command);
            inputs.add(stdin);
            timeouts.add(timeout);
            Object answer = answers.isEmpty() ? ok("") : answers.poll();
            if (answer instanceof IOException e) {
                throw e;
            }
            return (CommandResult) answer;
        }
    }

    private static CommandResult ok(String stdout) {
        return new CommandResult(0, stdout, "");
    }

    private static CommandResult fail(int exitCode, String stderr) {
        return new CommandResult(exitCode, "", stderr);
    }

    @BeforeEach
    void setUp() throws IOException {
        xampp = root.resolve("xampp");
        client = xampp.resolve("mysql").resolve("bin").resolve("mysql.exe");
        Files.createDirectories(client.getParent());
        Files.createFile(client);
        paths = new StationPaths(xampp, root.resolve("Desktop").resolve("screeny"), root.resolve("AtlasSzablony"),
                root.resolve("Desktop"));
        runner = new FakeRunner();
        step = new MysqlCleanStep(runner);
    }

    private void run() throws Exception {
        step.run(PreparationStep.MYSQL_CLEAN, paths);
    }

    /** Stdin of every call after the list call. */
    private List<String> drops() {
        return runner.inputs.subList(1, runner.inputs.size());
    }

    @Test
    void dropsUserDatabasesButNeverSystemOnes() throws Exception {
        runner.answer(ok("information_schema\r\nmysql\r\nperformance_schema\r\nphpmyadmin\r\nsys\r\n"
                + "MYSQL\r\nPhpMyAdmin\r\nINFORMATION_SCHEMA\r\nSys\r\nPerformance_Schema\r\n"
                + "test\r\nszkola\r\n\r\n"));

        run();

        assertEquals(List.of("DROP DATABASE IF EXISTS `test`;", "DROP DATABASE IF EXISTS `szkola`;"), drops());
    }

    @Test
    void runsClientWithFixedOptionsAndSqlOnStdin() throws Exception {
        runner.answer(ok("zad`1\nmoja baza\n"));

        run();

        List<String> expected = List.of(client.toString(), "-u", "root", "--batch", "--raw", "--skip-column-names",
                "--connect-timeout=5", "--default-character-set=utf8mb4");
        assertEquals(List.of(expected, expected, expected), runner.commands);
        assertEquals(List.of("SHOW DATABASES;", "DROP DATABASE IF EXISTS `zad``1`;",
                "DROP DATABASE IF EXISTS `moja baza`;"), runner.inputs);
        assertEquals(List.of(Duration.ofSeconds(30), Duration.ofSeconds(30), Duration.ofSeconds(30)),
                runner.timeouts);
    }

    @Test
    void noUserDatabasesIsOkWithOnlyTheListCall() throws Exception {
        runner.answer(ok("information_schema\nmysql\nperformance_schema\nphpmyadmin\nsys\n"));

        run();

        assertEquals(List.of("SHOW DATABASES;"), runner.inputs);
    }

    @Test
    void missingClientNamesThePathAndRunsNothing() throws Exception {
        Files.delete(client);

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie znaleziono klienta MySQL (" + client + ")", e.getMessage());
        assertTrue(runner.commands.isEmpty());
    }

    @Test
    void serverNotRunningIsReportedAndNothingDropped() {
        runner.answer(fail(1, "ERROR 2003 (HY000): Can't connect to MySQL server on '127.0.0.1' (10061)\r\n"));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Serwer MySQL nie działa — uruchom MySQL w panelu XAMPP "
                + "(ERROR 2003 (HY000): Can't connect to MySQL server on '127.0.0.1' (10061))", e.getMessage());
        assertEquals(1, runner.commands.size());
    }

    @Test
    void socketErrorAlsoMeansServerNotRunning() {
        runner.answer(fail(1, "ERROR 2002 (HY000): Can't connect to MySQL server on 'localhost' (10061)\r\n"));

        Exception e = assertThrows(Exception.class, this::run);

        assertTrue(e.getMessage().startsWith("Serwer MySQL nie działa — uruchom MySQL w panelu XAMPP (ERROR 2002"),
                e.getMessage());
        assertEquals(1, runner.commands.size());
    }

    @Test
    void otherListErrorIsReported() {
        runner.answer(fail(1, "ERROR 1045 (28000): Access denied for user 'root'@'localhost' (using password: NO)\n"));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL "
                + "(ERROR 1045 (28000): Access denied for user 'root'@'localhost' (using password: NO))", e.getMessage());
        assertEquals(1, runner.commands.size());
    }

    @Test
    void listErrorWithoutStderrShowsExitCode() {
        runner.answer(fail(7, ""));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL (kod wyjścia 7)", e.getMessage());
    }

    @Test
    void listCallTimeoutIsReported() {
        runner.answer(new IOException("Klient MySQL nie odpowiedział w ciągu 30 s"));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL (Klient MySQL nie odpowiedział w ciągu 30 s)", e.getMessage());
    }

    @Test
    void warningsOnStderrDoNotFailASuccessfulCall() throws Exception {
        runner.answer(new CommandResult(0, "test\n", "Warning: something"), new CommandResult(0, "", "Warning"));

        run();

        assertEquals(List.of("DROP DATABASE IF EXISTS `test`;"), drops());
    }

    @Test
    void oneFailingDropDoesNotStopTheOthers() {
        runner.answer(ok("a\nb\nc\nd\n"),
                fail(1, "ERROR 1010 (HY000): Error dropping database (can't rmdir '.\\a', errno: 41)\n"),
                ok(""),
                fail(1, "ERROR 1010 (HY000): Error dropping database (can't rmdir '.\\c', errno: 41)\n"),
                ok(""));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals(List.of("DROP DATABASE IF EXISTS `a`;", "DROP DATABASE IF EXISTS `b`;",
                "DROP DATABASE IF EXISTS `c`;", "DROP DATABASE IF EXISTS `d`;"), drops());
        assertEquals("Nie usunięto baz: 2 (pierwsza: a: "
                + "ERROR 1010 (HY000): Error dropping database (can't rmdir '.\\a', errno: 41))", e.getMessage());
        assertEquals(1, e.getCause().getSuppressed().length);
    }

    @Test
    void runnerExceptionOnDropCountsAsFailure() {
        IOException timeout = new IOException("Klient MySQL nie odpowiedział w ciągu 30 s");
        runner.answer(ok("a\nb\n"), timeout, ok(""));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals(List.of("DROP DATABASE IF EXISTS `a`;", "DROP DATABASE IF EXISTS `b`;"), drops());
        assertEquals("Nie usunięto baz: 1 (pierwsza: a: Klient MySQL nie odpowiedział w ciągu 30 s)",
                e.getMessage());
        assertSame(timeout, e.getCause());
    }
}
