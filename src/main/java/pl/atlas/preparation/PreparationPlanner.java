package pl.atlas.preparation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Business rule "exam + parts → ordered preparation steps". Returns Polish messages for the UI.
 */
public final class PreparationPlanner {

    private static final String NO_PART_ERROR = "Zaznacz co najmniej jedną część egzaminu INF.04.";

    private PreparationPlanner() {
    }

    /** INF.04 needs at least one part; {@code parts} is ignored for INF.03. Null {@code parts} counts as empty. */
    public static Optional<String> validate(Exam exam, Set<Inf04Part> parts) {
        Objects.requireNonNull(exam, "exam");
        if (exam == Exam.INF_04 && (parts == null || parts.isEmpty())) {
            return Optional.of(NO_PART_ERROR);
        }
        return Optional.empty();
    }

    /**
     * Common steps first, then for INF.04 the IntelliJ JDK setup (only with the console or desktop part) and
     * delete+create per part in {@link Inf04Part} declaration order.
     * Returns an unmodifiable list. Callers (e.g. UI handlers) must check {@link #validate} first and only
     * call this when it returned empty — an exception here would otherwise escape on the FX thread.
     *
     * @throws IllegalArgumentException when {@link #validate} reports an error
     */
    public static List<PreparationStep> plan(Exam exam, Set<Inf04Part> parts) {
        return plan(exam, parts, DesktopToolkit.defaultToolkit());
    }

    /**
     * As {@link #plan(Exam, Set)}, with {@code toolkit} chosen for the desktop project (FR-020).
     *
     * @throws IllegalArgumentException when {@link #validate} reports an error
     */
    public static List<PreparationStep> plan(Exam exam, Set<Inf04Part> parts, DesktopToolkit toolkit) {
        return plan(exam, parts, toolkit, BackendFramework.defaultFramework());
    }

    /**
     * As {@link #plan(Exam, Set, DesktopToolkit)}, with {@code backend} chosen for the web backend project (FR-025).
     *
     * @throws IllegalArgumentException when {@link #validate} reports an error
     */
    public static List<PreparationStep> plan(Exam exam, Set<Inf04Part> parts, DesktopToolkit toolkit,
                                             BackendFramework backend) {
        Objects.requireNonNull(toolkit, "toolkit");
        Objects.requireNonNull(backend, "backend");
        validate(exam, parts).ifPresent(message -> {
            throw new IllegalArgumentException(message);
        });
        List<PreparationStep> steps = new ArrayList<>();
        steps.add(PreparationStep.MYSQL_CLEAN);
        steps.add(PreparationStep.SCREENSHOTS_CLEAN);
        steps.add(PreparationStep.BOOTSTRAP_RECREATE);
        if (exam == Exam.INF_04) {
            // The console and desktop projects are IntelliJ projects that need SDK "21" (FR-019)
            if (parts.contains(Inf04Part.CONSOLE) || parts.contains(Inf04Part.DESKTOP)) {
                steps.add(PreparationStep.IDE_JDK_SETUP);
            }
            for (Inf04Part part : Inf04Part.values()) {
                if (parts.contains(part)) {
                    steps.add(PreparationStep.projectDelete(part));
                    steps.add(PreparationStep.projectCreate(part, toolkit, backend));
                }
            }
        }
        return List.copyOf(steps);
    }
}
