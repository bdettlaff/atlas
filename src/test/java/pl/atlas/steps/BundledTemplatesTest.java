package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.settings.StationPaths;

class BundledTemplatesTest {

    @TempDir
    Path root;

    private BundledTemplates bundled;
    private Path templates;

    @BeforeEach
    void setUp() throws IOException {
        bundled = BundledTemplates.fromClasspath();
        templates = root.resolve("AtlasSzablony");
    }

    private static byte[] resource(String path) throws IOException {
        try (InputStream in = BundledTemplates.class.getResourceAsStream("/atlas-templates/" + path)) {
            assertTrue(in != null, "missing resource " + path);
            return in.readAllBytes();
        }
    }

    /** Relative paths of all regular files below {@code dir}, with '/' separators. */
    private static Set<String> files(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile)
                    .map(p -> dir.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toSet());
        }
    }

    private static Set<String> unitFiles(BundledTemplates bundled, String unit) {
        return bundled.files().stream()
                .filter(f -> f.startsWith(unit + "/"))
                .map(f -> f.substring(unit.length() + 1))
                .collect(Collectors.toSet());
    }

    @Test
    void everyIndexedFileIsBundledAndBelongsToATemplate() throws IOException {
        assertFalse(bundled.files().isEmpty());
        for (String file : bundled.files()) {
            assertTrue(BundledTemplates.UNITS.stream().anyMatch(unit -> file.startsWith(unit + "/")), file);
            resource(file);
        }
        // The build copies the JavaFX jars; a missing copy would ship a JavaFX template that does not compile
        assertEquals(4, unitFiles(bundled, "desktopowa/javafx").stream().filter(f -> f.startsWith("lib/")).count());
        assertTrue(unitFiles(bundled, "desktopowa/swing").contains("src/Main.java"));
        assertTrue(unitFiles(bundled, "konsolowa").contains("konsola.iml"));
        // The build installs node_modules from the committed lock and fetches Bootstrap's dist
        assertTrue(unitFiles(bundled, "webowa").containsAll(Set.of("package.json", "package-lock.json", ".gitignore",
                "node_modules/vite/package.json", "node_modules/react/package.json")));
        assertTrue(unitFiles(bundled, "bootstrap").containsAll(Set.of(
                "bootstrap-5.3.9-dist/css/bootstrap.min.css", "bootstrap-5.3.9-dist/js/bootstrap.bundle.min.js")));
        assertFalse(bundled.files().stream().anyMatch(f -> f.endsWith(".DS_Store")));
        // Java Android project without Kotlin (students write Java) and without local.properties (Studio writes it)
        assertTrue(unitFiles(bundled, "mobilna").containsAll(Set.of(
                "app/src/main/java/com/example/mobile/MainActivity.java", "gradle/wrapper/gradle-wrapper.jar",
                "gradlew.bat", "settings.gradle.kts")));
        assertFalse(unitFiles(bundled, "mobilna").stream()
                .anyMatch(f -> f.endsWith(".kt") || f.endsWith("local.properties")));
    }

    @Test
    void installsEveryTemplateAndSubfolderIntoMissingRoot() throws IOException {
        BundledTemplates.Result result = bundled.install(templates);

        assertEquals(List.of("konsolowa", "desktopowa\\javafx", "desktopowa\\swing", "mobilna", "webowa",
                "bootstrap"), result.installed());
        assertEquals(List.of(), result.errors());
        for (String sub : StationPaths.TEMPLATE_SUBFOLDERS) {
            assertTrue(Files.isDirectory(templates.resolve(sub)), sub);
        }
        for (String unit : BundledTemplates.UNITS) {
            Path dir = templates.resolve(unit);
            assertEquals(unitFiles(bundled, unit), files(dir), unit);
            for (String file : unitFiles(bundled, unit)) {
                assertArrayEquals(resource(unit + "/" + file), Files.readAllBytes(dir.resolve(file)), file);
            }
            assertFalse(Files.exists(dir.resolveSibling(dir.getFileName() + ProjectCreateStep.NEW_SUFFIX)));
        }
        assertTrue(Files.isRegularFile(templates.resolve("webowa").resolve("node_modules").resolve("vite")
                .resolve("package.json")));
        assertTrue(Files.isRegularFile(templates.resolve("bootstrap").resolve("bootstrap-5.3.9-dist").resolve("css")
                .resolve("bootstrap.min.css")));
    }

    @Test
    void secondRunInstallsNothing() throws IOException {
        bundled.install(templates);

        BundledTemplates.Result again = bundled.install(templates);

        assertEquals(List.of(), again.installed());
        assertEquals(List.of(), again.errors());
    }

    @Test
    void teachersTemplateIsNeverTouched() throws IOException {
        Path console = Files.createDirectories(templates.resolve("konsolowa"));
        Files.writeString(console.resolve("notatka.txt"), "moje");

        BundledTemplates.Result result = bundled.install(templates);

        assertEquals(List.of("desktopowa\\javafx", "desktopowa\\swing", "mobilna", "webowa", "bootstrap"),
                result.installed());
        assertEquals(Set.of("notatka.txt"), files(console));
        assertEquals("moje", Files.readString(console.resolve("notatka.txt")));
    }

    @Test
    void templateWithOnlyEmptyFoldersIsFilled() throws IOException {
        Path swing = Files.createDirectories(templates.resolve("desktopowa").resolve("swing").resolve("src"));

        bundled.install(templates);

        assertEquals(unitFiles(bundled, "desktopowa/swing"), files(swing.getParent()));
    }

    @Test
    void oldFlatDesktopTemplateGetsTheToolkitFolders() throws IOException {
        Path desktop = Files.createDirectories(templates.resolve("desktopowa"));
        Files.writeString(desktop.resolve("stary.txt"), "x");

        BundledTemplates.Result result = bundled.install(templates);

        assertTrue(result.installed().contains("desktopowa\\javafx"));
        assertTrue(result.installed().contains("desktopowa\\swing"));
        assertEquals("x", Files.readString(desktop.resolve("stary.txt")));
    }

    @Test
    void leftoverFreshCopyIsReplaced() throws IOException {
        Path leftover = Files.createDirectories(templates.resolve("konsolowa" + ProjectCreateStep.NEW_SUFFIX));
        Files.writeString(leftover.resolve("smiec.txt"), "x");

        bundled.install(templates);

        assertFalse(Files.exists(leftover));
        assertEquals(unitFiles(bundled, "konsolowa"), files(templates.resolve("konsolowa")));
    }

    @Test
    void rootThatIsAJunctionIsRefusedAndItsTargetUntouched() throws Exception {
        Path outside = Files.createDirectories(root.resolve("gdzies"));
        Path link = SafeFilesTest.junction(templates, outside);
        try {
            BundledTemplates.Result result = bundled.install(link);

            assertEquals(List.of(), result.installed());
            assertEquals(1, result.errors().size());
            assertTrue(result.errors().get(0).contains("dowiązaniem"), result.errors().get(0));
            assertEquals(Set.of(), files(outside));
            try (Stream<Path> entries = Files.list(outside)) {
                assertEquals(0, entries.count());
            }
        } finally {
            Files.delete(link); // removes only the junction
        }
    }

    @Test
    void templateThatIsAJunctionIsSkipped() throws Exception {
        Path outside = Files.createDirectories(root.resolve("gdzies"));
        Files.createDirectories(templates);
        Path link = SafeFilesTest.junction(templates.resolve("konsolowa"), outside);
        try {
            BundledTemplates.Result result = bundled.install(templates);

            assertFalse(result.installed().contains("konsolowa"));
            assertTrue(result.errors().stream().anyMatch(e -> e.contains("konsolowa")), result.errors().toString());
            assertTrue(Files.exists(link, LinkOption.NOFOLLOW_LINKS));
            try (Stream<Path> entries = Files.list(outside)) {
                assertEquals(0, entries.count());
            }
        } finally {
            Files.delete(link); // removes only the junction
        }
    }
}
