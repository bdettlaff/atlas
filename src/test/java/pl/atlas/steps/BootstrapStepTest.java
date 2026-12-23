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
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.StationPaths;

class BootstrapStepTest {

    @TempDir
    Path root;

    private Path templates;
    private Path template;
    private Path working;
    private StationPaths paths;
    private final BootstrapStep step = new BootstrapStep();

    @BeforeEach
    void setUp() throws IOException {
        templates = Files.createDirectories(root.resolve("AtlasSzablony"));
        template = Files.createDirectories(templates.resolve("bootstrap"));
        working = root.resolve("Desktop");
        paths = new StationPaths(root.resolve("xampp"), working.resolve("screeny"), templates, working);
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private void fillTemplate() throws IOException {
        write(template.resolve("css").resolve("bootstrap.min.css"), "body{}");
        write(template.resolve("js").resolve("bootstrap.min.js"), "//js");
    }

    private void run() throws Exception {
        step.run(PreparationStep.BOOTSTRAP_RECREATE, paths);
    }

    /** Relative paths of all files and directories below {@code dir}, with '/' separators. */
    private static Set<String> listing(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(p -> !p.equals(dir))
                    .map(p -> dir.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toSet());
        }
    }

    private static final Set<String> TEMPLATE_LISTING =
            Set.of("css", "css/bootstrap.min.css", "js", "js/bootstrap.min.js");

    private void assertNoSiblings() {
        assertFalse(Files.exists(working.resolve("bootstrap.atlas-nowy"), LinkOption.NOFOLLOW_LINKS));
        assertFalse(Files.exists(working.resolve("bootstrap.atlas-stary"), LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void freshWorkingFolderGetsCopy() throws Exception {
        fillTemplate();

        run();

        Path bootstrap = working.resolve("bootstrap");
        assertEquals(TEMPLATE_LISTING, listing(bootstrap));
        assertEquals("body{}", Files.readString(bootstrap.resolve("css").resolve("bootstrap.min.css")));
        assertNoSiblings();
    }

    @Test
    void existingFolderReplacedExactlyByTemplate() throws Exception {
        fillTemplate();
        Path bootstrap = working.resolve("bootstrap");
        write(bootstrap.resolve("css").resolve("bootstrap.min.css"), "stara wersja");
        write(bootstrap.resolve("praca-ucznia.html"), "<html>");
        write(bootstrap.resolve("stare").resolve("x.txt"), "x");

        run();

        assertEquals(TEMPLATE_LISTING, listing(bootstrap));
        assertEquals("body{}", Files.readString(bootstrap.resolve("css").resolve("bootstrap.min.css")));
        assertNoSiblings();
    }

    @Test
    void templateLinkedIntoWorkingIsErrorAndNothingTouched() throws Exception {
        Path bootstrap = working.resolve("bootstrap");
        write(bootstrap.resolve("praca-ucznia.html"), "<html>");
        Files.delete(template);

        for (Path linkTarget : new Path[] {bootstrap, working}) {
            SafeFilesTest.junction(template, linkTarget);

            Exception e = assertThrows(Exception.class, this::run);

            assertTrue(e.getMessage().startsWith("Szablon bootstrap nie może leżeć w folderze roboczym ani go "
                    + "zawierać ("), e.getMessage());
            assertEquals(Set.of("praca-ucznia.html"), listing(bootstrap));
            assertNoSiblings();
            Files.delete(template); // removes only the junction
        }
    }

    @Test
    void emptyTemplateIsErrorAndExistingFolderUnchanged() throws IOException {
        Files.createDirectories(template.resolve("pusty-podfolder"));
        Path bootstrap = working.resolve("bootstrap");
        write(bootstrap.resolve("praca-ucznia.html"), "<html>");

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Szablon bootstrap jest pusty (" + template + ")", e.getMessage());
        assertEquals(Set.of("praca-ucznia.html"), listing(bootstrap));
        assertEquals("<html>", Files.readString(bootstrap.resolve("praca-ucznia.html")));
        assertNoSiblings();
    }

    @Test
    void missingTemplateIsError() throws IOException {
        Files.delete(template);

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Szablon bootstrap nie istnieje (" + template + ")", e.getMessage());
        assertFalse(Files.exists(working.resolve("bootstrap")));
    }

    @Test
    void leftoversOfInterruptedRunAreCleanedUp() throws Exception {
        fillTemplate();
        write(working.resolve("bootstrap.atlas-nowy").resolve("polowa.css"), "p");
        write(working.resolve("bootstrap.atlas-stary").resolve("stary.css"), "s");
        write(working.resolve("bootstrap").resolve("praca-ucznia.html"), "<html>");

        run();

        assertEquals(TEMPLATE_LISTING, listing(working.resolve("bootstrap")));
        assertNoSiblings();
    }

    @Test
    void rerunConverges() throws Exception {
        fillTemplate();

        run();
        run();

        assertEquals(TEMPLATE_LISTING, listing(working.resolve("bootstrap")));
        assertNoSiblings();
    }

    @Test
    void existingJunctionReplacedAndItsTargetIntact() throws Exception {
        fillTemplate();
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie usuwac");
        Files.createDirectories(working);
        Path bootstrap = SafeFilesTest.junction(working.resolve("bootstrap"), outside);

        run();

        assertEquals(TEMPLATE_LISTING, listing(bootstrap));
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
        assertNoSiblings();
    }

    @Test
    void lockedFileIsErrorAndOriginalIntact() throws Exception {
        fillTemplate();
        Path bootstrap = working.resolve("bootstrap");
        Path locked = write(bootstrap.resolve("css").resolve("otwarty.css"), "otwarty");
        write(bootstrap.resolve("praca-ucznia.html"), "<html>");
        // listed before "css", so deleting the folder before the rename probe would remove it before hitting the lock
        write(bootstrap.resolve("a-notatki.txt"), "notatki");

        Exception e;
        // java.io streams open without FILE_SHARE_DELETE, like most editors; that blocks renaming the folder
        try (InputStream in = new FileInputStream(locked.toFile())) {
            e = assertThrows(Exception.class, this::run);
        }

        assertTrue(e.getMessage().startsWith("Nie można zastąpić folderu bootstrap — plik może być otwarty ("),
                e.getMessage());
        assertEquals(Set.of("a-notatki.txt", "css", "css/otwarty.css", "praca-ucznia.html"), listing(bootstrap));
        assertEquals("otwarty", Files.readString(locked));
        assertNoSiblings();
    }
}
