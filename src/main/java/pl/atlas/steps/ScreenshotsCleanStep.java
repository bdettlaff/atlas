package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.StationPaths;

/**
 * Empties the screenshots folder but keeps the folder itself; creates it when it is missing.
 * <p>
 * Never acts through a link: a screenshots folder that is itself a link is refused, and links inside it are deleted
 * as entries without touching their targets (see {@link SafeFiles}). FR-014 validates the paths once, so a junction
 * planted afterwards could still redirect the folder: right before the first delete the step therefore re-checks its
 * real location against the XAMPP, templates and working folders and lists the children from that checked real path.
 * A junction planted on a parent of the folder is accepted by design (the folder is then reached directly from the
 * parent's real path) and is checked only against those three folders, not against the system rules of FR-014; NIO
 * offers no way to pin the ancestors once resolved, so this residual risk is accepted.
 * Deleting is best effort — one entry that cannot be removed (typically an open file) does not stop the others, and
 * a re-run after closing it converges to an empty folder.
 */
public final class ScreenshotsCleanStep implements StepHandler {

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(paths, "paths");
        Path screenshots = paths.screenshots();
        try {
            Files.createDirectories(screenshots);
        } catch (FileAlreadyExistsException e) {
            // Something that is not a directory already sits on the path (or on one of its parents)
            if (!Files.exists(screenshots, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException("Nie można utworzyć folderu ze screenami (" + reasonOf(e) + ")", e);
            }
        } catch (IOException e) {
            throw new IOException("Nie można utworzyć folderu ze screenami (" + reasonOf(e) + ")", e);
        }
        if (screenshots.toAbsolutePath().getParent() == null) {
            throw new IOException("Folder ze screenami nie może być katalogiem głównym dysku — nic nie usunięto ("
                    + screenshots + ")");
        }
        if (!Files.isSymbolicLink(screenshots) && !Files.isDirectory(screenshots, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Folder ze screenami nie jest folderem (" + screenshots + ")");
        }
        // One real path serves the link check, the overlap check and the listing, so a swap in between cannot redirect
        Path real = SafeFiles.realDirectoryUnlessLink(screenshots).orElseThrow(() -> new IOException(
                "Folder ze screenami jest dowiązaniem — nic nie usunięto (" + screenshots + ")"));

        checkOverlaps(real, paths);
        deleteChildren(real);
    }

    /** Refuses a screenshots folder whose real path overlaps a folder the preparation must not empty. */
    private static void checkOverlaps(Path real, StationPaths paths) throws IOException {
        checkOverlap(real, paths.xampp(), "folder XAMPP", true);
        checkOverlap(real, paths.templates(), "folder szablonów", true);
        // The screenshots folder lives inside the working folder by default, so only the reverse is an overlap
        checkOverlap(real, paths.working(), "folder roboczy", false);
    }

    private static void checkOverlap(Path real, Path other, String label, boolean refuseInside) throws IOException {
        if (!Files.exists(other)) {
            return;
        }
        Path otherReal;
        try {
            otherReal = other.toRealPath();
        } catch (IOException e) {
            throw new IOException("Nie można ustalić położenia: " + label + " (" + reasonOf(e) + ")", e);
        }
        if (otherReal.startsWith(real) || (refuseInside && real.startsWith(otherReal))) {
            throw new IOException("Folder ze screenami nakłada się na " + label + " — nic nie usunięto (" + real
                    + ")");
        }
    }

    /** Deletes every direct child of {@code dir}; the first failure is the reason, the others are suppressed. */
    private static void deleteChildren(Path dir) throws IOException {
        IOException first = null;
        String firstName = null;
        int failed = 0;
        try (DirectoryStream<Path> children = Files.newDirectoryStream(dir)) {
            for (Path child : children) {
                try {
                    SafeFiles.deleteTree(child);
                } catch (IOException e) {
                    failed++;
                    if (first == null) {
                        first = e;
                        firstName = child.getFileName().toString();
                    } else {
                        first.addSuppressed(e);
                    }
                }
            }
        } catch (IOException | DirectoryIteratorException e) {
            IOException cause = e instanceof DirectoryIteratorException d ? d.getCause() : (IOException) e;
            IOException error = new IOException("Nie można odczytać folderu ze screenami (" + reasonOf(cause) + ")",
                    cause);
            if (first != null) {
                error.addSuppressed(first);
            }
            throw error;
        }
        if (first != null) {
            throw new IOException("Nie usunięto elementów: " + failed + " — plik może być otwarty (pierwszy: "
                    + firstName + ": " + deleteReasonOf(first) + ")", first);
        }
    }

    /** The reason without the path, which a {@link FileSystemException} message repeats in front of it. */
    private static String deleteReasonOf(IOException e) {
        if (e instanceof FileSystemException f && f.getReason() != null && !f.getReason().isBlank()) {
            return f.getReason();
        }
        return reasonOf(e);
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
