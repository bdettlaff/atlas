package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.StationPaths;
import pl.atlas.steps.JdkTableXml.JdkInfo;

class IntellijJdkStepTest {

    @TempDir
    Path root;

    private Path jetBrains;
    private Path jdk;
    /** IntelliJ has run here and has a table with another SDK. */
    private Path community;
    /** IntelliJ has run here ({@code options} exists) but has no SDK table yet. */
    private Path ultimate;
    /** IntelliJ folder without {@code options}: IntelliJ has not run there. */
    private Path unused;
    private StationPaths paths;

    @BeforeEach
    void setUp() throws IOException {
        jetBrains = Files.createDirectories(root.resolve("Roaming").resolve("JetBrains"));
        jdk = JdkTableXmlTest.fakeJdk(root.resolve("jdk-21"), "21.0.13.1", true, true);
        community = jetBrains.resolve("IdeaIC2024.3");
        Files.createDirectories(community.resolve("options"));
        Files.writeString(table(community), JdkTableXmlTest.OTHER_SDK_TABLE);
        ultimate = jetBrains.resolve("IntelliJIdea2025.3");
        Files.createDirectories(ultimate.resolve("options"));
        unused = Files.createDirectories(jetBrains.resolve("IdeaIC2025.1"));
        paths = new StationPaths(root.resolve("xampp"), root.resolve("screeny"), root.resolve("szablony"),
                root.resolve("Desktop"));
    }

    private static Path table(Path folder) {
        return folder.resolve("options").resolve(IntellijJdkStep.TABLE);
    }

    private void run(BooleanSupplier ideRunning) throws Exception {
        new IntellijJdkStep(jetBrains, jdk, ideRunning).run(PreparationStep.IDE_JDK_SETUP, paths);
    }

    private void run() throws Exception {
        run(() -> false);
    }

    private String home() {
        return jdk.toAbsolutePath().normalize().toString().replace('\\', '/');
    }

    @Test
    void everyUsedIntellijFolderGetsTheEntry() throws Exception {
        run();
        String communityXml = Files.readString(table(community));
        assertTrue(communityXml.contains("<name value=\"21\"/>"), communityXml);
        assertTrue(communityXml.contains("<homePath value=\"" + home() + "\"/>"), communityXml);
        assertTrue(communityXml.contains("<version value=\"Microsoft OpenJDK 21.0.13.1\"/>"), communityXml);
        assertTrue(communityXml.contains("openjdk-26"), communityXml);

        String ultimateXml = Files.readString(table(ultimate));
        assertTrue(ultimateXml.contains("<name value=\"21\"/>"), ultimateXml);
        assertFalse(Files.exists(ultimate.resolve("options").resolve(IntellijJdkStep.BACKUP)));
        assertFalse(Files.exists(community.resolve("options").resolve(IntellijJdkStep.FRESH)));
    }

    @Test
    void folderWithoutOptionsIsLeftAlone() throws Exception {
        run();
        assertFalse(Files.exists(unused.resolve("options")));
        try (var entries = Files.list(unused)) {
            assertEquals(0, entries.count());
        }
    }

    @Test
    void otherProductsAreUntouched() throws Exception {
        Path pycharm = Files.createDirectories(jetBrains.resolve("PyCharmCE2024.3").resolve("options"));
        Files.writeString(pycharm.resolve(IntellijJdkStep.TABLE), JdkTableXmlTest.OTHER_SDK_TABLE);
        Path studio = Files.createDirectories(jetBrains.resolve("AndroidStudio2024.2"));

        run();

        assertEquals(JdkTableXmlTest.OTHER_SDK_TABLE, Files.readString(pycharm.resolve(IntellijJdkStep.TABLE)));
        assertFalse(Files.exists(pycharm.resolve(IntellijJdkStep.BACKUP)));
        assertFalse(Files.exists(studio.resolve("options")));
    }

    @Test
    void backupIsMadeOnceAndNeverOverwritten() throws Exception {
        Path backup = community.resolve("options").resolve(IntellijJdkStep.BACKUP);
        run();
        assertEquals(JdkTableXmlTest.OTHER_SDK_TABLE, Files.readString(backup));

        // A changed JDK location forces a rewrite; the original backup must survive it
        jdk = JdkTableXmlTest.fakeJdk(root.resolve("inne-jdk-21"), "21.0.14", true, false);
        run();
        assertTrue(Files.readString(table(community)).contains(home()));
        assertEquals(JdkTableXmlTest.OTHER_SDK_TABLE, Files.readString(backup));
    }

    @Test
    void secondRunDoesNotRewrite() throws Exception {
        run();
        Path file = table(community);
        FileTime past = FileTime.from(Instant.parse("2020-01-01T00:00:00Z"));
        Files.setLastModifiedTime(file, past);
        Files.setLastModifiedTime(table(ultimate), past);
        byte[] bytes = Files.readAllBytes(file);

        run();

        assertEquals(past, Files.getLastModifiedTime(file));
        assertEquals(past, Files.getLastModifiedTime(table(ultimate)));
        assertArrayEquals(bytes, Files.readAllBytes(file));
    }

