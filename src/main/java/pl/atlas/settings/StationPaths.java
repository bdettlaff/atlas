package pl.atlas.settings;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * The four folders configured per station plus the project folder names of the INF.04 parts. Values are stored
 * as given; {@link PathValidator} decides whether they are acceptable.
 */
public record StationPaths(Path xampp, Path screenshots, Path templates, Path working, ProjectNames names) {

    /** Subfolders the templates folder must contain. */
    public static final List<String> TEMPLATE_SUBFOLDERS =
            List.of("konsolowa", "desktopowa", "mobilna", "webowa", "webowa-backend", "bootstrap");

    public StationPaths {
        Objects.requireNonNull(xampp, "xampp");
        Objects.requireNonNull(screenshots, "screenshots");
        Objects.requireNonNull(templates, "templates");
        Objects.requireNonNull(working, "working");
        Objects.requireNonNull(names, "names");
    }

    /** The four folders with the default project names. */
    public StationPaths(Path xampp, Path screenshots, Path templates, Path working) {
        this(xampp, screenshots, templates, working, ProjectNames.defaults());
    }

    /**
     * {@code C:\xampp}, {@code <profile>\Desktop\screeny}, {@code C:\AtlasSzablony}, {@code <profile>\Desktop},
     * default project names.
     */
    public static StationPaths defaults(SystemLocations locations) {
        Path desktop = locations.userProfile().resolve("Desktop");
        return new StationPaths(
                Path.of("C:\\xampp"),
                desktop.resolve("screeny"),
                Path.of("C:\\AtlasSzablony"),
                desktop,
                ProjectNames.defaults());
    }
}
