package pl.atlas.preparation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import pl.atlas.settings.StationPaths;

/**
 * Runs preparation steps in order with one {@link StepHandler} per {@link StepKind}. A failing step never stops
 * the following ones.
 */
public final class PreparationRunner {

    static final String NOT_IMPLEMENTED = "Krok jeszcze niezaimplementowany";

    private final Map<StepKind, StepHandler> handlers;

    public PreparationRunner(Map<StepKind, StepHandler> handlers) {
        this.handlers = Map.copyOf(Objects.requireNonNull(handlers, "handlers"));
    }

    /**
     * For each step emits {@link StepStatus#RUNNING}, runs its handler and emits the final result.
     * Every handler receives the same {@code paths}. Returns the final results in step order (unmodifiable).
     */
    public List<StepResult> run(List<PreparationStep> steps, StationPaths paths, Consumer<StepResult> progress) {
        Objects.requireNonNull(steps, "steps");
        Objects.requireNonNull(paths, "paths");
        Objects.requireNonNull(progress, "progress");
        List<StepResult> results = new ArrayList<>(steps.size());
        for (PreparationStep step : steps) {
            progress.accept(StepResult.running(step));
            StepResult result = execute(step, paths);
            progress.accept(result);
            results.add(result);
        }
        return List.copyOf(results);
    }

    private StepResult execute(PreparationStep step, StationPaths paths) {
        StepHandler handler = handlers.get(step.kind());
        if (handler == null) {
            return StepResult.error(step, NOT_IMPLEMENTED);
        }
        try {
            handler.run(step, paths);
            return StepResult.ok(step);
        } catch (Exception | LinkageError | StackOverflowError e) {
            // Errors a handler can realistically raise (e.g. a missing driver class) stay isolated to their step too.
            return StepResult.error(step, reasonOf(e));
        }
    }

    private static String reasonOf(Throwable e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }

    /** E.g. "Zakończono: 9 OK, 2 błędy"; the error noun follows Polish plural rules. */
    public static String summary(List<StepResult> results) {
        long ok = results.stream().filter(r -> r.status() == StepStatus.OK).count();
        long errors = results.stream().filter(r -> r.status() == StepStatus.ERROR).count();
        return "Zakończono: " + ok + " OK, " + errors + " " + errorNoun(errors);
    }

    private static String errorNoun(long n) {
        if (n == 1) {
            return "błąd";
        }
        long lastDigit = n % 10;
        long lastTwo = n % 100;
        if (lastDigit >= 2 && lastDigit <= 4 && (lastTwo < 12 || lastTwo > 14)) {
            return "błędy";
        }
        return "błędów";
    }
}
