package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.StationPaths;

class ProjectDeleteStepTest {

    @TempDir
    Path root;

    private Path xampp;
    private Path templates;
    private Path screenshots;
    private Path working;
    private final ProjectDeleteStep step = new ProjectDeleteStep();

    @BeforeEach
    void setUp() throws IOException {
        xampp = Files.createDirectories(root.resolve("xampp"));
        templates = Files.createDirectories(root.resolve("AtlasSzablony"));
        screenshots = Files.createDirectories(root.resolve("screeny"));
        working = Files.createDirectories(root.resolve("Desktop"));
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private void run(Inf04Part part) throws Exception {
        run(part, working, ProjectNames.defaults());
    }

    private void run(Inf04Part part, Path workingPath, ProjectNames names) throws Exception {
        step.run(PreparationStep.projectDelete(part),
                new StationPaths(xampp, screenshots, templates, workingPath, names));
    }

    /** Relative paths of all files and directories below {@code dir}, with '/' separators. */
    private static Set<String> listing(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(p -> !p.equals(dir))
                    .map(p -> dir.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toSet());
        }
    }

    /** A folder outside every configured folder, with one file. */
    private Path outsideWithFile() throws IOException {
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie usuwac");
        return outside;
    }

    @Test
    void projectWithFilesNestedFoldersReadOnlyFileAndDeepTreeIsDeletedOthersIntact() throws Exception {
        Path project = working.resolve("konsola");
        write(project.resolve("Program.cs"), "class Program {}");
        write(project.resolve(".git").resolve("objects").resolve("ab").resolve("cdef"), "blob");
        Path readOnly = write(project.resolve("tylko-odczyt.txt"), "ro");
        DosFileAttributeView dos = Files.getFileAttributeView(readOnly, DosFileAttributeView.class);
        Assumptions.assumeTrue(dos != null, "DOS attributes not available");
        dos.setReadOnly(true);
        // A node_modules-like tree deep enough to pass the 260-character Windows path limit
        Path deep = project;
        while (deep.toString().length() < 300) {
            deep = deep.resolve("node_modules").resolve("pakiet");
        }
        write(deep.resolve("index.js"), "module.exports = {}");
        Path web = write(working.resolve("web").resolve("index.html"), "<html>");
        Path bootstrap = write(working.resolve("bootstrap").resolve("bootstrap.css"), "css");

        run(Inf04Part.CONSOLE);

        assertFalse(Files.exists(project, LinkOption.NOFOLLOW_LINKS));
        assertEquals("<html>", Files.readString(web));
        assertEquals("css", Files.readString(bootstrap));
    }

    @Test
    void missingProjectFolderIsOk() throws Exception {
        write(working.resolve("web").resolve("index.html"), "<html>");

        run(Inf04Part.CONSOLE);

        assertEquals(Set.of("web", "web/index.html"), listing(working));
    }

    @Test
    void missingWorkingFolderIsOk() throws Exception {
        Files.delete(working);

        run(Inf04Part.CONSOLE);

        assertFalse(Files.exists(working));
    }

    @Test
    void leftoverOfInterruptedCreateIsRemovedWithProject() throws Exception {
        write(working.resolve("konsola").resolve("Main.java"), "class Main {}");
        write(working.resolve("konsola.atlas-nowy").resolve("src").resolve("Main.java"), "stare");
        write(working.resolve("web").resolve("index.html"), "<html>");

        run(Inf04Part.CONSOLE);

        assertEquals(Set.of("web", "web/index.html"), listing(working));
    }

    @Test
    void leftoverOfInterruptedCreateIsRemovedWhenProjectIsMissing() throws Exception {
        write(working.resolve("konsola.atlas-nowy").resolve("Main.java"), "stare");
        write(working.resolve("web").resolve("index.html"), "<html>");

        run(Inf04Part.CONSOLE);

        assertEquals(Set.of("web", "web/index.html"), listing(working));
    }

