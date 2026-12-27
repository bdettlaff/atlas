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
 * the mobile template (a Java Android project, FR-009), the web template (Vite + React with its
 * {@code node_modules}) and the local Bootstrap, listed in
 * {@code /atlas-templates/index.txt}. The build produces the JavaFX jars, {@code node_modules}, the Bootstrap files and
 * the index. {@link #install}
 * puts every bundled template into the templates folder where it is missing or holds no regular file, and creates
 * the template subfolders the settings require; a template with any file is the teacher's and is never touched.
 * <p>
 * The caller checks the templates path against the settings rules first. Nothing is written through a link: a root,
 * subfolder or template that is a link is reported and skipped. A template is written into {@code <name>.atlas-nowy}
 * and then moved into place, so an interrupted run leaves only that sibling, which the next run deletes first.
 */
public final class BundledTemplates {

    /** Templates installed as a whole, relative to the templates folder. */
    static final List<String> UNITS =
            List.of("konsolowa", "desktopowa/javafx", "desktopowa/swing", "mobilna", "webowa", "bootstrap");

    private static final String RESOURCE_ROOT = "/atlas-templates/";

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
            try {
                if (SafeFiles.isLink(target.getParent()) || SafeFiles.isLink(target)) {
                    errors.add("Szablon „" + label + "” jest dowiązaniem — pominięto");
                    continue;
                }
                if (Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS) && SafeFiles.containsRegularFile(target)) {
                    continue; // the teacher's template
                }
                installUnit(unit, target);
                installed.add(label);
            } catch (IOException e) {
                errors.add("Nie udało się zainstalować szablonu „" + label + "” (" + reasonOf(e) + ")");
            }
        }
        return new Result(installed, errors);
    }

    private void installUnit(String unit, Path target) throws IOException {
        Path fresh = target.resolveSibling(target.getFileName() + ProjectCreateStep.NEW_SUFFIX);
        SafeFiles.deleteTree(fresh);
        try {
            Files.createDirectories(fresh);
            String prefix = unit + "/";
            for (String file : files) {
                if (!file.startsWith(prefix)) {
                    continue;
                }
                Path out = fresh.resolve(file.substring(prefix.length()));
                Files.createDirectories(out.getParent());
                try (InputStream in = opener.open(file)) {
                    Files.copy(in, out);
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

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
