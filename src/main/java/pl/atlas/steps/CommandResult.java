package pl.atlas.steps;

import java.util.Objects;

/** Outcome of a finished command: its exit code and everything it printed. */
record CommandResult(int exitCode, String stdout, String stderr) {

    CommandResult {
        Objects.requireNonNull(stdout, "stdout");
        Objects.requireNonNull(stderr, "stderr");
    }
}
