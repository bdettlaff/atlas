package pl.atlas.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.Properties;

/**
 * Stores the PIN and master-password hashes and decides the security state.
 * Fails closed: once the station was set up, a missing or broken file means {@link SecurityState#TAMPERED}.
 */
public class SecurityStore {

    private static final String VERSION_KEY = "version";
    private static final String VERSION = "1";
    private static final String PIN_KEY = "pin.hash";
    private static final String MASTER_KEY = "master.hash";

    private final Path securityFile;
    private final SetupMarker marker;
    private final PasswordHasher hasher;

    public SecurityStore(Path securityFile, SetupMarker marker, PasswordHasher hasher) {
        this.securityFile = securityFile;
        this.marker = marker;
        this.hasher = hasher;
    }

    /** Production wiring: {@code %PROGRAMDATA%\Atlas\security.properties} + registry marker. */
    public static SecurityStore createDefault() {
        String programData = System.getenv("PROGRAMDATA");
        if (programData == null || programData.isBlank()) {
            programData = "C:\\ProgramData";
        }
        Path file = Path.of(programData, "Atlas", "security.properties");
        return new SecurityStore(file, new PreferencesSetupMarker(), new PasswordHasher());
    }

    public SecurityState state() {
        boolean markerSet = marker.isSet();
        if (!Files.exists(securityFile)) {
            return markerSet ? SecurityState.TAMPERED : SecurityState.FIRST_RUN;
        }
        if (readValid().isEmpty()) {
            return SecurityState.TAMPERED;
        }
        if (!markerSet) {
            try {
                marker.set();
            } catch (RuntimeException e) {
                // Self-healing is best effort; a valid file still means READY.
            }
        }
        return SecurityState.READY;
    }

    /**
     * Stores hashes of the PIN and master password. Allowed only in {@link SecurityState#FIRST_RUN};
     * invalid input is rejected with {@link IllegalArgumentException} carrying the {@link PinPolicy} message.
     */
    public void initialize(char[] pin, char[] master) throws IOException {
        if (state() != SecurityState.FIRST_RUN) {
            throw new IllegalStateException("Stanowisko jest już skonfigurowane.");
        }
        Optional<String> error = PinPolicy.validatePin(pin).or(() -> PinPolicy.validateMaster(master, pin));
        if (error.isPresent()) {
            throw new IllegalArgumentException(error.get());
        }

        Properties props = new Properties();
        props.setProperty(VERSION_KEY, VERSION);
        props.setProperty(PIN_KEY, hasher.hash(pin));
        props.setProperty(MASTER_KEY, hasher.hash(master));
        writeAtomically(props);

        // Marker only after the file is in place; the reverse order could lock out a never-configured station.
        marker.set();
    }

    public boolean verifyPin(char[] pin) {
        if (state() != SecurityState.READY) {
            return false;
        }
        return readValid().map(p -> hasher.verify(pin, p.getProperty(PIN_KEY))).orElse(false);
    }

    private Optional<Properties> readValid() {
        try (InputStream in = Files.newInputStream(securityFile)) {
            Properties props = new Properties();
            props.load(in);
            boolean valid = VERSION.equals(props.getProperty(VERSION_KEY))
                    && hasher.isWellFormed(props.getProperty(PIN_KEY))
                    && hasher.isWellFormed(props.getProperty(MASTER_KEY));
            return valid ? Optional.of(props) : Optional.empty();
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private void writeAtomically(Properties props) throws IOException {
        Path dir = securityFile.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path temp = Files.createTempFile(dir, "security", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temp)) {
                props.store(out, "Atlas security");
            }
            try {
                Files.move(temp, securityFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, securityFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
