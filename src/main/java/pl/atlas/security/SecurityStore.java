package pl.atlas.security;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Properties;

/**
 * Stores the PIN and master-password hashes and decides the security state.
 * Fails closed: once the station was set up, a missing, broken or swapped file means {@link SecurityState#TAMPERED}.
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
        Optional<String> mark;
        try {
            mark = marker.get();
        } catch (RuntimeException e) {
            return SecurityState.TAMPERED;
        }
        if (!Files.exists(securityFile)) {
            return mark.isPresent() ? SecurityState.TAMPERED : SecurityState.FIRST_RUN;
        }
        // A valid file is trusted only if the marker carries its fingerprint; a swapped-in file is not.
        Optional<Properties> props = readValid();
        if (props.isEmpty() || mark.isEmpty() || !mark.get().equals(fingerprint(props.get()))) {
            return SecurityState.TAMPERED;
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
        // If the marker cannot be written, roll the file back so setup can be retried from FIRST_RUN.
        try {
            marker.set(fingerprint(props));
        } catch (RuntimeException e) {
            Files.deleteIfExists(securityFile);
            throw e;
        }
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
            // Rename within the same directory, never replacing: fails if another instance wrote the file meanwhile.
            // (ATOMIC_MOVE is not used because on Windows it always replaces an existing target.)
            Files.move(temp, securityFile);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static String fingerprint(Properties props) {
        String material = props.getProperty(PIN_KEY) + "\n" + props.getProperty(MASTER_KEY);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 niedostępne", e);
        }
    }
}
