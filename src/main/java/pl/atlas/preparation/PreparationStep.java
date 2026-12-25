package pl.atlas.preparation;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * One preparation step, described but not executed. Behaviour is attached later by {@link #kind()} and
 * {@link #part()}; {@link #id()} is the stable string form (e.g. {@code project-create:console}).
 */
public record PreparationStep(StepKind kind, Optional<Inf04Part> part, String label) {

    public static final PreparationStep MYSQL_CLEAN =
            new PreparationStep(StepKind.MYSQL_CLEAN, Optional.empty(), "Wyczyść bazy danych MySQL (poza systemowymi)");
    public static final PreparationStep SCREENSHOTS_CLEAN =
            new PreparationStep(StepKind.SCREENSHOTS_CLEAN, Optional.empty(), "Wyczyść folder ze screenami");
    public static final PreparationStep BOOTSTRAP_RECREATE =
            new PreparationStep(StepKind.BOOTSTRAP_RECREATE, Optional.empty(), "Odtwórz folder „bootstrap” na pulpicie");
    public static final PreparationStep IDE_JDK_SETUP =
            new PreparationStep(StepKind.IDE_JDK_SETUP, Optional.empty(), "Skonfiguruj JDK 21 w IntelliJ");

    public PreparationStep {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(part, "part");
        Objects.requireNonNull(label, "label");
        if (kind.perPart() != part.isPresent()) {
            throw new IllegalArgumentException("Krok " + kind + " " + (kind.perPart() ? "wymaga" : "nie przyjmuje") + " części");
        }
    }

    public static PreparationStep projectDelete(Inf04Part part) {
        return new PreparationStep(StepKind.PROJECT_DELETE, Optional.of(part),
                "Usuń projekt — część " + part.displayName());
    }

    public static PreparationStep projectCreate(Inf04Part part) {
        return new PreparationStep(StepKind.PROJECT_CREATE, Optional.of(part),
                "Utwórz projekt — część " + part.displayName());
    }

    /** Stable id: kind prefix plus {@code :<part>} for per-part steps; independent of the label. */
    public String id() {
        return kind.idPrefix() + part.map(p -> ":" + p.name().toLowerCase(Locale.ROOT)).orElse("");
    }
}
