package pl.atlas.settings;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * The four folders configured per station. Values are stored as given; {@link PathValidator} decides
 * whether they are acceptable.
 */
public record StationPaths(Path xampp, Path screenshots, Path templates, Path working) {

    /** Subfolders the templates folder must contain. */
    public static final List<String> TEMPLATE_SUBFOLDERS =
            List.of("konsolowa", "desktopowa", "mobilna", "webowa", "bootstrap");

    public StationPaths {
        Objects.requireNonNull(xampp, "xampp");
        Objects.requireNonNull(screenshots, "screenshots");
        Objects.requireNonNull(templates, "templates");
        Objects.requireNonNull(working, "working");
    }

    /** {@code C:\xampp}, {@code <profile>\Desktop\screeny}, {@code C:\AtlasSzablony}, {@code <profile>\Desktop}. */
    public static StationPaths defaults(SystemLocations locations) {
        Path desktop = locations.userProfile().resolve("Desktop");
        return new StationPaths(
                Path.of("C:\\xampp"),
                desktop.resolve("screeny"),
                Path.of("C:\\AtlasSzablony"),
                desktop);
    }
}
