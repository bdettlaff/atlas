package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

class ProcessCommandRunnerTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final ProcessCommandRunner runner = new ProcessCommandRunner();

    private static List<String> cmd(String line) {
        return List.of("cmd.exe", "/c", line);
    }

    @Test
    void capturesStdoutAndStderr() throws IOException {
        CommandResult result = runner.run(cmd("echo wyjscie& echo blad 1>&2"), "", TIMEOUT);

        assertEquals(0, result.exitCode());
        assertEquals("wyjscie", result.stdout().strip());
        assertEquals("blad", result.stderr().strip());
    }

    @Test
    void deliversStdin() throws IOException {
        CommandResult result = runner.run(cmd("findstr \"^\""), "SHOW DATABASES;\n", TIMEOUT);

        assertEquals(0, result.exitCode());
        assertEquals("SHOW DATABASES;", result.stdout().strip());
    }

    @Test
    void returnsNonZeroExitCode() throws IOException {
        CommandResult result = runner.run(cmd("exit 3"), "", TIMEOUT);

        assertEquals(3, result.exitCode());
    }

    @Test
    void unreadStdinWithZeroExitIsAnError() {
        // Far more than a pipe buffer holds, so the write fails once the program exits without reading it
        String stdin = "x".repeat(4 * 1024 * 1024);

        IOException e = assertThrows(IOException.class, () -> runner.run(cmd("exit 0"), stdin, TIMEOUT));

        assertTrue(e.getMessage().startsWith("Nie można przekazać danych do polecenia ("), e.getMessage());
        assertNotNull(e.getCause());
    }

    @Test
    void unreadStdinWithNonZeroExitReturnsResult() throws IOException {
        CommandResult result = runner.run(cmd("exit 5"), "x".repeat(4 * 1024 * 1024), TIMEOUT);

        assertEquals(5, result.exitCode());
    }

    @Test
    void timeoutDestroysProcessAndThrows() {
        long start = System.nanoTime();

        IOException e = assertThrows(IOException.class,
                () -> runner.run(cmd("ping -n 10 127.0.0.1"), "", Duration.ofSeconds(1)));

        assertEquals("Polecenie nie zakończyło się w ciągu 1 s", e.getMessage());
        assertTrue(Duration.ofNanos(System.nanoTime() - start).compareTo(Duration.ofSeconds(5)) < 0);
    }

    @Test
    void missingProgramThrows() {
        assertThrows(IOException.class,
                () -> runner.run(List.of("C:\\nie-ma-takiego-programu\\mysql.exe"), "", TIMEOUT));
    }
}
