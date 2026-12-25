package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.StationPaths;

class MysqlCleanStepTest {

    private static final String LIST_SQL = "SELECT HEX(SCHEMA_NAME) FROM information_schema.SCHEMATA;";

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

    /** A successful list answer as the client prints it: one upper-case hex name per CRLF-terminated line. */
    private static CommandResult listing(String... names) {
        StringBuilder out = new StringBuilder();
        for (String name : names) {
            out.append(HexFormat.of().withUpperCase().formatHex(name.getBytes(StandardCharsets.UTF_8))).append("\r\n");
        }
        return ok(out.toString());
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
        runner.answer(listing("information_schema", "mysql", "performance_schema", "phpmyadmin", "sys",
                "MYSQL", "PhpMyAdmin", "INFORMATION_SCHEMA", "Sys", "Performance_Schema", "test", "szkoła"));

        run();

        assertEquals(List.of("DROP DATABASE IF EXISTS `test`;", "DROP DATABASE IF EXISTS `szkoła`;"), drops());
    }

    @Test
    void runsClientWithFixedOptionsAndSqlOnStdin() throws Exception {
        runner.answer(listing("information_schema", "zad`1", "moja baza"));

        run();

        List<String> expected = List.of(client.toString(), "-u", "root", "--host=127.0.0.1", "--protocol=TCP",
                "--batch", "--raw", "--skip-column-names", "--connect-timeout=5", "--default-character-set=utf8mb4");
        assertEquals(List.of(expected, expected, expected), runner.commands);
        assertEquals(List.of(LIST_SQL, "DROP DATABASE IF EXISTS `zad``1`;",
                "DROP DATABASE IF EXISTS `moja baza`;"), runner.inputs);
        assertEquals(List.of(Duration.ofSeconds(30), Duration.ofSeconds(30), Duration.ofSeconds(30)),
                runner.timeouts);
    }

    @Test
    void nameWithNewlineIsDroppedWhole() throws Exception {
        runner.answer(listing("information_schema", "mysql", "x\nmysql"));

        run();

        assertEquals(List.of("DROP DATABASE IF EXISTS `x\nmysql`;"), drops());
    }

    @Test
    void lowerCaseHexIsAccepted() throws Exception {
        runner.answer(ok("696e666f726d6174696f6e5f736368656d61\n74657374\n"));

        run();

        assertEquals(List.of("DROP DATABASE IF EXISTS `test`;"), drops());
    }

    @Test
    void noUserDatabasesIsOkWithOnlyTheListCall() throws Exception {
        runner.answer(listing("information_schema", "mysql", "performance_schema", "phpmyadmin", "sys"));

        run();

        assertEquals(List.of(LIST_SQL), runner.inputs);
    }

    @Test
    void answerWithoutInformationSchemaIsAnErrorAndNothingDropped() {
        runner.answer(ok(""));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL (brak information_schema w odpowiedzi serwera)",
                e.getMessage());
        assertEquals(1, runner.commands.size());
    }

    @Test
    void nonHexLineIsAnErrorAndNothingDropped() {
        runner.answer(ok("696E666F726D6174696F6E5F736368656D61\r\ntest\r\n"));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL (nieoczekiwana odpowiedź: test)", e.getMessage());
        assertEquals(1, runner.commands.size());
    }

    @Test
    void oddLengthHexIsAnError() {
        runner.answer(ok("696E666F726D6174696F6E5F736368656D61\nABC\n"));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL (nieoczekiwana odpowiedź: ABC)", e.getMessage());
        assertEquals(1, runner.commands.size());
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
        runner.answer(new IOException("Polecenie nie zakończyło się w ciągu 30 s"));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Nie można pobrać listy baz MySQL (Polecenie nie zakończyło się w ciągu 30 s)", e.getMessage());
    }

    @Test
    void interruptOnListCallPropagatesUnchanged() {
        InterruptedIOException interrupt = new InterruptedIOException("przerwano");
        runner.answer(interrupt);

        Exception e = assertThrows(Exception.class, this::run);

        assertSame(interrupt, e);
        assertEquals(1, runner.commands.size());
    }

    @Test
    void warningsOnStderrDoNotFailASuccessfulCall() throws Exception {
        CommandResult list = listing("information_schema", "test");
        runner.answer(new CommandResult(0, list.stdout(), "Warning: something"), new CommandResult(0, "", "Warning"));

        run();

        assertEquals(List.of("DROP DATABASE IF EXISTS `test`;"), drops());
    }

    @Test
    void oneFailingDropDoesNotStopTheOthers() {
        runner.answer(listing("information_schema", "a", "b", "c", "d"),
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
        IOException timeout = new IOException("Polecenie nie zakończyło się w ciągu 30 s");
        runner.answer(listing("information_schema", "a", "b"), timeout, ok(""));

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals(List.of("DROP DATABASE IF EXISTS `a`;", "DROP DATABASE IF EXISTS `b`;"), drops());
        assertEquals("Nie usunięto baz: 1 (pierwsza: a: Polecenie nie zakończyło się w ciągu 30 s)",
                e.getMessage());
        assertSame(timeout, e.getCause());
    }

    @Test
    void interruptOnDropPropagatesAndStopsFurtherDrops() {
        InterruptedIOException interrupt = new InterruptedIOException("przerwano");
        runner.answer(listing("information_schema", "a", "b", "c"), interrupt);

        Exception e = assertThrows(Exception.class, this::run);

        assertSame(interrupt, e);
        assertEquals(List.of("DROP DATABASE IF EXISTS `a`;"), drops());
    }
}
