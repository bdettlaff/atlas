package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.Objects;
import java.util.Optional;

/**
 * Copies and deletes folder trees without ever acting through a link.
 * <p>
 * A "link" is a symbolic link or a directory whose real path differs from the path it is reached by — which is how
 * Windows junctions are detected, since {@link Files#isSymbolicLink} does not report them and
 * {@link Files#walkFileTree} descends into them. Deleting a link removes only the link entry, never its target's
 * contents; copying skips links.
 */
public final class SafeFiles {

    private SafeFiles() {
    }

    /**
     * Whether {@code path} is a link in the sense {@link #deleteTree} uses: a symbolic link, or a directory whose real
     * path differs from the real path of its parent resolved with its own name (a junction, also one planted on the
     * path itself), or one whose real path cannot be resolved (e.g. a dangling junction). False for a regular file or
     * directory reached directly, for a filesystem root, and for a path that does not exist.
     */
    public static boolean isLink(Path path) {
        Objects.requireNonNull(path, "path");
        if (Files.isSymbolicLink(path)) {
            return true;
        }
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
            return false;
        }
        if (path.toAbsolutePath().getParent() == null) {
            return false;
        }
        return realDirectoryUnlessLink(path).isEmpty();
    }

    /**
     * Real path of {@code path} when it is a directory that is not a link in the sense of {@link #isLink}; empty for a
     * link, a non-directory, a filesystem root or a missing path. Callers act on the returned path, so the value that
     * passed the link check is the one they use and a swap in between cannot redirect them.
     */
    public static Optional<Path> realDirectoryUnlessLink(Path path) {
        Objects.requireNonNull(path, "path");
        if (!Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) || Files.isSymbolicLink(path)) {
            return Optional.empty();
        }
        Path real = realPathOrNull(path);
        return real != null && real.equals(expectedRealPath(path)) ? Optional.of(real) : Optional.empty();
    }

    /**
     * Deletes {@code root} and everything below it. No-op when {@code root} does not exist. When {@code root} itself
     * is a link (symlink or junction), only the link entry is deleted. Inside the tree, every link — including any
     * directory whose real path is not where the walk expects it, i.e. outside the real path of {@code root} — is
     * deleted as an entry without descending into it. A read-only file or directory is made writable when its delete
     * is denied.
     */
    public static void deleteTree(Path root) throws IOException {
        Objects.requireNonNull(root, "root");
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        // The walk starts from the same real path the link check accepted, so a swap in between cannot redirect it.
        Path realRoot = realDirectoryUnlessLink(root).orElse(null);
        if (realRoot == null) {
            deleteEntry(root);
            return;
        }
        Files.walkFileTree(realRoot,new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (isLinkedAway(dir, dir)) {
                    deleteEntry(dir);
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                deleteEntry(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                if (exc != null) {
                    throw exc;
                }
                deleteEntry(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /**
     * Copies the directories and regular files below {@code source} into the new folder {@code target}. Links inside
     * {@code source} (and anything else that is not a directory or regular file) are skipped. {@code target} must not
     * exist; its parent must.
     */
    public static void copyTree(Path source, Path target) throws IOException {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new FileAlreadyExistsException(target.toString());
        }
        Path realSource = realDirectory(source);
        Files.walkFileTree(realSource, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (isLinkedAway(dir, dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                Files.createDirectory(target.resolve(realSource.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isRegularFile()) {
                    Files.copy(file, target.resolve(realSource.relativize(file).toString()));
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Whether {@code dir} is a directory with at least one regular file below it (not counting links). */
    public static boolean containsRegularFile(Path dir) throws IOException {
        Objects.requireNonNull(dir, "dir");
        if (!Files.isDirectory(dir)) {
            return false;
        }
        boolean[] found = {false};
        Files.walkFileTree(dir.toRealPath(), new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                return isLinkedAway(d, d) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                if (attrs.isRegularFile()) {
                    found[0] = true;
                    return FileVisitResult.TERMINATE;
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return found[0];
    }

    private static Path realDirectory(Path dir) throws IOException {
        Path real = dir.toRealPath();
        if (!Files.isDirectory(real, LinkOption.NOFOLLOW_LINKS)) {
            throw new NotDirectoryException(dir.toString());
        }
        return real;
    }

    /** Real path of {@code path}; null when it cannot be resolved (e.g. a dangling junction). */
    private static Path realPathOrNull(Path path) {
        try {
            return path.toRealPath();
        } catch (IOException e) {
            return null;
        }
    }

    /** Real path of the parent resolved with the entry's own name; null when the parent cannot be resolved. */
    private static Path expectedRealPath(Path path) {
        Path parent = path.toAbsolutePath().getParent();
        if (parent == null) {
            return null;
        }
        try {
            return parent.toRealPath().resolve(path.getFileName().toString());
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * True when {@code dir} is a symbolic link or its real path differs from {@code expected} (Windows path equality
     * ignores case). An unresolvable real path (e.g. a dangling junction) also counts as a link.
     */
    private static boolean isLinkedAway(Path dir, Path expected) {
        if (Files.isSymbolicLink(dir) || expected == null) {
            return true;
        }
        try {
            return !dir.toRealPath().equals(expected);
        } catch (IOException e) {
            return true;
        }
    }

    /**
     * Deletes one entry (file, link or empty directory), clearing the read-only attribute if that blocks it. For a
     * hard link that attribute is shared with every other link to the same file, which therefore stays writable
     * (its contents are never touched).
     */
    private static void deleteEntry(Path path) throws IOException {
        try {
            Files.delete(path);
        } catch (AccessDeniedException e) {
            DosFileAttributeView dos =
                    Files.getFileAttributeView(path, DosFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (dos == null || !dos.readAttributes().isReadOnly()) {
                throw e;
            }
            dos.setReadOnly(false);
            Files.delete(path);
        }
    }
}
