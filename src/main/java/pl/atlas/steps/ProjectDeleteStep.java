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
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.StationPaths;

/**
 * Deletes the project folder {@code <working>\<name>} of the step's INF.04 part (FR-007), with the name taken from
 * the validated snapshot (FR-013), and for the desktop and web backend parts also every
 * {@code <working>\<name>-<technology>} folder made when several technologies were created at once (FR-025), so a
 * changed choice leaves no old project behind; each folder is handled as described below.
 * <p>
 * The name is re-checked against the syntax rule of {@link ProjectNames#isValidName} (and must not be
 * {@code bootstrap}) before it is resolved, so an empty, absolute or {@code ..} name can never widen the target.
 * Never acts through a link: a working folder that is itself a link is refused, a project folder that is a link
 * (symlink or junction) is removed as an entry without resolving its target, and links inside the project are deleted
 * as entries (see {@link SafeFiles}). FR-013 validates the location once, so right before the first delete the step
 * re-checks it: the working folder's real path is taken once by {@link SafeFiles#realDirectoryUnlessLink} and the
 * project is reached from it; the project's own real path must be exactly {@code <checked real working>\<name>},
 * must not be the {@code bootstrap} folder and must not overlap the XAMPP, screenshots or templates folders.
 * <p>
 * A leftover {@code <checked real working>\<name>.atlas-nowy} of an interrupted {@link ProjectCreateStep} is removed
 * too (a link there as an entry), also when the project folder itself is missing, so it cannot survive a rename or a
 * part that is no longer prepared.
 * <p>
 * Residual risks, accepted because NIO offers no way to pin a path's ancestors once resolved: a junction planted on
 * an ancestor of the working folder after validation is accepted (the working folder is then reached directly from
 * that ancestor's real path) and is checked only against the XAMPP, screenshots and templates folders, not against
 * the system rules of FR-014; and {@link SafeFiles#deleteTree} resolves the checked real path again, so a parent
 * swapped between the check and the delete is not caught.
 * <p>
 * Deletion stops at the first entry that cannot be removed (typically an open file); a half-deleted project is
 * unusable either way and a re-run after closing it converges.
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
        String baseName = paths.names().forPart(part);
        if (!ProjectNames.isValidName(baseName) || baseName.equalsIgnoreCase(BOOTSTRAP)) {
            throw new IOException("Nieprawidłowa nazwa projektu „" + baseName + "” — nic nie usunięto");
        }
        for (String name : paths.names().folders(part)) {
            deleteProject(name, paths);
        }
    }

    /** Deletes {@code <working>\<name>} and its {@code .atlas-nowy} leftover; {@code name} is a checked name. */
    private static void deleteProject(String name, StationPaths paths) throws IOException {
        Path working = paths.working();
        String leftoverName = name + ProjectCreateStep.NEW_SUFFIX;
        if (!Files.exists(working.resolve(name), LinkOption.NOFOLLOW_LINKS)
                && !Files.exists(working.resolve(leftoverName), LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        // One real path of the working folder serves every later step, so a swap of it cannot redirect them
        Path realWorking = SafeFiles.realDirectoryUnlessLink(working).orElseThrow(() -> new IOException(
                "Folder roboczy jest dowiązaniem — nic nie usunięto (" + working + ")"));

        // A project name contains no dot, so <name>.atlas-nowy is always the create step's interrupted copy
        try {
            SafeFiles.deleteTree(realWorking.resolve(leftoverName));
        } catch (IOException e) {
            throw new IOException("Nie udało się usunąć pozostałości poprzedniego przygotowania (" + reasonOf(e) + ")",
                    e);
        }

        Path target = realWorking.resolve(name);

        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        if (Files.isSymbolicLink(target) || SafeFiles.isLink(target)) {
            // deleteTree removes a link root as an entry, without resolving or touching its target
            try {
                SafeFiles.deleteTree(target);
            } catch (IOException e) {
                throw new IOException("Nie można usunąć projektu „" + name + "” (" + reasonOf(e) + ")", e);
            }
            return;
        }
        if (!Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Folder projektu „" + name + "” nie jest folderem (" + target + ")");
        }
        // One real path serves the re-check and the deletion
        Path real = SafeFiles.realDirectoryUnlessLink(target).orElseThrow(() -> new IOException(
                "Folder projektu „" + name + "” jest dowiązaniem — nic nie usunięto (" + target + ")"));

        checkLocation(real, realWorking, name, paths);

        try {
            SafeFiles.deleteTree(real);
        } catch (IOException e) {
            throw new IOException("Nie usunięto projektu „" + name + "” — zamknij programy, które mogą go używać ("
                    + deleteReasonOf(e) + ")", e);
        }
    }

    /**
     * Refuses a real project path that is not {@code <checked real working>\<name>}, is the bootstrap folder or
     * overlaps a configured folder.
     */
    private static void checkLocation(Path real, Path realWorking, String name, StationPaths paths)
            throws IOException {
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
        if (Files.notExists(other)) {
            return;
        }
        if (!Files.exists(other)) {
            throw new IOException("Nie można ustalić położenia: " + label + " (nie można sprawdzić, czy istnieje)");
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
