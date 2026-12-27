package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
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
import pl.atlas.preparation.StepKind;
import pl.atlas.settings.ProjectNames;
import pl.atlas.settings.StationPaths;

class ProjectCreateStepTest {

    @TempDir
    Path root;

    private Path xampp;
    private Path templates;
    private Path template;
    private Path screenshots;
    private Path working;
    private final ProjectCreateStep step = new ProjectCreateStep();

    @BeforeEach
    void setUp() throws IOException {
        xampp = root.resolve("xampp");
        templates = Files.createDirectories(root.resolve("AtlasSzablony"));
        template = Files.createDirectories(templates.resolve("konsolowa"));
        screenshots = root.resolve("screeny");
        working = Files.createDirectories(root.resolve("Desktop"));
    }

    private static Path write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, content);
    }

    private void fillTemplate() throws IOException {
        write(template.resolve("src").resolve("Main.java"), "public class Main {}");
        write(template.resolve(".idea").resolve("misc.xml"), "<project/>");
        write(template.resolve("konsola.iml"), "<module/>");
        Files.createDirectories(template.resolve("src").resolve("pl").resolve("szkola"));
        Files.write(template.resolve("src").resolve("pl").resolve("szkola").resolve("dane.bin"),
                new byte[] {0, 1, 2, (byte) 0xFF, 10, 13});
    }

    private void run(Inf04Part part) throws Exception {
        run(part, working, ProjectNames.defaults());
    }

    private void run(Inf04Part part, DesktopToolkit toolkit) throws Exception {
        step.run(PreparationStep.projectCreate(part, toolkit),
                new StationPaths(xampp, screenshots, templates, working, ProjectNames.defaults()));
    }

    private void run(Inf04Part part, Path workingPath, ProjectNames names) throws Exception {
        step.run(PreparationStep.projectCreate(part),
                new StationPaths(xampp, screenshots, templates, workingPath, names));
    }

    /** Relative paths of all files and directories below {@code dir}, with '/' separators. */
    private static Set<String> listing(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(p -> !p.equals(dir))
                    .map(p -> dir.relativize(p).toString().replace('\\', '/'))
                    .collect(Collectors.toSet());
        }
    }

    /** Same relative files and folders as the template, and every file with the same bytes. */
    private void assertExactCopyOfTemplate(Path project) throws IOException {
        Set<String> expected = listing(template);
        assertEquals(expected, listing(project));
        for (String relative : expected) {
            Path source = template.resolve(relative);
            if (Files.isRegularFile(source)) {
                assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(project.resolve(relative)), relative);
            }
        }
    }

    private void assertNoFreshSibling(String name) {
        assertFalse(Files.exists(working.resolve(name + ".atlas-nowy"), LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void consoleProjectIsExactCopyOfTemplate() throws Exception {
        fillTemplate();

        run(Inf04Part.CONSOLE);

        assertExactCopyOfTemplate(working.resolve("konsola"));
        assertNoFreshSibling("konsola");
        assertEquals(Set.of("konsola"), listing(working).stream()
                .filter(p -> !p.contains("/")).collect(Collectors.toSet()));
    }

    @Test
    void customNameIsUsed() throws Exception {
        fillTemplate();

        run(Inf04Part.CONSOLE, working, ProjectNames.defaults().with(Inf04Part.CONSOLE, "Zadanie1"));

        assertExactCopyOfTemplate(working.resolve("Zadanie1"));
        assertFalse(Files.exists(working.resolve("konsola"), LinkOption.NOFOLLOW_LINKS));
        assertNoFreshSibling("Zadanie1");
    }

    @Test
    void missingWorkingFolderIsCreated() throws Exception {
        fillTemplate();
        Files.delete(working);

        run(Inf04Part.CONSOLE);

        assertExactCopyOfTemplate(working.resolve("konsola"));
    }

    @Test
    void missingTemplateIsErrorAndNothingCreated() throws Exception {
        Files.delete(template);

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));

        assertEquals("Szablon części konsolowa nie istnieje (" + template + ")", e.getMessage());
        assertEquals(Set.of(), listing(working));
    }

    @Test
    void templateWithOnlyEmptyFoldersIsErrorAndNothingCreated() throws Exception {
        Files.createDirectories(template.resolve("src").resolve("pusty"));

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));

        assertEquals("Szablon części konsolowa jest pusty (" + template + ")", e.getMessage());
        assertEquals(Set.of(), listing(working));
    }

    @Test
    void existingTargetIsErrorAndItsContentsUntouched() throws Exception {
        fillTemplate();
        Path project = working.resolve("konsola");
        write(project.resolve("praca-ucznia.java"), "class Praca {}");

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));

        assertEquals("Folder projektu „konsola” już istnieje — nic nie utworzono (poprzedni projekt nie został "
                + "usunięty)", e.getMessage());
        assertEquals(Set.of("praca-ucznia.java"), listing(project));
        assertEquals("class Praca {}", Files.readString(project.resolve("praca-ucznia.java")));
        assertNoFreshSibling("konsola");
    }

    @Test
    void leftoverOfInterruptedRunIsDeletedAndResultIsExactCopy() throws Exception {
        fillTemplate();
        Path leftover = working.resolve("konsola.atlas-nowy");
        write(leftover.resolve("stary").resolve("smiec.txt"), "stare");
        write(leftover.resolve("src").resolve("Main.java"), "stara wersja");

        run(Inf04Part.CONSOLE);

        assertExactCopyOfTemplate(working.resolve("konsola"));
        assertNoFreshSibling("konsola");
    }

    @Test
    void invalidNamesAreErrorAndNothingCreated() throws Exception {
        fillTemplate();
        Path elsewhere = Files.createDirectories(root.resolve("inny"));

        for (String name : new String[] {"", "..", elsewhere.resolve("projekt").toString(), "bootstrap"}) {
            Exception e = assertThrows(Exception.class,
                    () -> run(Inf04Part.CONSOLE, working, ProjectNames.defaults().with(Inf04Part.CONSOLE, name)));

            assertEquals("Nieprawidłowa nazwa projektu „" + name + "” — nic nie utworzono", e.getMessage());
        }
        assertEquals(Set.of(), listing(working));
        assertEquals(Set.of(), listing(elsewhere));
    }

    @Test
    void invalidNameDoesNotCreateMissingWorkingFolder() throws Exception {
        fillTemplate();
        Files.delete(working);

        assertThrows(Exception.class,
                () -> run(Inf04Part.CONSOLE, working, ProjectNames.defaults().with(Inf04Part.CONSOLE, "..")));

        assertFalse(Files.exists(working, LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void workingFolderThatIsJunctionIsErrorAndTargetUntouched() throws Exception {
        fillTemplate();
        Path unprotected = Files.createDirectories(root.resolve("niechroniony"));
        Files.delete(working);
        Path link = SafeFilesTest.junction(working, unprotected);

        Exception e;
        try {
            e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));
        } finally {
            Files.delete(link); // removes only the junction
        }

        assertEquals("Folder roboczy jest dowiązaniem — nic nie utworzono (" + link + ")", e.getMessage());
        assertEquals(Set.of(), listing(unprotected));
    }

    @Test
    void templateInsideWorkingViaJunctionIsErrorAndNothingCreated() throws Exception {
        Path inside = working.resolve("szablon");
        write(inside.resolve("Main.java"), "public class Main {}");
        Files.delete(template);

        for (Path linkTarget : new Path[] {inside, working, root}) {
            SafeFilesTest.junction(template, linkTarget);
            Exception e;
            try {
                e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));
            } finally {
                Files.delete(template); // removes only the junction
            }

            assertTrue(e.getMessage().startsWith("Szablon części konsolowa nie może leżeć w folderze roboczym ani go "
                    + "zawierać ("), e.getMessage());
            assertEquals(Set.of("szablon", "szablon/Main.java"), listing(working));
        }
    }

    @Test
    void linkInsideTemplateIsSkippedInCopy() throws Exception {
        fillTemplate();
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie kopiowac");
        Path link = SafeFilesTest.junction(template.resolve("skrot"), outside);

        try {
            run(Inf04Part.CONSOLE);
        } finally {
            Files.delete(link); // removes only the junction
        }

        Path project = working.resolve("konsola");
        assertFalse(Files.exists(project.resolve("skrot"), LinkOption.NOFOLLOW_LINKS));
        assertExactCopyOfTemplate(project);
        assertEquals(Set.of("wazne.txt"), listing(outside));
    }

    @Test
    void desktopProjectIsExactCopyOfItsJavafxTemplate() throws Exception {
        Path desktopTemplate = templates.resolve("desktopowa").resolve("javafx");
        write(desktopTemplate.resolve("src").resolve("Main.java"), "public class Main extends Application {}");
        write(desktopTemplate.resolve(".idea").resolve("libraries").resolve("javafx.xml"), "<component/>");
        Files.createDirectories(desktopTemplate.resolve("lib"));
        Files.write(desktopTemplate.resolve("lib").resolve("javafx-base-21.0.13-win.jar"),
                new byte[] {'P', 'K', 3, 4, 0, (byte) 0xFF});
        write(templates.resolve("desktopowa").resolve("swing").resolve("src").resolve("Main.java"), "swing");

        run(Inf04Part.DESKTOP, DesktopToolkit.JAVAFX);

        Path project = working.resolve("desktop");
        assertEquals(listing(desktopTemplate), listing(project));
        assertArrayEquals(Files.readAllBytes(desktopTemplate.resolve("lib").resolve("javafx-base-21.0.13-win.jar")),
                Files.readAllBytes(project.resolve("lib").resolve("javafx-base-21.0.13-win.jar")));
        assertNoFreshSibling("desktop");
        assertFalse(Files.exists(working.resolve("konsola"), LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void desktopProjectIsExactCopyOfItsSwingTemplate() throws Exception {
        Path swingTemplate = templates.resolve("desktopowa").resolve("swing");
        write(swingTemplate.resolve("src").resolve("Main.java"), "public class Main extends JFrame {}");
        write(swingTemplate.resolve("desktop.iml"), "<module/>");
        write(templates.resolve("desktopowa").resolve("javafx").resolve("lib").resolve("javafx-base.jar"), "fx");

        run(Inf04Part.DESKTOP, DesktopToolkit.SWING);

        Path project = working.resolve("desktop");
        assertEquals(Set.of("src", "src/Main.java", "desktop.iml"), listing(project));
        assertEquals("public class Main extends JFrame {}", Files.readString(project.resolve("src").resolve("Main.java")));
        assertNoFreshSibling("desktop");
    }

    @Test
    void desktopProjectUsesCustomName() throws Exception {
        write(templates.resolve("desktopowa").resolve("javafx").resolve("src").resolve("Main.java"), "x");

        run(Inf04Part.DESKTOP, working, ProjectNames.defaults().with(Inf04Part.DESKTOP, "okienka"));

        assertEquals(Set.of("src", "src/Main.java"), listing(working.resolve("okienka")));
    }

    @Test
    void missingToolkitTemplateIsError() throws Exception {
        write(templates.resolve("desktopowa").resolve("javafx").resolve("src").resolve("Main.java"), "x");
        Path swingTemplate = templates.resolve("desktopowa").resolve("swing");

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.DESKTOP, DesktopToolkit.SWING));

        assertEquals("Szablon części desktopowa (Swing) nie istnieje (" + swingTemplate + ")", e.getMessage());
        assertEquals(Set.of(), listing(working));
    }

    @Test
    void emptyDesktopTemplateIsError() throws Exception {
        Path desktopTemplate = Files.createDirectories(templates.resolve("desktopowa").resolve("javafx").resolve("lib"));

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.DESKTOP));

        assertEquals("Szablon części desktopowa (JavaFX) jest pusty (" + desktopTemplate.getParent() + ")",
                e.getMessage());
        assertEquals(Set.of(), listing(working));
    }

    @Test
    void desktopStepWithoutToolkitIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_CREATE,
                Optional.of(Inf04Part.DESKTOP), "Utwórz projekt — część desktopowa"));
    }

    @Test
    void mobileProjectIsExactCopyOfItsTemplate() throws Exception {
        Path mobileTemplate = templates.resolve("mobilna");
        write(mobileTemplate.resolve("settings.gradle.kts"), "rootProject.name = \"mobile\"");
        write(mobileTemplate.resolve("app").resolve("src").resolve("main").resolve("java").resolve("com")
                .resolve("example").resolve("mobile").resolve("MainActivity.java"), "public class MainActivity {}");
        Path wrapperJar = mobileTemplate.resolve("gradle").resolve("wrapper").resolve("gradle-wrapper.jar");
        Files.createDirectories(wrapperJar.getParent());
        Files.write(wrapperJar, new byte[] {'P', 'K', 3, 4, 0, (byte) 0xFF});

        run(Inf04Part.MOBILE);

        Path project = working.resolve("mobile");
        assertEquals(listing(mobileTemplate), listing(project));
        assertArrayEquals(Files.readAllBytes(wrapperJar),
                Files.readAllBytes(project.resolve("gradle").resolve("wrapper").resolve("gradle-wrapper.jar")));
        assertNoFreshSibling("mobile");
        assertFalse(Files.exists(working.resolve("konsola"), LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void mobileProjectUsesCustomName() throws Exception {
        write(templates.resolve("mobilna").resolve("build.gradle.kts"), "plugins {}");

        run(Inf04Part.MOBILE, working, ProjectNames.defaults().with(Inf04Part.MOBILE, "aplikacja"));

        assertEquals(Set.of("build.gradle.kts"), listing(working.resolve("aplikacja")));
    }

    @Test
    void emptyMobileTemplateIsError() throws Exception {
        Path mobileTemplate = Files.createDirectories(templates.resolve("mobilna").resolve("app"));

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.MOBILE));

        assertEquals("Szablon części mobilna jest pusty (" + mobileTemplate.getParent() + ")", e.getMessage());
        assertEquals(Set.of(), listing(working));
    }

    @Test
    void webProjectIsExactCopyOfItsTemplate() throws Exception {
        Path webTemplate = templates.resolve("webowa");
        write(webTemplate.resolve("package.json"), "{\"name\": \"web\", \"private\": true}");
        write(webTemplate.resolve("src").resolve("App.jsx"), "export default function App() {}");
        write(webTemplate.resolve("node_modules").resolve(".bin").resolve("vite.cmd"), "@node vite.js %*");
        Path nativeFile = webTemplate.resolve("node_modules").resolve("@rolldown").resolve("binding-win32-x64-msvc")
                .resolve("rolldown-binding.win32-x64-msvc.node");
        Files.createDirectories(nativeFile.getParent());
        Files.write(nativeFile, new byte[] {'M', 'Z', 0, (byte) 0x90, 0, (byte) 0xFF});

        run(Inf04Part.WEB);

        Path project = working.resolve("web");
        assertEquals(listing(webTemplate), listing(project));
        assertArrayEquals(Files.readAllBytes(nativeFile),
                Files.readAllBytes(project.resolve(webTemplate.relativize(nativeFile))));
        assertNoFreshSibling("web");
        assertFalse(Files.exists(working.resolve("konsola"), LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void webProjectUsesCustomName() throws Exception {
        write(templates.resolve("webowa").resolve("index.html"), "<html></html>");

        run(Inf04Part.WEB, working, ProjectNames.defaults().with(Inf04Part.WEB, "strona"));

        assertEquals(Set.of("index.html"), listing(working.resolve("strona")));
    }

    @Test
    void emptyWebTemplateIsError() throws Exception {
        Path webTemplate = Files.createDirectories(templates.resolve("webowa").resolve("node_modules"));

        Exception e = assertThrows(Exception.class, () -> run(Inf04Part.WEB));

        assertEquals("Szablon części webowa frontend jest pusty (" + webTemplate.getParent() + ")", e.getMessage());
        assertEquals(Set.of(), listing(working));
    }

    @Test
    void overlapWithMissingWorkingFolderIsErrorAndWorkingFolderNotCreated() throws Exception {
        write(root.resolve("szablon").resolve("Main.java"), "public class Main {}");
        Files.delete(working);
        Files.delete(template);
        // The template contains the (not yet existing) working folder
        SafeFilesTest.junction(template, root);

        Exception e;
        try {
            e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));
        } finally {
            Files.delete(template); // removes only the junction
        }

        assertTrue(e.getMessage().startsWith("Szablon części konsolowa nie może leżeć w folderze roboczym ani go "
                + "zawierać ("), e.getMessage());
        assertFalse(Files.exists(working, LinkOption.NOFOLLOW_LINKS));
    }

    @Test
    void leftoverThatIsJunctionIsRemovedAsEntryAndResultIsExactCopy() throws Exception {
        fillTemplate();
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie usuwac");
        SafeFilesTest.junction(working.resolve("konsola.atlas-nowy"), outside);

        run(Inf04Part.CONSOLE);

        assertExactCopyOfTemplate(working.resolve("konsola"));
        assertNoFreshSibling("konsola");
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void leftoverThatIsRegularFileIsRemovedAndCopyWorks() throws Exception {
        fillTemplate();
        write(working.resolve("konsola.atlas-nowy"), "plik zamiast folderu");

        run(Inf04Part.CONSOLE);

        assertExactCopyOfTemplate(working.resolve("konsola"));
        assertNoFreshSibling("konsola");
    }

    @Test
    void targetThatIsJunctionIsErrorAndLinkTargetUntouched() throws Exception {
        fillTemplate();
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie usuwac");
        Path link = SafeFilesTest.junction(working.resolve("konsola"), outside);

        Exception e;
        try {
            e = assertThrows(Exception.class, () -> run(Inf04Part.CONSOLE));
        } finally {
            Files.delete(link); // removes only the junction
        }

        assertEquals("Folder projektu „konsola” już istnieje — nic nie utworzono (poprzedni projekt nie został "
                + "usunięty)", e.getMessage());
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertNoFreshSibling("konsola");
    }

    @Test
    void freshCopySwappedForJunctionBeforeMoveIsRemovedAsEntryAndTargetUntouched() throws Exception {
        fillTemplate();
        Path outside = Files.createDirectories(root.resolve("na-zewnatrz"));
        write(outside.resolve("wazne.txt"), "nie usuwac");
        ProjectCreateStep swapping = new ProjectCreateStep(fresh -> {
            SafeFiles.deleteTree(fresh);
            try {
                SafeFilesTest.junction(fresh, outside);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException(ex);
            }
        });

        Exception e = assertThrows(Exception.class, () -> swapping.run(PreparationStep.projectCreate(
                Inf04Part.CONSOLE), new StationPaths(xampp, screenshots, templates, working)));

        assertEquals("Projekt „konsola” został podmieniony na dowiązanie — usunięto je, nic nie utworzono",
                e.getMessage());
        assertFalse(Files.exists(working.resolve("konsola"), LinkOption.NOFOLLOW_LINKS));
        assertNoFreshSibling("konsola");
        assertEquals(Set.of("wazne.txt"), listing(outside));
        assertEquals("nie usuwac", Files.readString(outside.resolve("wazne.txt")));
    }

    @Test
    void stepWithoutPartIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> step.run(PreparationStep.SCREENSHOTS_CLEAN,
                new StationPaths(xampp, screenshots, templates, working)));
    }

    /** Records the commands; answers them from {@code results} in order (null entry: the program cannot start). */
    private static final class FakeRunner implements CommandRunner {
        final List<List<String>> commands = new ArrayList<>();
        final List<CommandResult> results;

        FakeRunner(CommandResult... results) {
            this.results = new ArrayList<>(java.util.Arrays.asList(results));
        }

        @Override
        public CommandResult run(List<String> command, String stdin, java.time.Duration timeout) throws IOException {
            commands.add(command);
            CommandResult result = results.remove(0);
            if (result == null) {
                throw new IOException("Cannot run program \"" + command.get(0) + "\"");
            }
            return result;
        }
    }

    private static final CommandResult OK = new CommandResult(0, "", "");

    private Path backendTemplate(BackendFramework framework) throws IOException {
        Path dir = templates.resolve("webowa-backend").resolve(framework.folder());
        write(dir.resolve(framework == BackendFramework.NODE ? "index.js" : "manage.py"), "x");
        return dir;
    }

    private Path wheels() throws IOException {
        Path dir = templates.resolve("python-offline").resolve("wheels");
        write(dir.resolve("django-5.2.20-py3-none-any.whl"), "zip");
        return dir;
    }

    private void runBackend(BackendFramework framework, CommandRunner runner) throws Exception {
        new ProjectCreateStep(fresh -> { }, runner).run(
                PreparationStep.projectCreate(Inf04Part.WEB_BACKEND, DesktopToolkit.JAVAFX, framework),
                new StationPaths(xampp, screenshots, templates, working, ProjectNames.defaults()));
    }

    @Test
    void nodeBackendIsCopiedWithoutRunningAnything() throws Exception {
        template = backendTemplate(BackendFramework.NODE);
        write(template.resolve("node_modules").resolve("express").resolve("package.json"), "{}");
        FakeRunner runner = new FakeRunner();

        runBackend(BackendFramework.NODE, runner);

        assertExactCopyOfTemplate(working.resolve("backend"));
        assertEquals(List.of(), runner.commands);
    }

    @Test
    void djangoBackendGetsVenvWithDjangoFromBundledWheels() throws Exception {
        template = backendTemplate(BackendFramework.DJANGO);
        Path wheels = wheels();
        FakeRunner runner = new FakeRunner(OK, OK);

        runBackend(BackendFramework.DJANGO, runner);

        Path project = working.toRealPath().resolve("backend");
        assertExactCopyOfTemplate(project);
        assertEquals(List.of(
                List.of("py", "-3", "-m", "venv", project.resolve(".venv").toString()),
                List.of(project.resolve(".venv").resolve("Scripts").resolve("python.exe").toString(), "-m", "pip",
                        "install", "--no-index", "--find-links", wheels.toString(), "--disable-pip-version-check",
                        "--no-cache-dir", "django")), runner.commands);
    }

    @Test
    void djangoFallsBackToPythonWhenTheLauncherIsMissing() throws Exception {
        template = backendTemplate(BackendFramework.DJANGO);
        wheels();
        FakeRunner runner = new FakeRunner(null, OK, OK);

        runBackend(BackendFramework.DJANGO, runner);

        assertEquals("python", runner.commands.get(1).get(0));
        assertEquals(3, runner.commands.size());
    }

    @Test
    void djangoWithoutPythonFailsAndKeepsTheProject() throws Exception {
        template = backendTemplate(BackendFramework.DJANGO);
        wheels();

        IOException e = assertThrows(IOException.class,
                () -> runBackend(BackendFramework.DJANGO, new FakeRunner(null, null)));

        assertTrue(e.getMessage().startsWith("Nie znaleziono Pythona"), e.getMessage());
        assertTrue(Files.isRegularFile(working.resolve("backend").resolve("manage.py")));
    }

    @Test
    void djangoWithoutWheelsFailsBeforeRunningAnything() throws Exception {
        template = backendTemplate(BackendFramework.DJANGO);
        FakeRunner runner = new FakeRunner();

        IOException e = assertThrows(IOException.class, () -> runBackend(BackendFramework.DJANGO, runner));

        assertTrue(e.getMessage().startsWith("Brak paczek Django"), e.getMessage());
        assertEquals(List.of(), runner.commands);
    }

    @Test
    void failedPipNamesTheReasonAndThePythonVersion() throws Exception {
        template = backendTemplate(BackendFramework.DJANGO);
        wheels();
        FakeRunner runner = new FakeRunner(OK, new CommandResult(1, "",
                "Looking in links\nERROR: No matching distribution found for django\n"));

        IOException e = assertThrows(IOException.class, () -> runBackend(BackendFramework.DJANGO, runner));

        assertEquals("Nie udało się zainstalować Django w .venv (ERROR: No matching distribution found for django)"
                + " (Django 5.2 wymaga Pythona 3.10 lub nowszego)", e.getMessage());
    }

    @Test
    void failedVenvStopsBeforePip() throws Exception {
        template = backendTemplate(BackendFramework.DJANGO);
        wheels();
        FakeRunner runner = new FakeRunner(new CommandResult(9009, "Python was not found", ""));

        IOException e = assertThrows(IOException.class, () -> runBackend(BackendFramework.DJANGO, runner));

        assertEquals("Nie udało się utworzyć środowiska .venv (Python was not found)", e.getMessage());
        assertEquals(1, runner.commands.size());
    }

    @Test
    void emptyBackendTemplateNamesTheFramework() throws Exception {
        Files.createDirectories(templates.resolve("webowa-backend").resolve("django"));

        IOException e = assertThrows(IOException.class,
                () -> runBackend(BackendFramework.DJANGO, new FakeRunner()));

        assertTrue(e.getMessage().startsWith("Szablon części webowa backend (Django) jest pusty"), e.getMessage());
    }

    @Test
    void severalTechnologiesGoToTheirOwnFolders() throws Exception {
        Path node = backendTemplate(BackendFramework.NODE);
        Path django = backendTemplate(BackendFramework.DJANGO);
        wheels();
        StationPaths paths = new StationPaths(xampp, screenshots, templates, working, ProjectNames.defaults());
        ProjectCreateStep withRunner = new ProjectCreateStep(fresh -> { }, new FakeRunner(OK, OK));

        withRunner.run(PreparationStep.projectCreate(Inf04Part.WEB_BACKEND, DesktopToolkit.JAVAFX,
                BackendFramework.NODE, true), paths);
        withRunner.run(PreparationStep.projectCreate(Inf04Part.WEB_BACKEND, DesktopToolkit.JAVAFX,
                BackendFramework.DJANGO, true), paths);

        template = node;
        assertExactCopyOfTemplate(working.resolve("backend-node"));
        template = django;
        assertExactCopyOfTemplate(working.resolve("backend-django"));
        assertFalse(Files.exists(working.resolve("backend")));
    }

    @Test
    void severalDesktopToolkitsGoToTheirOwnFolders() throws Exception {
        template = Files.createDirectories(templates.resolve("desktopowa").resolve("swing"));
        fillTemplate();

        step.run(PreparationStep.projectCreate(Inf04Part.DESKTOP, DesktopToolkit.SWING,
                BackendFramework.defaultFramework(), true),
                new StationPaths(xampp, screenshots, templates, working, ProjectNames.defaults()));

        assertExactCopyOfTemplate(working.resolve("desktop-swing"));
        assertNoFreshSibling("desktop-swing");
    }
}
