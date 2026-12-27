package pl.atlas.steps;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import pl.atlas.settings.StationPaths;

/**
 * Templates shipped inside Atlas (FR-022, FR-023): the console template, the desktop templates for JavaFX and Swing,
 * the mobile template (a Java Android project, FR-009), the web frontend template (Vite + React with its
 * {@code node_modules}), the web backend templates (FR-025: Node.js with its {@code node_modules}, Django with the
 * wheels in {@code python-offline}) and the local Bootstrap, listed in
 * {@code /atlas-templates/index.txt}. The build produces the JavaFX jars, {@code node_modules}, the Bootstrap files and
 * the index. {@link #install}
 * puts every bundled template into the templates folder where it is missing or holds no regular file, and creates
 * the template subfolders the settings require; a template with any file is the teacher's and is never touched.
 * <p>
 * Stations have no internet at all, so the Android template builds from {@code android-offline} (a local Maven
 * repository and the Gradle distribution, made by {@code tools/prepare_android_offline.py}): when {@code mobilna} is
 * written, its placeholders are replaced with the {@code file:} URIs of that bundle in this templates folder.
 * <p>
 * The caller checks the templates path against the settings rules first. Nothing is written through a link: a root,
 * subfolder or template that is a link is reported and skipped. A template is written into {@code <name>.atlas-nowy}
 * and then moved into place, so an interrupted run leaves only that sibling, which the next run deletes first.
 */
public final class BundledTemplates {

    /** Templates installed as a whole, relative to the templates folder. */
    static final List<String> UNITS = List.of("konsolowa", "desktopowa/javafx", "desktopowa/swing", "android-offline",
            "mobilna", "webowa", "webowa-backend/node", "webowa-backend/django", "python-offline", "bootstrap");

    private static final String RESOURCE_ROOT = "/atlas-templates/";

    /** Offline Android bundle: local Maven repository and Gradle distribution (FR-009). */
    static final String ANDROID_OFFLINE = "android-offline";
    /** Gradle distribution in the bundle; the version matches the template's wrapper and the preparation script. */
    static final String GRADLE_DIST = "gradle-8.13-bin.zip";
    static final String ANDROID_REPO_PLACEHOLDER = "@ATLAS_ANDROID_REPO@";
    static final String GRADLE_DIST_PLACEHOLDER = "@ATLAS_GRADLE_DIST@";

    /** Text files of the Android template that carry the placeholders. */
    private static final List<String> ANDROID_PLACEHOLDER_FILES =
            List.of("mobilna/settings.gradle.kts", "mobilna/gradle/wrapper/gradle-wrapper.properties");

    /** Opens a bundled file by its path relative to the resource root. */
    interface Opener {
        InputStream open(String path) throws IOException;
    }

    /** What one run did: templates installed and problems met (Polish messages). */
    public record Result(List<String> installed, List<String> errors) {
        public Result {
            installed = List.copyOf(installed);
            errors = List.copyOf(errors);
        }
    }

    private final List<String> files;
    private final Opener opener;

    BundledTemplates(List<String> files, Opener opener) {
        this.files = List.copyOf(files);
        this.opener = Objects.requireNonNull(opener, "opener");
    }

