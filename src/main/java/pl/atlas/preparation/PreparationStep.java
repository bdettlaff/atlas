package pl.atlas.preparation;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * One preparation step, described but not executed. Behaviour is attached later by {@link #kind()} and
 * {@link #part()}; {@link #toolkit()} is present only on the desktop project create step (FR-020) and
 * {@link #backend()} only on the web backend project create step (FR-025); {@link #variantFolder()} means the
 * project goes to {@code <name>-<technology folder>} because several technologies are created at once (FR-025);
 * {@link #id()} is the stable string form (e.g. {@code project-create:console}).
 */
public record PreparationStep(StepKind kind, Optional<Inf04Part> part, Optional<DesktopToolkit> toolkit,
                              Optional<BackendFramework> backend, boolean variantFolder, String label) {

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
        Objects.requireNonNull(toolkit, "toolkit");
        Objects.requireNonNull(backend, "backend");
        Objects.requireNonNull(label, "label");
        if (kind.perPart() != part.isPresent()) {
            throw new IllegalArgumentException("Krok " + kind + " " + (kind.perPart() ? "wymaga" : "nie przyjmuje") + " części");
        }
        // A verify step (FR-011) names the same project as its create step, technology included
        boolean projectStep = kind == StepKind.PROJECT_CREATE || kind == StepKind.PROJECT_VERIFY;
        boolean desktopCreate = projectStep && part.orElse(null) == Inf04Part.DESKTOP;
        if (desktopCreate != toolkit.isPresent()) {
            throw new IllegalArgumentException("Krok " + kind + part.map(p -> " (" + p + ")").orElse("") + " "
                    + (desktopCreate ? "wymaga" : "nie przyjmuje") + " technologii");
        }
        boolean backendCreate = projectStep && part.orElse(null) == Inf04Part.WEB_BACKEND;
        if (backendCreate != backend.isPresent()) {
            throw new IllegalArgumentException("Krok " + kind + part.map(p -> " (" + p + ")").orElse("") + " "
                    + (backendCreate ? "wymaga" : "nie przyjmuje") + " technologii backendu");
        }
        if (variantFolder && toolkit.isEmpty() && backend.isEmpty()) {
            throw new IllegalArgumentException("Krok " + kind + " bez technologii nie ma osobnego folderu");
        }
    }

    /** A step in the part's own project folder. */
    public PreparationStep(StepKind kind, Optional<Inf04Part> part, Optional<DesktopToolkit> toolkit,
                           Optional<BackendFramework> backend, String label) {
        this(kind, part, toolkit, backend, false, label);
    }

    /** A step without a backend framework. */
    public PreparationStep(StepKind kind, Optional<Inf04Part> part, Optional<DesktopToolkit> toolkit, String label) {
        this(kind, part, toolkit, Optional.empty(), label);
    }

    /** A step without a toolkit or backend framework. */
    public PreparationStep(StepKind kind, Optional<Inf04Part> part, String label) {
        this(kind, part, Optional.empty(), label);
    }

    public static PreparationStep projectDelete(Inf04Part part) {
        return new PreparationStep(StepKind.PROJECT_DELETE, Optional.of(part),
                "Usuń projekt — część " + part.displayName());
    }

    /** Create step of {@code part} with the default desktop toolkit and backend framework. */
    public static PreparationStep projectCreate(Inf04Part part) {
        return projectCreate(part, DesktopToolkit.defaultToolkit());
    }

    /** Create step of {@code part} with the default backend; {@code toolkit} is used only for the desktop part. */
    public static PreparationStep projectCreate(Inf04Part part, DesktopToolkit toolkit) {
        return projectCreate(part, toolkit, BackendFramework.defaultFramework());
    }

    /**
     * Create step of {@code part}; {@code toolkit} is used only for the desktop part and {@code backend} only for the
     * web backend part.
     */
    public static PreparationStep projectCreate(Inf04Part part, DesktopToolkit toolkit, BackendFramework backend) {
        return projectCreate(part, toolkit, backend, false);
    }

    /**
     * As {@link #projectCreate(Inf04Part, DesktopToolkit, BackendFramework)}; {@code variantFolder} puts the desktop
     * or web backend project into {@code <name>-<technology folder>} (FR-025) and is ignored for the other parts.
     */
    public static PreparationStep projectCreate(Inf04Part part, DesktopToolkit toolkit, BackendFramework backend,
                                                boolean variantFolder) {
        Objects.requireNonNull(toolkit, "toolkit");
        Objects.requireNonNull(backend, "backend");
        String label = "Utwórz projekt — część " + part.displayName();
        if (part == Inf04Part.DESKTOP) {
            return new PreparationStep(StepKind.PROJECT_CREATE, Optional.of(part), Optional.of(toolkit),
                    Optional.empty(), variantFolder, label + " (" + toolkit.displayName() + ")");
        }
        if (part == Inf04Part.WEB_BACKEND) {
            return new PreparationStep(StepKind.PROJECT_CREATE, Optional.of(part), Optional.empty(),
                    Optional.of(backend), variantFolder, label + " (" + backend.displayName() + ")");
        }
        return new PreparationStep(StepKind.PROJECT_CREATE, Optional.of(part), label);
    }

    /** Verify step (FR-011) of the project {@code create} makes: same part, technology and folder. */
    public static PreparationStep projectVerify(PreparationStep create) {
        if (create.kind() != StepKind.PROJECT_CREATE) {
            throw new IllegalArgumentException("Krok " + create.kind() + " nie tworzy projektu");
        }
        return new PreparationStep(StepKind.PROJECT_VERIFY, create.part(), create.toolkit(), create.backend(),
                create.variantFolder(), "Sprawdź build" + create.label().substring("Utwórz projekt".length()));
    }

    /**
     * Stable id: kind prefix plus {@code :<part>} for per-part steps and {@code :<technology folder>} for a step in a
     * variant folder; otherwise independent of the label and technology.
     */
    public String id() {
        return kind.idPrefix() + part.map(p -> ":" + p.name().toLowerCase(Locale.ROOT)).orElse("")
                + (variantFolder ? ":" + technologyFolder().orElseThrow() : "");
    }

    /** Template subfolder of this step's toolkit or backend framework, if it has one. */
    public Optional<String> technologyFolder() {
        return toolkit.map(DesktopToolkit::folder).or(() -> backend.map(BackendFramework::folder));
    }
}
