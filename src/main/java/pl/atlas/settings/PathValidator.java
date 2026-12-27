package pl.atlas.settings;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import pl.atlas.preparation.Inf04Part;

/**
 * The single source of the path rules: absolute paths only, no system locations, no overlaps between
 * folders, and XAMPP/templates must exist. Returns Polish messages for the UI.
 *
 * <p>Comparison runs on normalized absolute paths; on Windows {@link Path#equals} and {@link Path#startsWith}
 * are case-insensitive. Because Windows strips trailing dots, expands 8.3 short names and follows junctions when
 * it opens a path, every system and overlap rule runs on two forms (impl-review F1): the text form and the
 * canonical form (real path of the deepest existing ancestor plus the remaining elements). Element names that
 * Windows would rewrite are rejected outright. Messages are ordered per field (XAMPP, screenshots, templates,
 * working), and within a field: system → overlap → existence; duplicates are reported once. Each overlap pair
 * is reported once, under the field it restricts. Project name messages follow the path messages (see
 * {@link #checkNames}).
 */
public final class PathValidator {

    /** UNC hosts that address this computer itself. */
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "127.0.0.1", "::1", ".", "?");

    /** Folder owned by the bootstrap step (FR-015) inside the working folder. */
    private static final String BOOTSTRAP = "bootstrap";

    /** Display names of the configured folders, with the Polish case forms the messages need. */
    private enum Field {
        XAMPP("Folder XAMPP", "folder XAMPP", "folderze XAMPP", "folderu XAMPP", "folderem XAMPP"),
        SCREENSHOTS("Folder ze screenami", "folder ze screenami", "folderze ze screenami", "folderu ze screenami",
                "folderem ze screenami"),
        TEMPLATES("Folder szablonów", "folder szablonów", "folderze szablonów", "folderu szablonów",
                "folderem szablonów"),
        WORKING("Folder roboczy", "folder roboczy", "folderze roboczym", "folderu roboczego", "folderem roboczym");

        final String label;
        final String nominative;
        final String locative;
        final String genitive;
        final String instrumental;

        Field(String label, String nominative, String locative, String genitive, String instrumental) {
            this.label = label;
            this.nominative = nominative;
            this.locative = locative;
            this.genitive = genitive;
            this.instrumental = instrumental;
        }
    }

    /** Text and canonical form of an absolute path. */
    private record Forms(Path text, Path canonical) {
        List<Path> both() {
            return text.equals(canonical) ? List.of(text) : List.of(text, canonical);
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
        Forms xampp = forms(paths.xampp());
        Forms screenshots = forms(paths.screenshots());
        Forms templates = forms(paths.templates());
        Forms working = forms(paths.working());

        // XAMPP and templates must not overlap anything; screenshots may lie inside working, but not equal/contain it.
        checkField(errors, Field.XAMPP, paths.xampp(), xampp);
        checkOverlap(errors, Field.XAMPP, xampp, Field.SCREENSHOTS, screenshots, true);
        checkOverlap(errors, Field.XAMPP, xampp, Field.TEMPLATES, templates, true);
        checkOverlap(errors, Field.XAMPP, xampp, Field.WORKING, working, true);
        checkExists(errors, Field.XAMPP, paths.xampp());

        checkField(errors, Field.SCREENSHOTS, paths.screenshots(), screenshots);
        checkOverlap(errors, Field.SCREENSHOTS, screenshots, Field.WORKING, working, false);

        checkField(errors, Field.TEMPLATES, paths.templates(), templates);
        checkOverlap(errors, Field.TEMPLATES, templates, Field.SCREENSHOTS, screenshots, true);
        checkOverlap(errors, Field.TEMPLATES, templates, Field.WORKING, working, true);
        if (checkExists(errors, Field.TEMPLATES, paths.templates())) {
            Path templatesPath = clean(paths.templates());
            for (String sub : StationPaths.TEMPLATE_SUBFOLDERS) {
                if (!Files.isDirectory(templatesPath.resolve(sub))) {
                    errors.add(Field.TEMPLATES.label + ": brak podfolderu „" + sub + "”");
                }
            }
        }

        checkField(errors, Field.WORKING, paths.working(), working);

        checkNames(errors, paths, xampp, screenshots, templates, working);
        return List.copyOf(new LinkedHashSet<>(errors));
    }

    /**
     * Empty when the templates folder may be created and filled (FR-022): the templates rules of {@link #validate}
     * (absolute, no system location, no overlap with the other folders) without requiring the folder or its
     * subfolders to exist; otherwise every violated rule as a Polish message.
     */
    public List<String> validateTemplatesLocation(StationPaths paths) {
        Objects.requireNonNull(paths, "paths");
        List<String> errors = new ArrayList<>();
        Forms xampp = forms(paths.xampp());
        Forms screenshots = forms(paths.screenshots());
        Forms templates = forms(paths.templates());
        Forms working = forms(paths.working());
        checkField(errors, Field.TEMPLATES, paths.templates(), templates);
        checkOverlap(errors, Field.XAMPP, xampp, Field.TEMPLATES, templates, true);
        checkOverlap(errors, Field.TEMPLATES, templates, Field.SCREENSHOTS, screenshots, true);
        checkOverlap(errors, Field.TEMPLATES, templates, Field.WORKING, working, true);
        return List.copyOf(new LinkedHashSet<>(errors));
    }

    /**
     * Project name rules, per part in {@link Inf04Part} order: required; allowed characters (Windows reserved
     * device names included); unique ignoring case; not {@code bootstrap}; {@code <working>\<name>} must neither
     * equal, contain nor lie inside XAMPP, screenshots or templates (text and canonical forms, like the folder
     * rules), so that deleting or creating a project folder can never touch another configured folder. Its real
     * location must be exactly {@code <real working>\<name>} — an existing link (junction) there pointing elsewhere is
     * rejected — and must not break the system-location rules.
     */
    private void checkNames(List<String> errors, StationPaths paths, Forms xampp, Forms screenshots,
                            Forms templates, Forms working) {
        List<Inf04Part> accepted = new ArrayList<>();
        for (Inf04Part part : Inf04Part.values()) {
            String name = paths.names().forPart(part);
            String prefix = "Nazwa projektu (część " + part.displayName() + "): ";
            if (name.isBlank()) {
                errors.add(prefix + "nazwa jest wymagana");
                continue;
            }
            if (!ProjectNames.isValidName(name)) {
                errors.add(prefix + "dozwolone litery, cyfry, „_” i „-”, na początku litera, do 50 znaków");
                continue;
            }
            // Folders of several technologies (FR-025) take part in the comparison too
            for (Inf04Part earlier : accepted) {
                if (clashes(paths.names().folders(earlier), paths.names().folders(part))) {
                    errors.add(prefix + "taka sama jak dla części „" + earlier.displayName() + "”");
                    break;
                }
            }
            accepted.add(part);
            if (name.equalsIgnoreCase(BOOTSTRAP)) {
                errors.add(prefix + "zarezerwowana dla folderu „" + BOOTSTRAP + "”");
            }
            if (working != null) { // a relative working folder is already reported
                for (String folder : paths.names().folders(part)) {
                    Forms project = forms(paths.working().resolve(folder));
                    if (!project.canonical().equals(working.canonical().resolve(folder))) {
                        errors.add(prefix + "folder projektu jest dowiązaniem prowadzącym poza folder roboczy ("
                                + project.canonical() + ")");
                    }
                    systemViolation(project.canonical()).ifPresent(reason -> errors.add(prefix + "folder projektu: "
                            + reason));
                    checkProjectOverlap(errors, prefix, project, Field.XAMPP, xampp);
                    checkProjectOverlap(errors, prefix, project, Field.SCREENSHOTS, screenshots);
                    checkProjectOverlap(errors, prefix, project, Field.TEMPLATES, templates);
                }
            }
        }
    }

    /** Whether any folder of {@code a} equals any folder of {@code b}, ignoring case. */
    private static boolean clashes(List<String> a, List<String> b) {
        return a.stream().anyMatch(x -> b.stream().anyMatch(x::equalsIgnoreCase));
    }

    /** Reports when the project folder equals, contains or lies inside {@code other} (either form). */
    private static void checkProjectOverlap(List<String> errors, String prefix, Forms project, Field other,
                                            Forms otherForms) {
        if (otherForms == null) {
            return; // relative path, already reported
        }
        if (overlaps(project.text(), otherForms.text()) || overlaps(project.canonical(), otherForms.canonical())) {
            errors.add(prefix + "folder projektu pokrywa się z " + other.instrumental);
        }
    }

    private static boolean overlaps(Path a, Path b) {
        return a.startsWith(b) || b.startsWith(a);
    }

    /** Null for a relative path (reported by {@link #checkField}). */
    private Forms forms(Path raw) {
        if (!raw.isAbsolute()) {
            return null;
        }
        Path text = clean(raw);
        // A loopback/admin UNC path is rejected anyway; don't touch the network for it.
        return new Forms(text, isLocalUnc(text) ? text : canonical(text));
    }

    /** Absolute, syntactic, UNC and system-location rules; one system message at most per form. */
    private void checkField(List<String> errors, Field field, Path raw, Forms forms) {
        if (forms == null) {
            errors.add(field.label + ": ścieżka musi być bezwzględna (" + raw + ")");
            return;
        }
        Path path = forms.text();
        if (isLocalUnc(path)) {
            errors.add(field.label + ": ścieżka sieciowa do tego komputera lub udział administracyjny ($) "
                    + "jest niedozwolona");
            return;
        }
        if (path.getParent() == null) {
            errors.add(field.label + ": katalog główny dysku (" + path + ") jest niedozwolony");
            return;
        }
        for (Path element : path) {
            String name = element.toString();
            if (name.endsWith(".") || name.endsWith(" ") || name.contains("~")) {
                errors.add(field.label + ": nazwa „" + name
                        + "” jest niedozwolona (kropka/spacja na końcu lub znak ~)");
                break;
            }
        }
        for (Path form : forms.both()) {
            systemViolation(form).ifPresent(reason -> errors.add(field.label + ": " + reason));
        }
    }

    /** The first system rule {@code path} violates, as the message part after the field label. */
    private Optional<String> systemViolation(Path path) {
        if (path.getParent() == null) {
            return Optional.of("katalog główny dysku (" + path + ") jest niedozwolony");
        }
        for (Path protectedPath : locations.notEqualOrContain()) {
            if (protectedPath.equals(path)) {
                return Optional.of("ścieżka systemowa (" + protectedPath + ") jest niedozwolona");
            }
            if (protectedPath.startsWith(path)) {
                return Optional.of("ścieżka zawiera lokalizację systemową (" + protectedPath
                        + ") i jest niedozwolona");
            }
        }
        for (Path protectedPath : locations.notInside()) {
            if (path.startsWith(protectedPath)) {
                return Optional.of("ścieżka leży w lokalizacji systemowej (" + protectedPath
                        + ") i jest niedozwolona");
            }
        }
        for (Path profilesRoot : locations.profilesRoots()) {
            if (path.startsWith(profilesRoot) && !path.startsWith(locations.userProfile())) {
                return Optional.of("folder innego profilu użytkownika (" + path + ") jest niedozwolony");
            }
        }
        return Optional.empty();
    }

    /** A UNC path to this computer (loopback host or own name) or to an administrative ({@code $}) share. */
    private boolean isLocalUnc(Path path) {
        Path root = path.getRoot();
        String rootText = root == null ? "" : root.toString();
        if (!rootText.startsWith("\\\\")) {
            return false;
        }
        String[] parts = rootText.substring(2).split("\\\\");
        String host = parts.length > 0 ? parts[0].toLowerCase(Locale.ROOT) : "";
        String share = parts.length > 1 ? parts[1] : "";
        return LOOPBACK_HOSTS.contains(host)
                || (!locations.computerName().isEmpty() && host.equalsIgnoreCase(locations.computerName()))
                || share.endsWith("$");
    }

    /**
     * Reports how {@code subject} overlaps {@code other}, comparing text forms and canonical forms. When
     * {@code forbidInside} is true, lying inside {@code other} is also an error; otherwise only equal/contain are.
     */
    private void checkOverlap(List<String> errors, Field subject, Forms subjectForms, Field other, Forms otherForms,
                              boolean forbidInside) {
        if (subjectForms == null || otherForms == null) {
            return; // relative paths are already reported; comparing them would be meaningless
        }
        overlap(subject, subjectForms.text(), other, otherForms.text(), forbidInside).ifPresent(errors::add);
        overlap(subject, subjectForms.canonical(), other, otherForms.canonical(), forbidInside).ifPresent(errors::add);
    }

    private static Optional<String> overlap(Field subject, Path a, Field other, Path b, boolean forbidInside) {
        if (a.equals(b)) {
            return Optional.of(subject.label + " nie może być tym samym folderem co " + other.nominative);
        } else if (b.startsWith(a)) {
            return Optional.of(subject.label + " nie może zawierać " + other.genitive);
        } else if (forbidInside && a.startsWith(b)) {
            return Optional.of(subject.label + " nie może leżeć w " + other.locative);
        }
        return Optional.empty();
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

    /**
     * The path Windows actually opens: the real path of the deepest existing ancestor with the remaining
     * (non-existing) elements resolved on top. Falls back to {@code path} when the real path cannot be read.
     */
    private static Path canonical(Path path) {
        Path existing = path;
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            return path;
        }
        try {
            return existing.toRealPath().resolve(existing.relativize(path)).normalize();
        } catch (IOException | RuntimeException e) {
            return path;
        }
    }

    private static Path clean(Path path) {
        return path.toAbsolutePath().normalize();
    }
}
