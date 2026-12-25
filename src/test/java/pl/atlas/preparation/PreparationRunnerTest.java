package pl.atlas.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import pl.atlas.settings.StationPaths;

class PreparationRunnerTest {

    private static final List<PreparationStep> COMMON = List.of(
            PreparationStep.MYSQL_CLEAN, PreparationStep.SCREENSHOTS_CLEAN, PreparationStep.BOOTSTRAP_RECREATE);

    private static final StationPaths PATHS = new StationPaths(Path.of("C:\\xampp"), Path.of("C:\\screeny"),
            Path.of("C:\\AtlasSzablony"), Path.of("C:\\praca"));

    private final List<String> calls = new ArrayList<>();

    private Map<StepKind, StepHandler> allLogging() {
        Map<StepKind, StepHandler> handlers = new EnumMap<>(StepKind.class);
        for (StepKind kind : StepKind.values()) {
            handlers.put(kind, (step, paths) -> calls.add(step.id()));
        }
        return handlers;
    }

    private static List<StepStatus> statuses(List<StepResult> results) {
        return results.stream().map(StepResult::status).toList();
    }

    @Test
    void allHandlersOkGivesAllOkInOrder() {
        List<StepResult> results = new PreparationRunner(allLogging()).run(COMMON, PATHS, r -> { });

        assertEquals(List.of(StepStatus.OK, StepStatus.OK, StepStatus.OK), statuses(results));
        assertEquals(COMMON, results.stream().map(StepResult::step).toList());
        assertEquals(List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate"), calls);
        results.forEach(r -> assertEquals(Optional.empty(), r.reason()));
    }

    @Test
    void throwingHandlerDoesNotStopFollowingSteps() {
        Map<StepKind, StepHandler> handlers = allLogging();
        handlers.put(StepKind.SCREENSHOTS_CLEAN, (step, paths) -> {
            calls.add(step.id());
            throw new IOException("Brak dostępu do folderu");
        });

        List<StepResult> results = new PreparationRunner(handlers).run(COMMON, PATHS, r -> { });

        assertEquals(List.of(StepStatus.OK, StepStatus.ERROR, StepStatus.OK), statuses(results));
        assertEquals(Optional.of("Brak dostępu do folderu"), results.get(1).reason());
        assertEquals(List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate"), calls);
    }

    @Test
    void linkageErrorInHandlerIsIsolatedToItsStep() {
        Map<StepKind, StepHandler> handlers = allLogging();
        handlers.put(StepKind.MYSQL_CLEAN, (step, paths) -> {
            calls.add(step.id());
            throw new NoClassDefFoundError("com/mysql/cj/jdbc/Driver");
        });

        List<StepResult> results = new PreparationRunner(handlers).run(COMMON, PATHS, r -> { });

        assertEquals(List.of(StepStatus.ERROR, StepStatus.OK, StepStatus.OK), statuses(results));
        assertEquals(Optional.of("com/mysql/cj/jdbc/Driver"), results.get(0).reason());
        assertEquals(List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate"), calls);
    }

    @Test
    void missingHandlerIsNotImplementedError() {
        Map<StepKind, StepHandler> handlers = allLogging();
        handlers.remove(StepKind.BOOTSTRAP_RECREATE);

        List<StepResult> results = new PreparationRunner(handlers).run(COMMON, PATHS, r -> { });

        assertEquals(StepStatus.ERROR, results.get(2).status());
        assertEquals(Optional.of("Krok jeszcze niezaimplementowany"), results.get(2).reason());
    }

    @Test
    void nullOrBlankMessageFallsBackToExceptionClassName() {
        Map<StepKind, StepHandler> handlers = allLogging();
        handlers.put(StepKind.MYSQL_CLEAN, (step, paths) -> {
            throw new IllegalStateException();
        });
        handlers.put(StepKind.SCREENSHOTS_CLEAN, (step, paths) -> {
            throw new IOException("  ");
        });

        List<StepResult> results = new PreparationRunner(handlers).run(COMMON, PATHS, r -> { });

        assertEquals(Optional.of("IllegalStateException"), results.get(0).reason());
        assertEquals(Optional.of("IOException"), results.get(1).reason());
        assertEquals(StepStatus.OK, results.get(2).status());
    }

    @Test
    void progressReceivesRunningThenFinalForEachStep() {
        Map<StepKind, StepHandler> handlers = allLogging();
        handlers.put(StepKind.SCREENSHOTS_CLEAN, (step, paths) -> {
            throw new RuntimeException("x");
        });
        List<StepResult> events = new ArrayList<>();

        List<StepResult> results = new PreparationRunner(handlers).run(COMMON, PATHS, events::add);

        assertEquals(List.of(StepStatus.RUNNING, StepStatus.OK, StepStatus.RUNNING, StepStatus.ERROR,
                StepStatus.RUNNING, StepStatus.OK), statuses(events));
        assertEquals(List.of(COMMON.get(0), COMMON.get(0), COMMON.get(1), COMMON.get(1), COMMON.get(2), COMMON.get(2)),
                events.stream().map(StepResult::step).toList());
        assertEquals(results, List.of(events.get(1), events.get(3), events.get(5)));
    }

    @Test
    void emptyRunnerOnRealPlanGivesAllErrors() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, EnumSet.allOf(Inf04Part.class));

        List<StepResult> results = new PreparationRunner(Map.of()).run(steps, PATHS, r -> { });

        assertEquals(steps.size(), results.size());
        results.forEach(r -> {
            assertEquals(StepStatus.ERROR, r.status());
            assertEquals(Optional.of("Krok jeszcze niezaimplementowany"), r.reason());
        });
        assertEquals("Zakończono: 0 OK, 12 błędów", PreparationRunner.summary(results));
    }

    @Test
    void handlersAreDefensivelyCopied() {
        Map<StepKind, StepHandler> handlers = new HashMap<>(allLogging());
        PreparationRunner runner = new PreparationRunner(handlers);
        handlers.clear();

        assertEquals(List.of(StepStatus.OK, StepStatus.OK, StepStatus.OK),
                statuses(runner.run(COMMON, PATHS, r -> { })));
    }

    @Test
    void everyHandlerReceivesTheExactPathsPassedToRun() {
        StationPaths given = new StationPaths(Path.of("C:\\inny-xampp"), Path.of("D:\\screeny"),
                Path.of("D:\\szablony"), Path.of("D:\\praca"));
        List<StationPaths> received = new ArrayList<>();
        Map<StepKind, StepHandler> handlers = new EnumMap<>(StepKind.class);
        for (StepKind kind : StepKind.values()) {
            handlers.put(kind, (step, paths) -> received.add(paths));
        }

        new PreparationRunner(handlers).run(COMMON, given, r -> { });

        assertEquals(COMMON.size(), received.size());
        received.forEach(p -> assertSame(given, p));
    }

    @Test
    void nullPathsRejected() {
        PreparationRunner runner = new PreparationRunner(allLogging());
        assertThrows(NullPointerException.class, () -> runner.run(COMMON, null, r -> { }));
        assertEquals(List.of(), calls);
    }

    @Test
    void returnedListIsUnmodifiable() {
        List<StepResult> results = new PreparationRunner(allLogging()).run(COMMON, PATHS, r -> { });
        assertThrows(UnsupportedOperationException.class, () -> results.add(results.get(0)));
    }

    @Test
    void summaryForMixedResults() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.CONSOLE));
        Map<StepKind, StepHandler> handlers = allLogging();
        handlers.remove(StepKind.PROJECT_CREATE);

        List<StepResult> results = new PreparationRunner(handlers).run(steps, PATHS, r -> { });

        assertEquals("Zakończono: 5 OK, 1 błąd", PreparationRunner.summary(results));
    }

    @ParameterizedTest
    @CsvSource({
            "9, 2, 'Zakończono: 9 OK, 2 błędy'",
            "0, 5, 'Zakończono: 0 OK, 5 błędów'",
            "3, 1, 'Zakończono: 3 OK, 1 błąd'",
            "3, 0, 'Zakończono: 3 OK, 0 błędów'",
            "0, 4, 'Zakończono: 0 OK, 4 błędy'",
            "0, 12, 'Zakończono: 0 OK, 12 błędów'",
            "0, 14, 'Zakończono: 0 OK, 14 błędów'",
            "0, 21, 'Zakończono: 0 OK, 21 błędów'",
            "0, 22, 'Zakończono: 0 OK, 22 błędy'"
    })
    void summaryUsesPolishPluralForErrors(int ok, int errors, String expected) {
        List<StepResult> results = new ArrayList<>();
        results.addAll(Collections.nCopies(ok, StepResult.ok(PreparationStep.MYSQL_CLEAN)));
        results.addAll(Collections.nCopies(errors, StepResult.error(PreparationStep.MYSQL_CLEAN, "x")));
        results.add(StepResult.pending(PreparationStep.SCREENSHOTS_CLEAN));

        assertEquals(expected, PreparationRunner.summary(results));
    }

    @Test
    void reasonPresentOnlyForError() {
        PreparationStep step = PreparationStep.MYSQL_CLEAN;
        assertThrows(IllegalArgumentException.class, () -> new StepResult(step, StepStatus.ERROR, Optional.empty()));
        assertThrows(IllegalArgumentException.class, () -> new StepResult(step, StepStatus.OK, Optional.of("x")));
        assertThrows(IllegalArgumentException.class, () -> new StepResult(step, StepStatus.PENDING, Optional.of("x")));
        assertEquals(StepStatus.PENDING, StepResult.pending(step).status());
    }

    @Test
    void statusDisplayNamesArePolish() {
        assertEquals("oczekuje", StepStatus.PENDING.displayName());
        assertEquals("w toku", StepStatus.RUNNING.displayName());
        assertEquals("OK", StepStatus.OK.displayName());
        assertEquals("BŁĄD", StepStatus.ERROR.displayName());
    }
}
