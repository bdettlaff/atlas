package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.BackendFramework;
import pl.atlas.preparation.DesktopToolkit;
import pl.atlas.preparation.Inf04Part;
import pl.atlas.preparation.PreparationStep;
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.StationPaths;

class ProjectVerifyStepTest {

    @TempDir
    Path root;

    private Path working;
    private Path javaHome;
    private StationPaths paths;
    private final List<List<String>> commands = new ArrayList<>();
    /** Folders that existed while a command ran (temporary output must exist then and be gone afterwards). */
    private final List<Path> seenTemp = new ArrayList<>();
    private CommandResult answer = new CommandResult(0, "", "");

    @BeforeEach
    void setUp() throws IOException {
        working = Files.createDirectories(root.resolve("Desktop"));
        javaHome = root.resolve("jdk");
        paths = new StationPaths(root.resolve("xampp"), root.resolve("screeny"), root.resolve("szablony"), working,
                ProjectNames.defaults());
    }

    private ProjectVerifyStep step(Optional<Path> sdk) {
        CommandRunner runner = (command, stdin, timeout) -> {
            commands.add(command);
            int out = command.indexOf("-d") >= 0 ? command.indexOf("-d") + 1 : command.indexOf("--outDir") + 1;
            if (out > 0) {
                seenTemp.add(Path.of(command.get(out)));
                assertTrue(Files.isDirectory(Path.of(command.get(out))));
            }
            int project = command.indexOf("-p");
            if (project >= 0) {
                Path copy = Path.of(command.get(project + 1));
                seenTemp.add(copy);
                assertTrue(Files.isRegularFile(copy.resolve("local.properties")));
            }
            return answer;
        };
        return new ProjectVerifyStep(runner, javaHome, () -> sdk);
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private static Set<String> listing(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.map(p -> dir.relativize(p).toString().replace('\\', '/')).collect(Collectors.toSet());
        }
    }

    private void verify(PreparationStep create, Optional<Path> sdk) throws Exception {
        step(sdk).run(PreparationStep.projectVerify(create), paths);
    }

    @Test
    void consoleProjectIsCompiledIntoATemporaryFolder() throws Exception {
        Path project = working.resolve("konsola");
        write(project.resolve("src").resolve("Main.java"), "class Main {}");
        write(project.resolve("src").resolve("pl").resolve("A.java"), "class A {}");
        Set<String> before = listing(project);

        verify(PreparationStep.projectCreate(Inf04Part.CONSOLE), Optional.empty());

        List<String> command = commands.get(0);
        assertEquals(javaHome.resolve("bin").resolve("javac.exe").toString(), command.get(0));
        assertEquals(List.of(project.toRealPath().resolve("src").resolve("Main.java").toString(),
                project.toRealPath().resolve("src").resolve("pl").resolve("A.java").toString()),
                command.subList(command.size() - 2, command.size()));
        assertFalse(command.contains("-cp"));
        assertFalse(Files.exists(seenTemp.get(0)));
        assertEquals(before, listing(project));
    }

    @Test
    void javafxVariantCompilesAgainstItsLibJars() throws Exception {
        Path project = working.resolve("desktop-javafx");
        write(project.resolve("src").resolve("Main.java"), "class Main {}");

        verify(PreparationStep.projectCreate(Inf04Part.DESKTOP, DesktopToolkit.JAVAFX,
                BackendFramework.defaultFramework(), true), Optional.empty());

        List<String> command = commands.get(0);
        int cp = command.indexOf("-cp");
        assertEquals(project.toRealPath().resolve("lib") + "\\*", command.get(cp + 1));
    }

    @Test
    void androidProjectIsBuiltOfflineInATemporaryCopy() throws Exception {
        Path project = working.resolve("mobile");
        write(project.resolve("gradle").resolve("wrapper").resolve("gradle-wrapper.jar"), "jar");
        write(project.resolve("settings.gradle.kts"), "x");
        Set<String> before = listing(project);

        verify(PreparationStep.projectCreate(Inf04Part.MOBILE), Optional.of(Path.of("C:\\AndroidStudio")));

        List<String> command = commands.get(0);
        Path copy = seenTemp.get(0);
        assertEquals(List.of(javaHome.resolve("bin").resolve("java.exe").toString(), "-cp",
                copy.resolve("gradle").resolve("wrapper").resolve("gradle-wrapper.jar").toString(),
                "org.gradle.wrapper.GradleWrapperMain", "-p", copy.toString(), "--offline", "--no-daemon", "--quiet",
                "assembleDebug"), command);
        assertFalse(Files.exists(copy));
        assertEquals(before, listing(project));
    }

    @Test
    void androidWithoutSdkIsAnError() throws Exception {
        Files.createDirectories(working.resolve("mobile"));

        IOException e = assertThrows(IOException.class,
                () -> verify(PreparationStep.projectCreate(Inf04Part.MOBILE), Optional.empty()));

        assertTrue(e.getMessage().startsWith("Nie znaleziono Android SDK"), e.getMessage());
        assertEquals(List.of(), commands);
    }

