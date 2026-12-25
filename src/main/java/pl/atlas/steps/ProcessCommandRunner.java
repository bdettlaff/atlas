package pl.atlas.steps;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs a command through {@link ProcessBuilder} without a shell. Standard input is written as UTF-8 and closed;
 * stdout and stderr are drained as UTF-8 on their own threads, so a chatty program cannot block on a full pipe.
 * A program that does not finish in time (including the readers of its output) is destroyed forcibly together with
 * its child processes.
 */
final class ProcessCommandRunner implements CommandRunner {

    @Override
    public CommandResult run(List<String> command, String stdin, Duration timeout) throws IOException {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(stdin, "stdin");
        Objects.requireNonNull(timeout, "timeout");
        long deadline = System.nanoTime() + timeout.toNanos();
        Process process = new ProcessBuilder(command).start();
        CompletableFuture<String> stdout = drain(process.getInputStream());
        CompletableFuture<String> stderr = drain(process.getErrorStream());
        IOException writeFailure = null;
        try {
            try (OutputStream in = process.getOutputStream()) {
                in.write(stdin.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                // The program exited or closed its input without reading it all; judged after it exits
                writeFailure = e;
            }
            if (!process.waitFor(remainingNanos(deadline), TimeUnit.NANOSECONDS)) {
                throw timedOut(process, timeout);
            }
            String out = stdout.get(remainingNanos(deadline), TimeUnit.NANOSECONDS);
            String err = stderr.get(remainingNanos(deadline), TimeUnit.NANOSECONDS);
            int exitCode = process.exitValue();
            if (exitCode == 0 && writeFailure != null) {
                throw new IOException("Nie można przekazać danych do polecenia (" + reasonOf(writeFailure) + ")",
                        writeFailure);
            }
            return new CommandResult(exitCode, out, err);
        } catch (TimeoutException e) {
            throw timedOut(process, timeout);
        } catch (InterruptedException e) {
            destroy(process);
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("Przerwano oczekiwanie na polecenie");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof IOException io ? io : new IOException(cause);
        }
    }

    private static long remainingNanos(long deadline) {
        return Math.max(0, deadline - System.nanoTime());
    }

    private static IOException timedOut(Process process, Duration timeout) {
        destroy(process);
        return new IOException("Polecenie nie zakończyło się w ciągu " + timeout.toSeconds() + " s");
    }

    private static CompletableFuture<String> drain(InputStream stream) {
        CompletableFuture<String> result = new CompletableFuture<>();
        Thread.ofVirtual().start(() -> {
            try (stream) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                stream.transferTo(buffer);
                result.complete(buffer.toString(StandardCharsets.UTF_8));
            } catch (IOException e) {
                result.completeExceptionally(e);
            }
        });
        return result;
    }

    /** Kills the children first, so none of them keeps the pipes open after the parent is gone. */
    private static void destroy(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