    @Test
    void leftoverThatIsJunctionIsRemovedAsEntryAndTargetIntact() throws Exception {
        Path outside = outsideWithFile();
        Path link = SafeFilesTest.junction(working.resolve("web.atlas-nowy"), outside);

        run(Inf04Part.WEB);

        assertFalse(Files.exists(link, LinkOption.NOFOLLOW_LINKS));
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void customNameIsUsed() throws Exception {
        write(working.resolve("aplikacja-webowa").resolve("index.html"), "<html>");
        Path defaultNamed = write(working.resolve("web").resolve("index.html"), "inny");

        run(Inf04Part.WEB, working, ProjectNames.defaults().with(Inf04Part.WEB, "aplikacja-webowa"));

        assertFalse(Files.exists(working.resolve("aplikacja-webowa"), LinkOption.NOFOLLOW_LINKS));
        assertEquals("inny", Files.readString(defaultNamed));
    }

    @Test
    void projectFolderThatIsJunctionIsRemovedAsEntryAndTargetIntact() throws Exception {
        Path outside = outsideWithFile();
        Path link = SafeFilesTest.junction(working.resolve("web"), outside);

        run(Inf04Part.WEB);

        assertFalse(Files.exists(link, LinkOption.NOFOLLOW_LINKS));
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void junctionInsideProjectIsRemovedAsEntryAndTargetIntact() throws Exception {
        Path outside = outsideWithFile();
        Path project = working.resolve("web");
        write(project.resolve("index.html"), "<html>");
        SafeFilesTest.junction(Files.createDirectories(project.resolve("src")).resolve("skrot"), outside);

        run(Inf04Part.WEB);

        assertFalse(Files.exists(project, LinkOption.NOFOLLOW_LINKS));
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void projectWhoseRealPathIsInsideTemplatesIsErrorAndNothingDeleted() throws Exception {
        // A junction planted after validation on the path to the working folder redirects it into the templates
        Path canary = write(templates.resolve("Desktop").resolve("web").resolve("szablon.txt"), "szablon");
        Path alias = SafeFilesTest.junction(root.resolve("alias"), templates);

        Exception e;
        try {
            e = assertThrows(Exception.class,
                    () -> run(Inf04Part.WEB, alias.resolve("Desktop"), ProjectNames.defaults()));
        } finally {
            Files.delete(alias); // removes only the junction
        }

        assertTrue(e.getMessage().startsWith(
                "Folder projektu „web” nakłada się na folder szablonów — nic nie usunięto ("), e.getMessage());
        assertEquals("szablon", Files.readString(canary));
    }

    @Test
    void projectInsideXamppIsErrorAndNothingDeleted() throws Exception {
        Path canary = write(xampp.resolve("htdocs").resolve("web").resolve("index.php"), "php");

        Exception e = assertThrows(Exception.class,
                () -> run(Inf04Part.WEB, xampp.resolve("htdocs"), ProjectNames.defaults()));

        assertTrue(e.getMessage().startsWith(
                "Folder projektu „web” nakłada się na folder XAMPP — nic nie usunięto ("), e.getMessage());
        assertEquals("php", Files.readString(canary));
    }

    @Test
    void projectEqualToScreenshotsIsErrorAndNothingDeleted() throws Exception {
        Path canary = write(screenshots.resolve("screen.png"), "png");

        Exception e = assertThrows(Exception.class,
                () -> run(Inf04Part.WEB, root, ProjectNames.defaults().with(Inf04Part.WEB, "screeny")));

        assertTrue(e.getMessage().startsWith(
                "Folder projektu „screeny” nakłada się na folder ze screenami — nic nie usunięto ("), e.getMessage());
        assertEquals("png", Files.readString(canary));
    }

    @Test
    void projectNamedBootstrapIsErrorAndNothingDeleted() throws Exception {
        Path canary = write(working.resolve("bootstrap").resolve("bootstrap.css"), "css");

        for (String name : new String[] {"bootstrap", "Bootstrap"}) {
            Exception e = assertThrows(Exception.class,
                    () -> run(Inf04Part.WEB, working, ProjectNames.defaults().with(Inf04Part.WEB, name)));

            assertEquals("Nieprawidłowa nazwa projektu „" + name + "” — nic nie usunięto", e.getMessage());
        }
        assertEquals("css", Files.readString(canary));
    }

    @Test
    void invalidNamesAreErrorAndNothingDeleted() throws Exception {
        Path canary = write(working.resolve("praca-ucznia.html"), "<html>");
        Path elsewhere = write(root.resolve("inny").resolve("wazne.txt"), "nie usuwac");
        Path rootCanary = write(root.resolve("obok.txt"), "obok");

        for (String name : new String[] {"", "..", elsewhere.getParent().toString(), "CON", "a/b"}) {
            Exception e = assertThrows(Exception.class,
                    () -> run(Inf04Part.WEB, working, ProjectNames.defaults().with(Inf04Part.WEB, name)));

            assertEquals("Nieprawidłowa nazwa projektu „" + name + "” — nic nie usunięto", e.getMessage());
        }
        assertEquals("<html>", Files.readString(canary));
        assertEquals("nie usuwac", Files.readString(elsewhere));
        assertEquals("obok", Files.readString(rootCanary));
    }

    @Test
    void workingFolderThatIsJunctionIsErrorAndTargetIntact() throws Exception {
        // An unprotected folder holding a "web" project; the working folder is swapped for a junction to it
        Path unprotected = Files.createDirectories(root.resolve("niechroniony"));
        Path canary = write(unprotected.resolve("web").resolve("wazne.txt"), "nie usuwac");
        Files.delete(working);
        Path link = SafeFilesTest.junction(working, unprotected);

        Exception e;
        try {
            e = assertThrows(Exception.class, () -> run(Inf04Part.WEB));
        } finally {
            Files.delete(link); // removes only the junction
        }

        assertEquals("Folder roboczy jest dowiązaniem — nic nie usunięto (" + link + ")", e.getMessage());
        assertEquals("nie usuwac", Files.readString(canary));
        assertEquals(Set.of("web", "web/wazne.txt"), listing(unprotected));
    }

    @Test
    void lockedFileIsErrorNamingProjectAndRerunConverges() throws Exception {
        Path project = working.resolve("web");
        Path locked = write(project.resolve("otwarty.js"), "otwarty");

        Exception e;
        // java.io streams open without FILE_SHARE_DELETE, like most editors; that blocks deleting the file
        try (InputStream in = new FileInputStream(locked.toFile())) {
            e = assertThrows(Exception.class, () -> run(Inf04Part.WEB));
        }

        assertTrue(e.getMessage().startsWith("Nie usunięto projektu „web” — zamknij programy, które mogą go używać ("
                + "otwarty.js: "), e.getMessage());
        assertFalse(e.getMessage().contains(locked.toString()), e.getMessage()); // the reason does not repeat the path
        assertEquals("otwarty", Files.readString(locked));

        run(Inf04Part.WEB);

        assertFalse(Files.exists(project, LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void fileAtProjectPathIsError() throws IOException {
        Path file = write(working.resolve("web"), "to nie folder");

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.WEB));

        assertEquals("Folder projektu „web” nie jest folderem (" + working.toRealPath().resolve("web") + ")",
                e.getMessage());
        assertEquals("to nie folder", Files.readString(file));
    }

    @Test
    void stepWithoutPartIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> step.run(PreparationStep.SCREENSHOTS_CLEAN,
                new StationPaths(xampp, screenshots, templates, working)));
    }

    @Test
    void everyTechnologyFolderOfThePartIsDeleted() throws Exception {
        for (String folder : java.util.List.of("backend", "backend-node", "backend-django", "backend-node.atlas-nowy")) {
            write(working.resolve(folder).resolve("plik.txt"), "x");
        }
        write(working.resolve("web").resolve("plik.txt"), "x");

        run(Inf04Part.WEB_BACKEND);

        assertEquals(Set.of("web", "web/plik.txt"), listing(working));
    }
}