    @Test
    void gradleFailureShowsWhatWentWrong() throws Exception {
        write(working.resolve("mobile").resolve("x.txt"), "x");
        answer = new CommandResult(1, "", "FAILURE: Build failed with an exception.\n\n* What went wrong:\n"
                + "Could not resolve all files for configuration ':app:debugRuntimeClasspath'.\n\n* Try:\n"
                + "> Get more help at https://help.gradle.org.\n");

        IOException e = assertThrows(IOException.class,
                () -> verify(PreparationStep.projectCreate(Inf04Part.MOBILE), Optional.of(root)));

        assertEquals("Build Androida nie powiódł się (Could not resolve all files for configuration "
                + "':app:debugRuntimeClasspath'.)", e.getMessage());
    }

    @Test
    void webFrontendIsBuiltByViteIntoATemporaryFolder() throws Exception {
        Path project = working.resolve("web");
        write(project.resolve("package.json"), "{}");

        verify(PreparationStep.projectCreate(Inf04Part.WEB), Optional.empty());

        List<String> command = commands.get(0);
        Path real = project.toRealPath();
        assertEquals(List.of("node", real.resolve("node_modules").resolve("vite").resolve("bin").resolve("vite.js")
                .toString(), "build", real.toString(), "--outDir", seenTemp.get(0).toString(), "--emptyOutDir",
                "--logLevel", "error"), command);
        assertFalse(Files.exists(seenTemp.get(0)));
    }

    @Test
    void nodeBackendLoadsItsLibraries() throws Exception {
        Path project = working.resolve("backend");
        write(project.resolve("index.js"), "x");

        verify(PreparationStep.projectCreate(Inf04Part.WEB_BACKEND, DesktopToolkit.JAVAFX, BackendFramework.NODE),
                Optional.empty());

        List<String> command = commands.get(0);
        assertEquals("node", command.get(0));
        assertTrue(command.get(2).contains("r('express')") && command.get(2).contains("sqlite3"));
        assertEquals(project.toRealPath().resolve("index.js").toString(), command.get(3));
    }

    @Test
    void djangoBackendRunsCheckWithoutBytecode() throws Exception {
        Path project = working.resolve("backend-django");
        Path python = write(project.resolve(".venv").resolve("Scripts").resolve("python.exe"), "exe");

        verify(PreparationStep.projectCreate(Inf04Part.WEB_BACKEND, DesktopToolkit.JAVAFX, BackendFramework.DJANGO,
                true), Optional.empty());

        Path real = project.toRealPath();
        assertEquals(List.of(real.resolve(".venv").resolve("Scripts").resolve("python.exe").toString(), "-B",
                real.resolve("manage.py").toString(), "check"), commands.get(0));
        assertTrue(Files.exists(python));
    }

    @Test
    void djangoWithoutVenvIsAnError() throws Exception {
        Files.createDirectories(working.resolve("backend"));

        IOException e = assertThrows(IOException.class, () -> verify(PreparationStep.projectCreate(
                Inf04Part.WEB_BACKEND, DesktopToolkit.JAVAFX, BackendFramework.DJANGO), Optional.empty()));

        assertTrue(e.getMessage().startsWith("Projekt Django nie ma środowiska .venv"), e.getMessage());
    }

    @Test
    void missingProjectIsAnError() {
        IOException e = assertThrows(IOException.class,
                () -> verify(PreparationStep.projectCreate(Inf04Part.CONSOLE), Optional.empty()));

        assertTrue(e.getMessage().startsWith("Brak projektu „konsola” do sprawdzenia"), e.getMessage());
    }

    @Test
    void failedCompilationShowsTheFirstCompilerError() throws Exception {
        write(working.resolve("konsola").resolve("src").resolve("Main.java"), "class Main {");
        answer = new CommandResult(1, "", "C:\\Users\\x\\Desktop\\konsola\\src\\Main.java:1: error: reached end of"
                + " file while parsing\nclass Main {\n1 error\n");

        IOException e = assertThrows(IOException.class,
                () -> verify(PreparationStep.projectCreate(Inf04Part.CONSOLE), Optional.empty()));

        assertEquals("Kompilacja nie powiodła się (Main.java:1: error: reached end of file while parsing)",
                e.getMessage());
        assertFalse(Files.exists(seenTemp.get(0)));
    }

    @Test
    void projectThatIsAJunctionIsRefused() throws Exception {
        Path outside = Files.createDirectories(root.resolve("gdzies"));
        Path link = SafeFilesTest.junction(working.resolve("konsola"), outside);
        try {
            IOException e = assertThrows(IOException.class,
                    () -> verify(PreparationStep.projectCreate(Inf04Part.CONSOLE), Optional.empty()));
            assertTrue(e.getMessage().contains("konsola"), e.getMessage());
            assertEquals(List.of(), commands);
        } finally {
            Files.delete(link);
        }
    }
}
