package pl.atlas.steps;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/** Runs an external command with the given standard input; lets steps be tested without the real program. */
@FunctionalInterface
interface CommandRunner {

    /**
     * Runs {@code command} (program and arguments, no shell), feeds it {@code stdin} and waits at most
     * {@code timeout}.
     *
     * @throws IOException when the command cannot be started or does not finish in time
     */
    CommandResult run(List<String> command, String stdin, Duration timeout) throws IOException;
}
