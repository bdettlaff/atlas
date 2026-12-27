package pl.atlas.preparation;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Business rule "exam + parts → ordered preparation steps". Returns Polish messages for the UI.
 */
public final class PreparationPlanner {

    private static final String NO_PART_ERROR = "Zaznacz co najmniej jedną część egzaminu INF.04.";
    private static final String NO_TECHNOLOGY_ERROR = "Zaznacz co najmniej jedną technologię części ";

    private PreparationPlanner() {
    }

    /** INF.04 needs at least one part; {@code parts} is ignored for INF.03. Null {@code parts} counts as empty. */
    public static Optional<String> validate(Exam exam, Set<Inf04Part> parts) {
        return validate(exam, parts, Set.of(DesktopToolkit.defaultToolkit()),
                Set.of(BackendFramework.defaultFramework()));
    }

    /**
     * As {@link #validate(Exam, Set)}; a checked desktop or web backend part also needs at least one technology
     * (FR-025). Null sets count as empty.
     */
    public static Optional<String> validate(Exam exam, Set<Inf04Part> parts, Set<DesktopToolkit> toolkits,
                                            Set<BackendFramework> backends) {
        Objects.requireNonNull(exam, "exam");
        if (exam != Exam.INF_04) {
            return Optional.empty();
        }
        if (parts == null || parts.isEmpty()) {
            return Optional.of(NO_PART_ERROR);
        }
        if (parts.contains(Inf04Part.DESKTOP) && (toolkits == null || toolkits.isEmpty())) {
            return Optional.of(NO_TECHNOLOGY_ERROR + Inf04Part.DESKTOP.displayName() + ".");
        }
        if (parts.contains(Inf04Part.WEB_BACKEND) && (backends == null || backends.isEmpty())) {
            return Optional.of(NO_TECHNOLOGY_ERROR + Inf04Part.WEB_BACKEND.displayName() + ".");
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
        return plan(exam, parts, Set.of(toolkit), Set.of(backend));
    }

    /**
     * As {@link #plan(Exam, Set)}, with every checked desktop toolkit and web backend framework getting its own
     * project (FR-025): the part's delete step, then one create step per technology in declaration order, each in its
     * own folder ({@link PreparationStep#variantFolder()}) when more than one is checked.
     *
     * @throws IllegalArgumentException when {@link #validate} reports an error
     */
    public static List<PreparationStep> plan(Exam exam, Set<Inf04Part> parts, Set<DesktopToolkit> toolkits,
                                             Set<BackendFramework> backends) {
        return plan(exam, parts, toolkits, backends, false);
    }

    /**
     * As {@link #plan(Exam, Set, Set, Set)}; with {@code verify} each create step is followed by the verify step of
     * its project (FR-011).
     *
     * @throws IllegalArgumentException when {@link #validate} reports an error
     */
    public static List<PreparationStep> plan(Exam exam, Set<Inf04Part> parts, Set<DesktopToolkit> toolkits,
                                             Set<BackendFramework> backends, boolean verify) {
        validate(exam, parts, toolkits, backends).ifPresent(message -> {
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
                if (!parts.contains(part)) {
                    continue;
                }
                steps.add(PreparationStep.projectDelete(part));
                List<PreparationStep> creates = new ArrayList<>();
                switch (part) {
                    case DESKTOP -> {
                        Set<DesktopToolkit> chosen = EnumSet.copyOf(toolkits);
                        for (DesktopToolkit toolkit : chosen) {
                            creates.add(PreparationStep.projectCreate(part, toolkit,
                                    BackendFramework.defaultFramework(), chosen.size() > 1));
                        }
                    }
                    case WEB_BACKEND -> {
                        Set<BackendFramework> chosen = EnumSet.copyOf(backends);
                        for (BackendFramework backend : chosen) {
                            creates.add(PreparationStep.projectCreate(part, DesktopToolkit.defaultToolkit(),
                                    backend, chosen.size() > 1));
                        }
                    }
                    default -> creates.add(PreparationStep.projectCreate(part));
                }
                for (PreparationStep create : creates) {
                    steps.add(create);
                    if (verify) {
                        steps.add(PreparationStep.projectVerify(create));
                    }
                }
            }
        }
        return List.copyOf(steps);
    }
}
