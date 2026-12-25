package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;

import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.StationPaths;

/**
 * Deletes the project folder {@code <working>\<name>} of the step's INF.04 part (FR-007), with the name taken from
 * the validated snapshot (FR-013).
 * <p>
 * Never acts through a link: a project folder that is a link (symlink or junction) is removed as an entry without
 * resolving its target, and links inside the project are deleted as entries (see {@link SafeFiles}). FR-013 validates
 * the location once, so right before the first delete the step re-checks the one real path it then deletes from: it
 * must be exactly {@code <real working>\<name>}, must not be the {@code bootstrap} folder and must not overlap the
 * XAMPP, screenshots or templates folders. Deletion stops at the first entry that cannot be removed (typically an open
 * file); a half-deleted project is unusable either way and a re-run after closing it converges.
 */
public final class ProjectDeleteStep implements StepHandler {

    /** Folder owned by the bootstrap step inside the working folder. */
    private static final String BOOTSTRAP = BootstrapStep.FOLDER;

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(paths, "paths");
        Inf04Part part = step.part().orElseThrow(() -> new IllegalArgumentException(
                "Krok " + step.kind() + " wymaga części"));
        String name = paths.names().forPart(part);
        Path target = paths.working().resolve(name);

        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (Files.isSymbolicLink(target) || SafeFiles.isLink(target)) {
            // deleteTree removes a link root as an entry, without resolving or touching its target
            try {
                SafeFiles.deleteTree(target);
            } catch (IOException e) {
                throw new IOException("Nie można usunąć dowiązania projektu „" + name + "” (" + reasonOf(e) + ")",
                        e);
            }
            return;
        }
        if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Folder projektu „" + name + "” nie jest folderem (" + target + ")");
        }
        // One real path serves the re-check and the deletion, so a swap in between cannot redirect it
        Path real = SafeFiles.realDirectoryUnlessLink(target).orElseThrow(() -> new IOException(
                "Folder projektu „" + name + "” jest dowiązaniem — nic nie usunięto (" + target + ")"));

        checkLocation(real, name, paths);

        try {
            SafeFiles.deleteTree(real);
        } catch (IOException e) {
            throw new IOException("Nie usunięto projektu „" + name + "” — zamknij programy, które mogą go używać ("
                    + deleteReasonOf(e) + ")", e);
        }
    }

    /** Refuses a real project path outside the working folder, on the bootstrap folder or overlapping a configured one. */
    private static void checkLocation(Path real, String name, StationPaths paths) throws IOException {
        Path realWorking = realPathOf(paths.working(), "folder roboczy");
        if (!real.equals(realWorking.resolve(name))) {
            throw new IOException("Folder projektu „" + name + "” leży poza folderem roboczym — nic nie usunięto ("
                    + real + ")");
        }
        if (real.equals(realWorking.resolve(BOOTSTRAP))) {
            throw overlap(name, "folder „" + BOOTSTRAP + "”", real);
        }
        checkOverlap(real, name, paths.xampp(), "folder XAMPP");
        checkOverlap(real, name, paths.screenshots(), "folder ze screenami");
        checkOverlap(real, name, paths.templates(), "folder szablonów");
    }

    private static void checkOverlap(Path real, String name, Path other, String label) throws IOException {
        if (!Files.exists(other)) {
            return;
        }
        Path otherReal = realPathOf(other, label);
        if (otherReal.startsWith(real) || real.startsWith(otherReal)) {
            throw overlap(name, label, real);
        }
    }

    private static IOException overlap(String name, String label, Path real) {
        return new IOException("Folder projektu „" + name + "” nakłada się na " + label + " — nic nie usunięto ("
                + real + ")");
    }

    private static Path realPathOf(Path path, String label) throws IOException {
        try {
            return path.toRealPath();
        } catch (IOException e) {
            throw new IOException("Nie można ustalić położenia: " + label + " (" + reasonOf(e) + ")", e);
        }
    }

    /**
     * The failing entry's file name and the reason without the path, which a {@link FileSystemException} message
     * repeats in front of it.
     */
    private static String deleteReasonOf(IOException e) {
        if (e instanceof FileSystemException f && f.getReason() != null && !f.getReason().isBlank()) {
            String entry = entryNameOf(f);
            return entry == null ? f.getReason() : entry + ": " + f.getReason();
        }
        return reasonOf(e);
    }

    private static String entryNameOf(FileSystemException e) {
        if (e.getFile() == null) {
            return null;
        }
        try {
            Path fileName = Path.of(e.getFile()).getFileName();
            return fileName == null ? null : fileName.toString();
        } catch (InvalidPathException ignored) {
            return null;
        }
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
