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

import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.StationPaths;

class ScreenshotsCleanStepTest {

    @TempDir
    Path root;

    private Path xampp;
    private Path templates;
    private Path working;
    private Path screenshots;
    private final ScreenshotsCleanStep step = new ScreenshotsCleanStep();

    @BeforeEach
    void setUp() throws IOException {
        xampp = Files.createDirectories(root.resolve("xampp"));
        templates = Files.createDirectories(root.resolve("AtlasSzablony"));
        working = Files.createDirectories(root.resolve("Desktop"));
        screenshots = working.resolve("screeny");
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private void run() throws Exception {
        run(screenshots);
    }

    private void run(Path screenshotsPath) throws Exception {
        step.run(PreparationStep.SCREENSHOTS_CLEAN, new StationPaths(xampp, screenshotsPath, templates, working));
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
    void filesSubfoldersAndReadOnlyFilesAreDeletedFolderKept() throws Exception {
        write(screenshots.resolve("screen1.png"), "png");
        write(screenshots.resolve("zadanie").resolve("gleboko").resolve("screen2.png"), "png");
        Path readOnly = write(screenshots.resolve("tylko-odczyt.png"), "png");
        DosFileAttributeView dos = Files.getFileAttributeView(readOnly, DosFileAttributeView.class);
        Assumptions.assumeTrue(dos != null, "DOS attributes not available");
        dos.setReadOnly(true);

        run();

        assertTrue(Files.isDirectory(screenshots));
        assertEquals(Set.of(), listing(screenshots));
    }

    @Test
    void missingFolderIsCreatedEmpty() throws Exception {
        Files.delete(working);

        run();

        assertTrue(Files.isDirectory(screenshots));
        assertEquals(Set.of(), listing(screenshots));
    }

    @Test
    void alreadyEmptyFolderIsOk() throws Exception {
        Files.createDirectories(screenshots);

        run();

        assertTrue(Files.isDirectory(screenshots));
        assertEquals(Set.of(), listing(screenshots));
    }

    @Test
    void junctionInsideIsRemovedAndItsTargetIntact() throws Exception {
        Path outside = outsideWithFile();
        write(screenshots.resolve("screen.png"), "png");
        SafeFilesTest.junction(Files.createDirectories(screenshots.resolve("sub")).resolve("skrot"), outside);
        SafeFilesTest.junction(screenshots.resolve("skrot"), outside);

        run();

        assertEquals(Set.of(), listing(screenshots));
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void screenshotsFolderThatIsJunctionIsErrorAndTargetIntact() throws Exception {
        Path outside = outsideWithFile();
        SafeFilesTest.junction(screenshots, outside);

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Folder ze screenami jest dowiązaniem — nic nie usunięto (" + screenshots + ")", e.getMessage());
        assertEquals(Set.of("wazne.txt"), listing(outside));
    }

    @Test
    void screenshotsEqualToWorkingThroughJunctionIsErrorAndNothingDeleted() throws Exception {
        Path canary = write(working.resolve("praca-ucznia.html"), "<html>");
        Path alias = SafeFilesTest.junction(root.resolve("alias"), root);

        Exception e;
        try {
            e = assertThrows(Exception.class, () -> run(alias.resolve("Desktop")));
        } finally {
            Files.delete(alias); // removes only the junction, so the @TempDir cleanup does not walk into a loop
        }

        assertTrue(e.getMessage().startsWith("Folder ze screenami nakłada się na folder roboczy — nic nie usunięto ("),
                e.getMessage());
        assertEquals("<html>", Files.readString(canary));
    }

    @Test
    void screenshotsContainingWorkingIsErrorAndNothingDeleted() throws Exception {
        // XAMPP and templates stay outside, so only the working-folder rule can refuse
        Path school = root.resolve("szkola");
        Path deeperWorking = Files.createDirectories(school.resolve("Desktop"));
        Path canary = write(deeperWorking.resolve("praca-ucznia.html"), "<html>");
        Path other = write(school.resolve("inny.txt"), "inny");

        Exception e = assertThrows(Exception.class, () -> step.run(PreparationStep.SCREENSHOTS_CLEAN,
                new StationPaths(xampp, school, templates, deeperWorking)));

        assertTrue(e.getMessage().startsWith(
                "Folder ze screenami nakłada się na folder roboczy — nic nie usunięto ("), e.getMessage());
        assertEquals("<html>", Files.readString(canary));
        assertEquals("inny", Files.readString(other));
    }

    @Test
    void screenshotsInsideXamppIsErrorAndNothingDeleted() throws Exception {
        Path canary = write(xampp.resolve("screeny").resolve("httpd.conf"), "conf");

        Exception e = assertThrows(Exception.class, () -> run(xampp.resolve("screeny")));

        assertTrue(e.getMessage().startsWith(
                "Folder ze screenami nakłada się na folder XAMPP — nic nie usunięto ("), e.getMessage());
        assertEquals("conf", Files.readString(canary));
    }

    @Test
    void screenshotsInsideTemplatesThroughJunctionIsErrorAndNothingDeleted() throws Exception {
        Path canary = write(templates.resolve("screeny").resolve("szablon.txt"), "szablon");
        Path alias = SafeFilesTest.junction(root.resolve("alias"), templates);

        Exception e;
        try {
            e = assertThrows(Exception.class, () -> run(alias.resolve("screeny")));
        } finally {
            Files.delete(alias); // removes only the junction
        }

        assertTrue(e.getMessage().startsWith(
                "Folder ze screenami nakłada się na folder szablonów — nic nie usunięto ("), e.getMessage());
        assertEquals("szablon", Files.readString(canary));
    }

    @Test
    void lockedFileIsErrorOthersDeletedAndRerunConverges() throws Exception {
        write(screenshots.resolve("a-screen.png"), "a");
        Path locked = write(screenshots.resolve("otwarty.png"), "otwarty");
        write(screenshots.resolve("z-folder").resolve("z.png"), "z");

        Exception e;
        // java.io streams open without FILE_SHARE_DELETE, like most editors; that blocks deleting the file
        try (InputStream in = new FileInputStream(locked.toFile())) {
            e = assertThrows(Exception.class, this::run);
        }

        assertTrue(e.getMessage().startsWith("Nie usunięto elementów: 1 — plik może być otwarty (pierwszy: "
                + "otwarty.png: "), e.getMessage());
        assertFalse(e.getMessage().contains(locked.toString()), e.getMessage()); // the reason does not repeat the path
        assertEquals(Set.of("otwarty.png"), listing(screenshots));
        assertEquals("otwarty", Files.readString(locked));

        run();

        assertEquals(Set.of(), listing(screenshots));
    }

    @Test
    void fileAtScreenshotsPathIsError() throws IOException {
        write(screenshots, "to nie folder");

        Exception e = assertThrows(Exception.class, this::run);

        assertEquals("Folder ze screenami nie jest folderem (" + screenshots + ")", e.getMessage());
        assertFalse(Files.isDirectory(screenshots, LinkOption.NOFOLLOW_LINKS));
        assertEquals("to nie folder", Files.readString(screenshots));
    }
}
