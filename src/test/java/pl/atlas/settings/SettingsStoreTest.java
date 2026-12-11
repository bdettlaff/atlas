package pl.atlas.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsStoreTest {

    @TempDir
    Path dir;

    private SystemLocations locations;
    private Path file;
    private SettingsStore store;

    @BeforeEach
    void setUp() {
        locations = new SystemLocations(
                dir.resolve("Users").resolve("jan"),
                dir.resolve("Windows"),
                dir.resolve("Program Files"),
                dir.resolve("Program Files (x86)"),
                dir.resolve("ProgramData"));
        file = dir.resolve("Atlas").resolve("settings.properties");
        store = new SettingsStore(file, locations);
    }

    @Test
    void missingFileGivesDefaults() {
        LoadResult result = store.load();
        assertTrue(result.isOk());
        assertEquals(Optional.of(StationPaths.defaults(locations)), result.paths());
        assertEquals(Path.of("C:\\xampp"), result.paths().orElseThrow().xampp());
        assertEquals(locations.userProfile().resolve("Desktop"), result.paths().orElseThrow().working());
    }

    @Test
    void saveThenLoadRoundTrips() throws IOException {
        StationPaths paths = new StationPaths(
                Path.of("D:\\xampp"),
                Path.of("D:\\Egzamin\\zrzuty ekranu"),
                Path.of("D:\\AtlasSzablony"),
                Path.of("D:\\Egzamin"));
        store.save(paths);
        assertEquals(LoadResult.loaded(paths), store.load());
    }

    @Test
    void polishCharactersRoundTrip() throws IOException {
        StationPaths paths = new StationPaths(
                Path.of("C:\\xampp"),
                Path.of("C:\\Użytkownicy\\Michał\\Pulpit\\zrzuty ąęść"),
                Path.of("C:\\Szablony łódź"),
                Path.of("C:\\Użytkownicy\\Michał\\Pulpit"));
        store.save(paths);
        assertEquals(LoadResult.loaded(paths), store.load());
    }

    @Test
    void saveReplacesExistingFileAndLeavesNoTempFiles() throws IOException {
        store.save(StationPaths.defaults(locations));
        StationPaths changed = new StationPaths(Path.of("E:\\xampp"), Path.of("E:\\s"), Path.of("E:\\t"),
                Path.of("E:\\w"));
        store.save(changed);
        assertEquals(LoadResult.loaded(changed), store.load());
        try (var files = Files.list(file.getParent())) {
            assertEquals(1, files.count());
        }
        String content = Files.readString(file, StandardCharsets.ISO_8859_1);
        assertTrue(content.contains("version=1"));
        assertTrue(content.contains("path.xampp="));
        assertTrue(content.contains("path.screenshots="));
        assertTrue(content.contains("path.templates="));
        assertTrue(content.contains("path.working="));
    }

    @Test
    void incompleteFileIsErrorNotDefaults() throws IOException {
        writeFile("version=1\npath.xampp=C\\:\\\\xampp\npath.screenshots=C\\:\\\\s\npath.templates=C\\:\\\\t\n");
        LoadResult result = store.load();
        assertFalse(result.isOk());
        assertEquals(Optional.of("Plik ustawień jest niekompletny: brak wartości „path.working”."), result.error());
    }

    @Test
    void blankValueIsError() throws IOException {
        writeFile("version=1\npath.xampp=  \npath.screenshots=C\\:\\\\s\npath.templates=C\\:\\\\t\npath.working=C\\:\\\\w\n");
        assertEquals(Optional.of("Plik ustawień jest niekompletny: brak wartości „path.xampp”."), store.load().error());
    }

    @Test
    void wrongOrMissingVersionIsCorrupt() throws IOException {
        writeFile("path.xampp=C\\:\\\\x\npath.screenshots=C\\:\\\\s\npath.templates=C\\:\\\\t\npath.working=C\\:\\\\w\n");
        assertEquals(Optional.of(SettingsStore.CORRUPT_ERROR), store.load().error());
        writeFile("version=2\npath.xampp=C\\:\\\\x\npath.screenshots=C\\:\\\\s\npath.templates=C\\:\\\\t\npath.working=C\\:\\\\w\n");
        assertEquals(Optional.of(SettingsStore.CORRUPT_ERROR), store.load().error());
    }

    @Test
    void emptyFileIsCorrupt() throws IOException {
        writeFile("");
        assertEquals(Optional.of(SettingsStore.CORRUPT_ERROR), store.load().error());
    }

    @Test
    void malformedEscapeIsCorrupt() throws IOException {
        writeFile("version=1\npath.xampp=\\uZZZZ\n");
        assertEquals(Optional.of(SettingsStore.CORRUPT_ERROR), store.load().error());
    }

    @Test
    void invalidPathIsCorrupt() throws IOException {
        writeFile("version=1\npath.xampp=C\\:\\\\a<b\npath.screenshots=C\\:\\\\s\npath.templates=C\\:\\\\t\npath.working=C\\:\\\\w\n");
        assertEquals(Optional.of(SettingsStore.CORRUPT_ERROR), store.load().error());
    }

    @Test
    void unreadableFileIsCorrupt() throws IOException {
        Files.createDirectories(file); // a directory where the file should be cannot be read
        assertEquals(Optional.of(SettingsStore.CORRUPT_ERROR), store.load().error());
    }

    private void writeFile(String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.ISO_8859_1);
    }
}
