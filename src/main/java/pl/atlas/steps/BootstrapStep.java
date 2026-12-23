package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;

import pl.atlas.preparation.PreparationStep;
import pl.atlas.preparation.StepHandler;
import pl.atlas.settings.StationPaths;

/**
 * Recreates {@code <working>\bootstrap} as an exact copy of {@code <templates>\bootstrap}.
 * <p>
 * The existing folder is never deleted before the new copy is complete and the old folder has been renamed away;
 * the rename doubles as the probe for files locked inside it. On failure only what this run created
 * ({@code bootstrap.atlas-nowy}) is removed and the original stays in place. Leftover sibling folders of an
 * interrupted run are deleted first, so a re-run always converges. Links are never followed when deleting
 * (see {@link SafeFiles}).
 */
public final class BootstrapStep implements StepHandler {

    static final String FOLDER = "bootstrap";
    static final String NEW_FOLDER = FOLDER + ".atlas-nowy";
    static final String OLD_FOLDER = FOLDER + ".atlas-stary";

    @Override
    public void run(PreparationStep step, StationPaths paths) throws Exception {
        Objects.requireNonNull(paths, "paths");
        Path template = paths.templates().resolve(FOLDER);
        if (!Files.isDirectory(template)) {
            throw new IOException("Szablon bootstrap nie istnieje (" + template + ")");
        }
        if (!SafeFiles.containsRegularFile(template)) {
            throw new IOException("Szablon bootstrap jest pusty (" + template + ")");
        }

        Path working = paths.working();
        Files.createDirectories(working);
        Path target = checkedChild(working, FOLDER);
        Path fresh = checkedChild(working, NEW_FOLDER);
        Path old = checkedChild(working, OLD_FOLDER);

        SafeFiles.deleteTree(fresh);
        SafeFiles.deleteTree(old);

        try {
            SafeFiles.copyTree(template, fresh);
        } catch (IOException e) {
            deleteCreated(fresh, e);
            throw new IOException("Nie udało się skopiować szablonu bootstrap (" + reasonOf(e) + ")", e);
        }

        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            try {
                Files.move(target, old);
            } catch (IOException e) {
                deleteCreated(fresh, e);
                throw new IOException("Nie można zastąpić folderu bootstrap — plik może być otwarty ("
                        + reasonOf(e) + ")", e);
            }
        }

        try {
            Files.move(fresh, target);
        } catch (IOException e) {
            restoreOriginal(old, target, e);
            deleteCreated(fresh, e);
            throw new IOException("Nie udało się umieścić nowego folderu bootstrap (" + reasonOf(e) + ")", e);
        }

        try {
            SafeFiles.deleteTree(old);
        } catch (IOException e) {
            throw new IOException("Nowy folder bootstrap gotowy, ale nie udało się usunąć poprzedniego ("
                    + reasonOf(e) + ")", e);
        }
    }

    /**
     * Re-checks, right before touching anything, that {@code working\name} really lies in the working folder:
     * the real path of its parent must equal the real path of the working folder and its name must be exactly
     * {@code name}.
     */
    private static Path checkedChild(Path working, String name) throws IOException {
        Path child = working.resolve(name);
        if (!name.equals(child.getFileName().toString())
                || !child.getParent().toRealPath().equals(working.toRealPath())) {
            throw new IOException("Nieprawidłowa lokalizacja folderu " + name + " (" + child + ")");
        }
        return child;
    }

    /** Puts the original folder back after a failed swap; best effort, any failure is attached to {@code cause}. */
    private static void restoreOriginal(Path old, Path target, IOException cause) {
        if (Files.exists(old, LinkOption.NOFOLLOW_LINKS) && !Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            try {
                Files.move(old, target);
            } catch (IOException e) {
                cause.addSuppressed(e);
            }
        }
    }

    /** Removes the folder this run created; best effort, any failure is attached to {@code cause}. */
    private static void deleteCreated(Path fresh, IOException cause) {
        try {
            SafeFiles.deleteTree(fresh);
        } catch (IOException e) {
            cause.addSuppressed(e);
        }
    }

    private static String reasonOf(IOException e) {
        String message = e.getMessage();
        return message == null || message.isBlank() ? e.getClass().getSimpleName() : message;
    }
}
