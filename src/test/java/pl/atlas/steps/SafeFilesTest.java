package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.DosFileAttributeView;
import java.util.Optional;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafeFilesTest {

    @TempDir
    Path root;

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    /** A folder outside the tree under test, with one file. */
    private Path outsideWithFile() throws IOException {
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie usuwac");
        return outside;
    }

    // --- deleteTree ---

    @Test
    void deleteTreeRemovesNestedTree() throws IOException {
        Path tree = root.resolve("drzewo");
        write(tree.resolve("a.txt"), "a");
        write(tree.resolve("sub").resolve("deep").resolve("b.txt"), "b");
        Files.createDirectories(tree.resolve("pusty"));

        SafeFiles.deleteTree(tree);

        assertFalse(Files.exists(tree));
        assertTrue(Files.isDirectory(root));
    }

    @Test
    void deleteTreeOnMissingPathIsNoOp() throws IOException {
        SafeFiles.deleteTree(root.resolve("brak"));
        assertTrue(Files.isDirectory(root));
    }

    @Test
    void deleteTreeClearsReadOnlyFiles() throws IOException {
        Path tree = root.resolve("drzewo");
        Path file = write(tree.resolve("tylko-odczyt.txt"), "x");
        DosFileAttributeView dos = Files.getFileAttributeView(file, DosFileAttributeView.class);
        Assumptions.assumeTrue(dos != null, "DOS attributes not available");
        dos.setReadOnly(true);

        SafeFiles.deleteTree(tree);

        assertFalse(Files.exists(tree));
    }

    @Test
    void deleteTreeClearsReadOnlyDirectories() throws IOException {
        Path tree = root.resolve("drzewo");
        Path dir = write(tree.resolve("tylko-odczyt").resolve("a.txt"), "a").getParent();
        DosFileAttributeView dos = Files.getFileAttributeView(dir, DosFileAttributeView.class);
        Assumptions.assumeTrue(dos != null, "DOS attributes not available");
        dos.setReadOnly(true);

        SafeFiles.deleteTree(tree);

        assertFalse(Files.exists(tree));
    }

    @Test
    void deleteTreeOnJunctionDeletesOnlyTheJunction()throws IOException, InterruptedException {
        Path outside = outsideWithFile();
        Path link = junction(root.resolve("skrot"), outside);

        SafeFiles.deleteTree(link);

        assertFalse(Files.exists(link, LinkOption.NOFOLLOW_LINKS));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void junctionNestedInTreeIsRemovedWithoutDeletingTarget() throws IOException, InterruptedException {
        Path outside = outsideWithFile();
        Path tree = root.resolve("drzewo");
        write(tree.resolve("a.txt"), "a");
        junction(Files.createDirectories(tree.resolve("sub")).resolve("skrot"), outside);

        SafeFiles.deleteTree(tree);

        assertFalse(Files.exists(tree, LinkOption.NOFOLLOW_LINKS));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void junctionToAncestorInTreeDoesNotLoop() throws IOException, InterruptedException {
        Path tree = root.resolve("drzewo");
        write(tree.resolve("a.txt"), "a");
        junction(tree.resolve("petla"), tree);

        SafeFiles.deleteTree(tree);

        assertFalse(Files.exists(tree, LinkOption.NOFOLLOW_LINKS));
    }

    // --- isLink ---

    @Test
    void isLinkFalseForPlainDirectoryFileAndMissingPath() throws IOException {
        Path dir = Files.createDirectories(root.resolve("katalog"));
        Path file = write(dir.resolve("plik.txt"), "x");

        assertFalse(SafeFiles.isLink(dir));
        assertFalse(SafeFiles.isLink(file));
        assertFalse(SafeFiles.isLink(root.resolve("brak")));
    }

    @Test
    void isLinkTrueForJunctionAndPathThroughIt() throws IOException, InterruptedException {
        Path outside = outsideWithFile();
        Path link = junction(root.resolve("skrot"), outside);

        assertTrue(SafeFiles.isLink(link));
        // a directory reached through a junction on its parent is reached directly from that parent's real path
        Files.createDirectories(outside.resolve("sub"));
        assertFalse(SafeFiles.isLink(link.resolve("sub")));
    }

    @Test
    void realDirectoryUnlessLinkReturnsRealPathOnlyForPlainDirectory() throws IOException, InterruptedException {
        Path dir = Files.createDirectories(root.resolve("katalog"));
        Path outside = outsideWithFile();
        Path link = junction(root.resolve("skrot"), outside);

        assertEquals(Optional.of(dir.toRealPath()), SafeFiles.realDirectoryUnlessLink(dir));
        assertEquals(Optional.empty(), SafeFiles.realDirectoryUnlessLink(link));
        assertEquals(Optional.empty(), SafeFiles.realDirectoryUnlessLink(write(dir.resolve("plik.txt"), "x")));
        assertEquals(Optional.empty(), SafeFiles.realDirectoryUnlessLink(root.resolve("brak")));
    }

    // --- copyTree ---

    @Test
    void copyTreeCopiesNestedFiles() throws IOException {
        Path source = root.resolve("zrodlo");
        write(source.resolve("a.txt"), "a");
        write(source.resolve("css").resolve("bootstrap.min.css"), "body{}");
        Files.createDirectories(source.resolve("pusty"));
        Path target = root.resolve("cel");

        SafeFiles.copyTree(source, target);

        assertEquals("a", Files.readString(target.resolve("a.txt")));
        assertEquals("body{}", Files.readString(target.resolve("css").resolve("bootstrap.min.css")));
        assertTrue(Files.isDirectory(target.resolve("pusty")));
        assertEquals("a", Files.readString(source.resolve("a.txt")));
    }

    @Test
    void copyTreeRefusesExistingTarget() throws IOException {
        Path source = root.resolve("zrodlo");
        write(source.resolve("a.txt"), "a");
        Path target = Files.createDirectories(root.resolve("cel"));
        write(target.resolve("stary.txt"), "s");

        assertThrows(FileAlreadyExistsException.class, () -> SafeFiles.copyTree(source, target));
        assertEquals("s", Files.readString(target.resolve("stary.txt")));
        assertFalse(Files.exists(target.resolve("a.txt")));
    }

    @Test
    void copyTreeSkipsJunctionsInSource() throws IOException, InterruptedException {
        Path outside = outsideWithFile();
        Path source = root.resolve("zrodlo");
        write(source.resolve("a.txt"), "a");
        junction(source.resolve("skrot"), outside);
        Path target = root.resolve("cel");

        SafeFiles.copyTree(source, target);

        assertEquals("a", Files.readString(target.resolve("a.txt")));
        assertFalse(Files.exists(target.resolve("skrot"), LinkOption.NOFOLLOW_LINKS));
    }

    // --- containsRegularFile ---

    @Test
    void containsRegularFileFindsNestedFileOnly() throws IOException {
        Path dir = Files.createDirectories(root.resolve("katalog").resolve("pusty"));
        assertFalse(SafeFiles.containsRegularFile(root.resolve("katalog")));
        assertFalse(SafeFiles.containsRegularFile(root.resolve("brak")));

        write(dir.resolve("plik.txt"), "x");
        assertTrue(SafeFiles.containsRegularFile(root.resolve("katalog")));
    }

    @Test
    void containsRegularFileIgnoresFilesBehindJunctions() throws IOException, InterruptedException {
        Path outside = outsideWithFile();
        Path dir = Files.createDirectories(root.resolve("katalog"));
        junction(dir.resolve("skrot"), outside);

        assertFalse(SafeFiles.containsRegularFile(dir));
    }

    /** Creates a directory junction (no admin rights needed); skips the test when that is not possible. */
    static Path junction(Path link, Path target) throws IOException, InterruptedException {
        int exit;
        try {
            Process process = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
                    .redirectErrorStream(true)
                    .start();
            process.getInputStream().readAllBytes();
            exit = process.waitFor();
        } catch (IOException e) {
            exit = -1;
        }
        Assumptions.assumeTrue(exit == 0 && Files.isDirectory(link), "mklink /J not available");
        return link;
    }
}