    /** The templates bundled with this build. */
    public static BundledTemplates fromClasspath() throws IOException {
        Opener opener = path -> {
            InputStream in = BundledTemplates.class.getResourceAsStream(RESOURCE_ROOT + path);
            if (in == null) {
                throw new IOException("Brak wbudowanego pliku szablonu " + path);
            }
            return in;
        };
        List<String> files = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(opener.open("index.txt"), StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (!line.isBlank()) {
                    files.add(line.strip());
                }
            }
        }
        return new BundledTemplates(files, opener);
    }

    /** Bundled file paths, relative to the resource root. */
    List<String> files() {
        return files;
    }

    /** Installs the missing templates into {@code templatesRoot}, creating it when needed. */
    public Result install(Path templatesRoot) {
        Objects.requireNonNull(templatesRoot, "templatesRoot");
        List<String> installed = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Path realRoot;
        try {
            if (SafeFiles.isLink(templatesRoot)) {
                errors.add("Folder szablonów jest dowiązaniem — nic nie zainstalowano (" + templatesRoot + ")");
                return new Result(installed, errors);
            }
            Files.createDirectories(templatesRoot);
            realRoot = SafeFiles.realDirectoryUnlessLink(templatesRoot).orElse(null);
        } catch (IOException e) {
            errors.add("Nie można utworzyć folderu szablonów (" + reasonOf(e) + ")");
            return new Result(installed, errors);
        }
        if (realRoot == null) {
            errors.add("Folder szablonów jest dowiązaniem — nic nie zainstalowano (" + templatesRoot + ")");
            return new Result(installed, errors);
        }

        for (String sub : StationPaths.TEMPLATE_SUBFOLDERS) {
            Path dir = realRoot.resolve(sub);
            try {
                if (SafeFiles.isLink(dir)) {
                    errors.add("Podfolder szablonów „" + sub + "” jest dowiązaniem — pominięto");
                } else {
                    Files.createDirectories(dir);
                }
            } catch (IOException e) {
                errors.add("Nie można utworzyć podfolderu szablonów „" + sub + "” (" + reasonOf(e) + ")");
            }
        }

        for (String unit : UNITS) {
            String label = unit.replace('/', '\\');
            Path target = realRoot.resolve(unit);
            if (unitFiles(unit).isEmpty()) {
                continue; // nothing of it is bundled
            }
            try {
                if (SafeFiles.isLink(target.getParent()) || SafeFiles.isLink(target)) {
                    errors.add("Szablon „" + label + "” jest dowiązaniem — pominięto");
                    continue;
                }
                if (Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS) && SafeFiles.containsRegularFile(target)) {
                    continue; // the teacher's template
                }
                installUnit(unit, target, realRoot);
                installed.add(label);
            } catch (IOException e) {
                errors.add("Nie udało się zainstalować szablonu „" + label + "” (" + reasonOf(e) + ")");
            }
        }
        return new Result(installed, errors);
    }

    /** Bundled files of {@code unit}. */
    private List<String> unitFiles(String unit) {
        String prefix = unit + "/";
        return files.stream().filter(file -> file.startsWith(prefix)).toList();
    }

    private void installUnit(String unit, Path target, Path realRoot) throws IOException {
        Path fresh = target.resolveSibling(target.getFileName() + ProjectCreateStep.NEW_SUFFIX);
        SafeFiles.deleteTree(fresh);
        try {
            Files.createDirectories(fresh);
            for (String file : unitFiles(unit)) {
                Path out = fresh.resolve(file.substring(unit.length() + 1));
                Files.createDirectories(out.getParent());
                try (InputStream in = opener.open(file)) {
                    if (ANDROID_PLACEHOLDER_FILES.contains(file)) {
                        Files.writeString(out, withAndroidOffline(
                                new String(in.readAllBytes(), StandardCharsets.UTF_8), realRoot),
                                StandardCharsets.UTF_8);
                    } else {
                        Files.copy(in, out);
                    }
                }
            }
            // Only an empty folder (no regular file, checked by the caller) can be in the way
            SafeFiles.deleteTree(target);
            Files.move(fresh, target);
        } catch (IOException e) {
            try {
                SafeFiles.deleteTree(fresh);
            } catch (IOException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
    }

    /** {@code text} with the Android placeholders replaced by the offline bundle's URIs below {@code realRoot}. */
    private static String withAndroidOffline(String text, Path realRoot) {
        Path bundle = realRoot.resolve(ANDROID_OFFLINE);
        return text.replace(ANDROID_REPO_PLACEHOLDER, bundle.resolve("repo").toUri().toString())
                .replace(GRADLE_DIST_PLACEHOLDER, bundle.resolve(GRADLE_DIST).toUri().toString());
    }

    /** These templates without {@code unit} (tests: skip the large Android bundle). */
    BundledTemplates without(String unit) {
        String prefix = unit + "/";
        return new BundledTemplates(files.stream().filter(file -> !file.startsWith(prefix)).toList(), opener);
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