    @Test
    void entryResavedByIntellijIsNotRewritten() throws Exception {
        JdkInfo info = JdkInfo.read(jdk);
        String other = JdkTableXmlTest.OTHER_SDK_TABLE;
        String otherSdk = other.substring(other.indexOf("    <jdk"), other.indexOf("  </component>"));
        String resaved = JdkTableXmlTest.intellijFormatted(info, otherSdk);
        assertTrue(resaved.contains("\" type=\"simple\" />"));
        for (Path folder : new Path[] {community, ultimate}) {
            Files.writeString(table(folder), resaved, StandardCharsets.UTF_8);
        }
        FileTime past = FileTime.from(Instant.parse("2020-01-01T00:00:00Z"));
        Files.setLastModifiedTime(table(community), past);
        byte[] bytes = Files.readAllBytes(table(community));

        run();

        assertArrayEquals(bytes, Files.readAllBytes(table(community)));
        assertArrayEquals(bytes, Files.readAllBytes(table(ultimate)));
        assertEquals(past, Files.getLastModifiedTime(table(community)));
        assertFalse(Files.exists(community.resolve("options").resolve(IntellijJdkStep.BACKUP)));
    }

    @Test
    void runningIdeIsRefusedAndNothingIsWritten() throws Exception {
        IOException e = assertThrows(IOException.class, () -> run(() -> true));
        assertEquals("Zamknij IntelliJ IDEA i uruchom przygotowanie ponownie", e.getMessage());
        assertEquals(JdkTableXmlTest.OTHER_SDK_TABLE, Files.readString(table(community)));
        assertFalse(Files.exists(community.resolve("options").resolve(IntellijJdkStep.BACKUP)));
        assertFalse(Files.exists(table(ultimate)));
    }

    @Test
    void noUsedConfigFolderIsRefused() throws Exception {
        jetBrains = Files.createDirectories(root.resolve("pusty").resolve("JetBrains"));
        Files.createDirectories(jetBrains.resolve("PyCharmCE2024.3").resolve("options"));
        Path neverRun = Files.createDirectories(jetBrains.resolve("IdeaIC2024.3"));
        IOException e = assertThrows(IOException.class, this::run);
        assertEquals("Nie znaleziono konfiguracji IntelliJ IDEA na tym koncie — uruchom IntelliJ raz i powtórz "
                + "przygotowanie", e.getMessage());
        assertFalse(Files.exists(neverRun.resolve("options")));

        jetBrains = root.resolve("nie-istnieje");
        e = assertThrows(IOException.class, this::run);
        assertEquals(IntellijJdkStep.NO_CONFIG, e.getMessage());
    }

    @Test
    void invalidJdkIsRefusedAndNothingIsWritten() throws Exception {
        jdk = JdkTableXmlTest.fakeJdk(root.resolve("jre-21"), "21.0.13.1", false, false);
        IOException e = assertThrows(IOException.class, this::run);
        assertTrue(e.getMessage().startsWith("Atlas nie działa na pełnym JDK 21 — nie można skonfigurować IntelliJ ("
                + jdk + ": "), e.getMessage());
        assertEquals(JdkTableXmlTest.OTHER_SDK_TABLE, Files.readString(table(community)));
        assertFalse(Files.exists(table(ultimate)));

        jdk = JdkTableXmlTest.fakeJdk(root.resolve("jdk-17"), "17.0.2", true, true);
        e = assertThrows(IOException.class, this::run);
        assertTrue(e.getMessage().contains("17.0.2"), e.getMessage());
        assertFalse(Files.exists(table(ultimate)));
    }

    @Test
    void malformedTableFailsOnlyItsFolder() throws Exception {
        Files.writeString(table(community), "<application><component name=\"ProjectJdkTable\">");
        IOException e = assertThrows(IOException.class, this::run);
        assertTrue(e.getMessage().startsWith("Nie udało się skonfigurować JDK w IdeaIC2024.3 ("), e.getMessage());
        assertEquals("<application><component name=\"ProjectJdkTable\">", Files.readString(table(community)));
        assertFalse(Files.exists(community.resolve("options").resolve(IntellijJdkStep.BACKUP)));
        assertTrue(Files.readString(table(ultimate)).contains("<name value=\"21\"/>"));
    }

    @Test
    void stepArgumentsMustNotBeNull() {
        IntellijJdkStep step = new IntellijJdkStep(jetBrains, jdk, () -> false);
        assertThrows(NullPointerException.class, () -> step.run(null, paths));
        assertThrows(NullPointerException.class, () -> step.run(PreparationStep.IDE_JDK_SETUP, null));
    }

    @Test
    void recognisesIntellijExecutables() {
        assertTrue(IntellijJdkStep.isIdeCommand("C:\\Program Files\\JetBrains\\IDEA\\bin\\idea64.exe"));
        assertTrue(IntellijJdkStep.isIdeCommand("C:\\IDEA\\bin\\IDEA.EXE"));
        assertFalse(IntellijJdkStep.isIdeCommand("C:\\tools\\noidea.exe"));
        assertFalse(IntellijJdkStep.isIdeCommand("C:\\Windows\\explorer.exe"));
    }
}
