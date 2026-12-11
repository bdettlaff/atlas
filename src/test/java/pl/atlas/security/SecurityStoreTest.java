package pl.atlas.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecurityStoreTest {

    private static final String PIN = "482913";
    private static final String MASTER = "Tajne-Haslo1";

    @TempDir
    Path dir;

    private Path file;
    private InMemoryMarker marker;
    private SecurityStore store;

    @BeforeEach
    void setUp() {
        file = dir.resolve("Atlas").resolve("security.properties");
        marker = new InMemoryMarker();
        store = new SecurityStore(file, marker, new PasswordHasher());
    }

    // --- state() table ---

    @Test
    void noMarkerNoFileIsFirstRun() {
        assertEquals(SecurityState.FIRST_RUN, store.state());
    }

    @Test
    void validFileWithMarkerIsReady() throws IOException {
        initializeValid();
        assertTrue(marker.isSet());
        assertEquals(SecurityState.READY, store.state());
    }

    @Test
    void validFileWithoutMarkerIsReadyAndHealsMarker() throws IOException {
        initializeValid();
        marker.value = false;
        assertEquals(SecurityState.READY, store.state());
        assertTrue(marker.isSet());
    }

    @Test
    void markerWithMissingFileIsTampered() throws IOException {
        initializeValid();
        Files.delete(file);
        assertEquals(SecurityState.TAMPERED, store.state());
    }

    @Test
    void markerWithUnreadableFileIsTampered() throws IOException {
        marker.value = true;
        Files.createDirectories(file); // a directory where the file should be cannot be read
        assertEquals(SecurityState.TAMPERED, store.state());
    }

    @Test
    void markerWithIncompleteFileIsTampered() throws IOException {
        initializeValid();
        String withoutMaster = Files.readAllLines(file, StandardCharsets.ISO_8859_1).stream()
                .filter(line -> !line.startsWith("master.hash"))
                .reduce("", (a, b) -> a + b + "\n");
        Files.writeString(file, withoutMaster, StandardCharsets.ISO_8859_1);
        assertEquals(SecurityState.TAMPERED, store.state());
    }

    @Test
    void markerWithUnparsableHashIsTampered() throws IOException {
        marker.value = true;
        writeFile("version=1\npin.hash=garbage\nmaster.hash=garbage\n");
        assertEquals(SecurityState.TAMPERED, store.state());
    }

    @Test
    void markerWithEmptyFileIsTampered() throws IOException {
        marker.value = true;
        writeFile("");
        assertEquals(SecurityState.TAMPERED, store.state());
    }

    @Test
    void noMarkerWithCorruptFileIsTampered() throws IOException {
        writeFile("version=1\npin.hash=pbkdf2-sha256:x\n");
        assertEquals(SecurityState.TAMPERED, store.state());
        assertFalse(marker.isSet());
    }

    // --- initialize ---

    @Test
    void initializeRefusedWhenReady() throws IOException {
        initializeValid();
        assertThrows(IllegalStateException.class,
                () -> store.initialize("111111".toCharArray(), "inne-haslo".toCharArray()));
    }

    @Test
    void initializeRefusedWhenTampered() {
        marker.value = true;
        assertThrows(IllegalStateException.class,
                () -> store.initialize(PIN.toCharArray(), MASTER.toCharArray()));
        assertFalse(Files.exists(file));
    }

    @Test
    void initializeRejectsInvalidPin() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> store.initialize("12345".toCharArray(), MASTER.toCharArray()));
        assertEquals(PinPolicy.validatePin("12345".toCharArray()).orElseThrow(), e.getMessage());
        assertFalse(Files.exists(file));
        assertFalse(marker.isSet());
    }

    @Test
    void initializeRejectsInvalidMaster() {
        assertThrows(IllegalArgumentException.class,
                () -> store.initialize(PIN.toCharArray(), "krotkie".toCharArray()));
        assertThrows(IllegalArgumentException.class,
                () -> store.initialize("12345678".toCharArray(), "12345678".toCharArray()));
        assertFalse(Files.exists(file));
        assertFalse(marker.isSet());
    }

    @Test
    void fileContainsNoPlainSecrets() throws IOException {
        initializeValid();
        String content = Files.readString(file, StandardCharsets.ISO_8859_1);
        assertTrue(content.contains("version=1"));
        assertTrue(content.contains("pin.hash=pbkdf2-sha256"));
        assertTrue(content.contains("master.hash=pbkdf2-sha256"));
        assertFalse(content.contains(PIN));
        assertFalse(content.contains(MASTER));
    }

    @Test
    void fileIsWrittenBeforeMarkerIsSet() throws IOException {
        marker.onSet = () -> assertTrue(Files.exists(file), "marker set before security file was written");
        initializeValid();
        assertTrue(marker.isSet());
    }

    @Test
    void failedWriteLeavesMarkerUnset() throws IOException {
        Files.writeString(dir.resolve("Atlas"), "not a directory");
        assertThrows(IOException.class, () -> store.initialize(PIN.toCharArray(), MASTER.toCharArray()));
        assertFalse(marker.isSet());
    }

    // --- verifyPin ---

    @Test
    void verifyPinMatchesOnlyCorrectPin() throws IOException {
        initializeValid();
        assertTrue(store.verifyPin(PIN.toCharArray()));
        assertFalse(store.verifyPin("482914".toCharArray()));
        assertFalse(store.verifyPin(MASTER.toCharArray()));
    }

    @Test
    void verifyPinFalseOutsideReady() throws IOException {
        assertFalse(store.verifyPin(PIN.toCharArray()));
        initializeValid();
        Files.delete(file);
        assertFalse(store.verifyPin(PIN.toCharArray()));
    }

    private void initializeValid() throws IOException {
        store.initialize(PIN.toCharArray(), MASTER.toCharArray());
    }

    private void writeFile(String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.ISO_8859_1);
    }

    private static final class InMemoryMarker implements SetupMarker {
        boolean value;
        Runnable onSet = () -> { };

        @Override
        public boolean isSet() {
            return value;
        }

        @Override
        public void set() {
            onSet.run();
            value = true;
        }
    }
}
