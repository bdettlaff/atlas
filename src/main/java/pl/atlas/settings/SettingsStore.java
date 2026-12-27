package pl.atlas.settings;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;

import pl.atlas.preparation.Inf04Part;

/**
 * Persists the station paths in a properties file. A missing file means "use defaults"; an existing file
 * that cannot be read or is incomplete fails closed with an error — never a silent fall-back to defaults.
 * Project names ({@code project.<part>}) are optional so that files written before FR-013 stay valid: a missing
 * key means that part's default name. Loaded values are not validated here; that is {@link PathValidator}'s job.
 */
public class SettingsStore {

    static final String CORRUPT_ERROR = "Plik ustawień jest uszkodzony.";

    private static final String VERSION_KEY = "version";
    private static final String VERSION = "1";
    private static final String XAMPP_KEY = "path.xampp";
    private static final String SCREENSHOTS_KEY = "path.screenshots";
    private static final String TEMPLATES_KEY = "path.templates";
    private static final String WORKING_KEY = "path.working";

    private final Path settingsFile;
    private final SystemLocations locations;

    public SettingsStore(Path settingsFile, SystemLocations locations) {
        this.settingsFile = Objects.requireNonNull(settingsFile, "settingsFile");
        this.locations = Objects.requireNonNull(locations, "locations");
    }

    /** Production wiring: {@code %PROGRAMDATA%\Atlas\settings.properties}. */
    public static SettingsStore createDefault() {
        SystemLocations locations = SystemLocations.fromEnvironment();
        return new SettingsStore(locations.atlasData().resolve("settings.properties"), locations);
    }

    public LoadResult load() {
        // notExists (not !exists): a file whose existence cannot be determined is treated as unreadable.
        if (Files.notExists(settingsFile)) {
            return LoadResult.loaded(StationPaths.defaults(locations));
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(settingsFile)) {
            props.load(in);
        } catch (IOException | RuntimeException e) {
            return LoadResult.failed(CORRUPT_ERROR);
        }
        if (!VERSION.equals(props.getProperty(VERSION_KEY))) {
            return LoadResult.failed(CORRUPT_ERROR);
        }
        for (String key : new String[] {XAMPP_KEY, SCREENSHOTS_KEY, TEMPLATES_KEY, WORKING_KEY}) {
            String value = props.getProperty(key);
            if (value == null || value.isBlank()) {
                return LoadResult.failed("Plik ustawień jest niekompletny: brak wartości „" + key + "”.");
            }
        }
        ProjectNames names = ProjectNames.defaults();
        for (Inf04Part part : Inf04Part.values()) {
            String value = props.getProperty(projectKey(part));
            if (value != null) { // blank is kept: the validator reports it so the teacher can fix it
                names = names.with(part, value.strip());
            }
        }
        try {
            return LoadResult.loaded(new StationPaths(
                    Path.of(props.getProperty(XAMPP_KEY).strip()),
                    Path.of(props.getProperty(SCREENSHOTS_KEY).strip()),
                    Path.of(props.getProperty(TEMPLATES_KEY).strip()),
                    Path.of(props.getProperty(WORKING_KEY).strip()),
                    names));
        } catch (RuntimeException e) { // InvalidPathException
            return LoadResult.failed(CORRUPT_ERROR);
        }
    }

    /**
     * {@code project.console}, {@code project.desktop}, {@code project.mobile}, {@code project.web},
     * {@code project.web_backend}.
     */
    static String projectKey(Inf04Part part) {
        return "project." + part.name().toLowerCase(Locale.ROOT);
    }

    /** Writes all paths and project names, replacing the previous file via a temp file in the same directory. */
    public void save(StationPaths paths) throws IOException {
        Objects.requireNonNull(paths, "paths");
        Properties props = new Properties();
        props.setProperty(VERSION_KEY, VERSION);
        props.setProperty(XAMPP_KEY, paths.xampp().toString());
        props.setProperty(SCREENSHOTS_KEY, paths.screenshots().toString());
        props.setProperty(TEMPLATES_KEY, paths.templates().toString());
        props.setProperty(WORKING_KEY, paths.working().toString());
        for (Inf04Part part : Inf04Part.values()) {
            props.setProperty(projectKey(part), paths.names().forPart(part));
        }

        Path dir = settingsFile.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, "settings", ".tmp");
        try {
            // Properties.store writes ISO-8859-1 with unicode escapes, so Polish characters round-trip.
            try (OutputStream out = Files.newOutputStream(temp)) {
                props.store(out, "Atlas settings");
            }
            try {
                Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, settingsFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
