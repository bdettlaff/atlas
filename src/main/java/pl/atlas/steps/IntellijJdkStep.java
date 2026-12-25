package pl.atlas.steps;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.StationPaths;
import pl.atlas.steps.JdkTableXml.JdkInfo;

/**
 * Registers the JDK 21 Atlas runs on (it ships with Atlas) as the IntelliJ IDEA SDK {@value #SDK_NAME} — the name the
 * console and desktop templates reference — in every IntelliJ IDEA configuration folder of the account
 * ({@code %APPDATA%\JetBrains\IdeaIC*} and {@code IntelliJIdea*}), FR-019.
 * <p>
 * Every check runs before the first write: the JDK must be a full JDK 21 ({@code release} says version 21 and
 * {@code bin\javac.exe} exists), at least one configuration folder with an {@code options} subfolder (IntelliJ has run
 * there) must exist, and IntelliJ must not be running (it rewrites {@code jdk.table.xml} on exit, so an edit made
 * while it runs would be lost). Configuration folders without {@code options} are left alone; {@code options} is
 * never created. Then each folder's {@code options\jdk.table.xml} gets the entry (see {@link JdkTableXml}); other SDKs
 * and settings are kept. A file whose entry already means the same (see {@link JdkTableXml#isCurrent}) is not
 * rewritten, even after IntelliJ re-saved it in its own layout. Before the first change the original is copied to
 * {@code jdk.table.xml.atlas-kopia} (an existing copy is never overwritten); the new text is written to
 * {@code jdk.table.xml.atlas-nowy} and moved over the original, so an interrupted run leaves the old file intact. A
 * folder that cannot be configured does not stop the others; the first failure is the reason.
 * <p>
 * Limits of the "IntelliJ is running" check, accepted as best effort: it looks for a live process whose executable is
 * {@code idea64.exe} or {@code idea.exe}, so it misses processes whose command Windows does not reveal (e.g. another
 * user's or an elevated process), IntelliJ started through {@code idea.bat} or directly with {@code java.exe}, and an
 * IntelliJ started between the check and the write. In those cases IntelliJ may overwrite the entry when it exits;
 * running the preparation again with IntelliJ closed repairs it.
 */
public final class IntellijJdkStep implements StepHandler {

    /** SDK name the project templates reference in {@code .idea\misc.xml}. */
    static final String SDK_NAME = "21";

    static final String TABLE = "jdk.table.xml";
    static final String BACKUP = TABLE + ".atlas-kopia";
    static final String FRESH = TABLE + ".atlas-nowy";

    static final String NO_CONFIG =
            "Nie znaleziono konfiguracji IntelliJ IDEA na tym koncie — uruchom IntelliJ raz i powtórz przygotowanie";

    static final String IDE_RUNNING = "Zamknij IntelliJ IDEA i uruchom przygotowanie ponownie";

    /** Configuration folder prefixes of IntelliJ IDEA Community and Ultimate, compared case-insensitively. */
    private static final List<String> PRODUCTS = List.of("ideaic", "intellijidea");

    private final Path jetBrains;
    private final Path jdkHome;
    private final BooleanSupplier ideRunning;

    public IntellijJdkStep() {
        this(defaultJetBrains(), Path.of(System.getProperty("java.home")), IntellijJdkStep::isIdeRunning);
    }

    IntellijJdkStep(Path jetBrains, Path jdkHome, BooleanSupplier ideRunning) {
        this.jetBrains = Objects.requireNonNull(jetBrains, "jetBrains");
        this.jdkHome = Objects.requireNonNull(jdkHome, "jdkHome");
        this.ideRunning = Objects.requireNonNull(ideRunning, "ideRunning");
    }

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(paths, "paths");

        JdkInfo jdk;
        try {
            jdk = JdkInfo.read(jdkHome);
        } catch (IOException e) {
            throw new IOException("Atlas nie działa na pełnym JDK 21 — nie można skonfigurować IntelliJ ("
                    + jdkHome + ": " + reasonOf(e) + ")", e);
        }

        List<Path> folders = configFolders();
        if (folders.isEmpty()) {
            throw new IOException(NO_CONFIG);
        }
        if (ideRunning.getAsBoolean()) {
            throw new IOException(IDE_RUNNING);
        }

        IOException first = null;
        Path firstFolder = null;
        for (Path folder : folders) {
            try {
                configure(folder, jdk);
            } catch (IOException e) {
                if (first == null) {
                    first = e;
                    firstFolder = folder;
                } else {
                    first.addSuppressed(e);
                }
            }
        }
        if (first != null) {
            throw new IOException("Nie udało się skonfigurować JDK w " + firstFolder.getFileName() + " ("
                    + reasonOf(first) + ")", first);
        }
    }

    /** Direct subfolders of the JetBrains folder that belong to IntelliJ IDEA and have {@code options}, by name. */
    private List<Path> configFolders() throws IOException {
        List<Path> folders = new ArrayList<>();
        if (!Files.isDirectory(jetBrains)) {
            return folders;
        }
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(jetBrains, Files::isDirectory)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString().toLowerCase(Locale.ROOT);
                if (PRODUCTS.stream().anyMatch(name::startsWith) && Files.isDirectory(entry.resolve("options"))) {
                    folders.add(entry);
                }
            }
        } catch (IOException e) {
            throw new IOException("Nie można odczytać konfiguracji IntelliJ IDEA (" + jetBrains + ": "
                    + reasonOf(e) + ")", e);
        }
        folders.sort(null);
        return folders;
    }

    /** Puts the SDK entry into {@code <folder>\options\jdk.table.xml} unless it already has an equivalent one. */
    private static void configure(Path folder, JdkInfo jdk) throws IOException {
        Path options = folder.resolve("options");
        Path table = options.resolve(TABLE);
        String current;
        try {
            current = Files.readString(table, StandardCharsets.UTF_8);
        } catch (NoSuchFileException e) {
            current = null;
        }
        if (current != null && JdkTableXml.isCurrent(current, jdk, SDK_NAME)) {
            return;
        }
        String merged = JdkTableXml.merge(current, jdk, SDK_NAME);

        Path backup = options.resolve(BACKUP);
        if (current != null && !Files.exists(backup)) {
            Files.copy(table, backup);
        }
        Path fresh = options.resolve(FRESH);
        try {
            Files.writeString(fresh, merged, StandardCharsets.UTF_8);
            try {
                Files.move(fresh, table, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(fresh, table, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(fresh);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw e;
        }
    }

    /** {@code %APPDATA%\JetBrains}, or {@code <user.home>\AppData\Roaming\JetBrains} without the variable. */
    private static Path defaultJetBrains() {
        String appData = System.getenv("APPDATA");
        Path roaming = appData == null || appData.isBlank()
                ? Path.of(System.getProperty("user.home"), "AppData", "Roaming")
                : Path.of(appData);
        return roaming.resolve("JetBrains");
    }

    /** Whether a process whose executable is {@code idea64.exe} or {@code idea.exe} is alive. */
    static boolean isIdeRunning() {
        return ProcessHandle.allProcesses().anyMatch(p -> p.info().command().map(IntellijJdkStep::isIdeCommand)
                .orElse(false));
    }

    static boolean isIdeCommand(String command) {
        String name = command.substring(Math.max(command.lastIndexOf('\\'), command.lastIndexOf('/')) + 1)
                .toLowerCase(Locale.ROOT);
        return name.equals("idea64.exe") || name.equals("idea.exe");
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
