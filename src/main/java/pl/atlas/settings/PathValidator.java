package pl.atlas.settings;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The single source of the path rules: absolute paths only, no system locations, no overlaps between
 * folders, and XAMPP/templates must exist. Returns Polish messages for the UI.
 *
 * <p>Comparison runs on normalized absolute paths; on Windows {@link Path#equals} and {@link Path#startsWith}
 * are case-insensitive. Messages are ordered per field (XAMPP, screenshots, templates, working), and within
 * a field: system → overlap → existence. Each overlap pair is reported once, under the field it restricts.
 */
public final class PathValidator {

    /** Display names of the configured folders, with the Polish case forms the messages need. */
    private enum Field {
        XAMPP("Folder XAMPP", "folder XAMPP", "folderze XAMPP", "folderu XAMPP"),
        SCREENSHOTS("Folder ze screenami", "folder ze screenami", "folderze ze screenami", "folderu ze screenami"),
        TEMPLATES("Folder szablonów", "folder szablonów", "folderze szablonów", "folderu szablonów"),
        WORKING("Folder roboczy", "folder roboczy", "folderze roboczym", "folderu roboczego");

        final String label;
        final String nominative;
        final String locative;
        final String genitive;

        Field(String label, String nominative, String locative, String genitive) {
            this.label = label;
            this.nominative = nominative;
            this.locative = locative;
            this.genitive = genitive;
        }
    }

    private final SystemLocations locations;

    public PathValidator(SystemLocations locations) {
        this.locations = Objects.requireNonNull(locations, "locations");
    }

    /** Empty when all paths are acceptable; otherwise every violated rule as a Polish message. */
    public List<String> validate(StationPaths paths) {
        Objects.requireNonNull(paths, "paths");
        List<String> errors = new ArrayList<>();

        // XAMPP and templates must not overlap anything; screenshots may lie inside working, but not equal/contain it.
        checkField(errors, Field.XAMPP, paths.xampp());
        checkOverlap(errors, Field.XAMPP, paths.xampp(), Field.SCREENSHOTS, paths.screenshots(), true);
        checkOverlap(errors, Field.XAMPP, paths.xampp(), Field.TEMPLATES, paths.templates(), true);
        checkOverlap(errors, Field.XAMPP, paths.xampp(), Field.WORKING, paths.working(), true);
        checkExists(errors, Field.XAMPP, paths.xampp());

        checkField(errors, Field.SCREENSHOTS, paths.screenshots());
        checkOverlap(errors, Field.SCREENSHOTS, paths.screenshots(), Field.WORKING, paths.working(), false);

        checkField(errors, Field.TEMPLATES, paths.templates());
        checkOverlap(errors, Field.TEMPLATES, paths.templates(), Field.SCREENSHOTS, paths.screenshots(), true);
        checkOverlap(errors, Field.TEMPLATES, paths.templates(), Field.WORKING, paths.working(), true);
        if (checkExists(errors, Field.TEMPLATES, paths.templates())) {
            Path templates = clean(paths.templates());
            for (String sub : StationPaths.TEMPLATE_SUBFOLDERS) {
                if (!Files.isDirectory(templates.resolve(sub))) {
                    errors.add(Field.TEMPLATES.label + ": brak podfolderu „" + sub + "”");
                }
            }
        }

        checkField(errors, Field.WORKING, paths.working());
        return List.copyOf(errors);
    }

    /** Absolute + system-location rules; one system message at most per field. */
    private void checkField(List<String> errors, Field field, Path raw) {
        if (!raw.isAbsolute()) {
            errors.add(field.label + ": ścieżka musi być bezwzględna (" + raw + ")");
            return;
        }
        Path path = clean(raw);
        if (path.getParent() == null) {
            errors.add(field.label + ": katalog główny dysku (" + path + ") jest niedozwolony");
            return;
        }
        for (Path protectedPath : locations.notEqualOrContain()) {
            if (protectedPath.equals(path)) {
                errors.add(field.label + ": ścieżka systemowa (" + protectedPath + ") jest niedozwolona");
                return;
            }
            if (protectedPath.startsWith(path)) {
                errors.add(field.label + ": ścieżka zawiera lokalizację systemową (" + protectedPath
                        + ") i jest niedozwolona");
                return;
            }
        }
        for (Path protectedPath : locations.notInside()) {
            if (path.startsWith(protectedPath)) {
                errors.add(field.label + ": ścieżka leży w lokalizacji systemowej (" + protectedPath
                        + ") i jest niedozwolona");
                return;
            }
        }
    }

    /**
     * Reports how {@code subject} overlaps {@code other}. When {@code forbidInside} is true, lying inside
     * {@code other} is also an error; otherwise only equal/contain are.
     */
    private void checkOverlap(List<String> errors, Field subject, Path subjectRaw, Field other, Path otherRaw,
                              boolean forbidInside) {
        if (!subjectRaw.isAbsolute() || !otherRaw.isAbsolute()) {
            return; // relative paths are already reported; comparing them would be meaningless
        }
        Path a = clean(subjectRaw);
        Path b = clean(otherRaw);
        if (a.equals(b)) {
            errors.add(subject.label + " nie może być tym samym folderem co " + other.nominative);
        } else if (b.startsWith(a)) {
            errors.add(subject.label + " nie może zawierać " + other.genitive);
        } else if (forbidInside && a.startsWith(b)) {
            errors.add(subject.label + " nie może leżeć w " + other.locative);
        }
    }

    /** Returns true when the folder exists (or the path is relative, already reported). */
    private static boolean checkExists(List<String> errors, Field field, Path raw) {
        if (!raw.isAbsolute()) {
            return false;
        }
        if (!Files.isDirectory(clean(raw))) {
            errors.add(field.label + ": folder nie istnieje (" + clean(raw) + ")");
            return false;
        }
        return true;
    }

    private static Path clean(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
