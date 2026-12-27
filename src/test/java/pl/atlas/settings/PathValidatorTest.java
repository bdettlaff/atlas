package pl.atlas.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.atlas.preparation.Inf04Part;

class PathValidatorTest {

    @TempDir
    Path root;

    private SystemLocations locations;
    private PathValidator validator;
    private Path xampp;
    private Path templates;
    private Path desktop;
    private Path screenshots;

    @BeforeEach
    void setUp() throws IOException {
        locations = new SystemLocations(
                root.resolve("Users").resolve("jan"),
                root.resolve("Windows"),
                root.resolve("Program Files"),
                root.resolve("Program Files (x86)"),
                root.resolve("ProgramData"));
        validator = new PathValidator(locations);

        xampp = Files.createDirectories(root.resolve("xampp"));
        templates = Files.createDirectories(root.resolve("AtlasSzablony"));
        for (String sub : StationPaths.TEMPLATE_SUBFOLDERS) {
            Files.createDirectories(templates.resolve(sub));
        }
        desktop = Files.createDirectories(locations.userProfile().resolve("Desktop"));
        screenshots = desktop.resolve("screeny");
    }

    private StationPaths valid() {
        return new StationPaths(xampp, screenshots, templates, desktop);
    }

    private List<String> validate(Path x, Path s, Path t, Path w) {
        return validator.validate(new StationPaths(x, s, t, w));
    }

    private List<String> withWorking(Path working) {
        return validate(xampp, root.resolve("screeny"), templates, working);
    }

    private static void assertContains(List<String> errors, String expected) {
        assertTrue(errors.contains(expected), () -> "expected \"" + expected + "\" in " + errors);
    }

    // --- valid layout ---

    @Test
    void defaultsLikeLayoutIsValid() {
        assertEquals(List.of(), validator.validate(valid()));
    }

    @Test
    void desktopIsAllowedAsWorkingFolder() {
        assertEquals(List.of(), withWorking(desktop));
    }

    @Test
    void insideProgramDataIsAllowedButNotInsideAtlasData() {
        assertEquals(List.of(), withWorking(locations.programData().resolve("Inne")));
        assertContains(withWorking(locations.atlasData().resolve("x")),
                "Folder roboczy: ścieżka leży w lokalizacji systemowej (" + locations.atlasData()
                        + ") i jest niedozwolona");
    }

    @Test
    void comparisonIsCaseInsensitiveAndNormalized() {
        Path windowsUpper = root.resolve("WINDOWS").resolve("x").resolve("..");
        assertContains(withWorking(windowsUpper),
                "Folder roboczy: ścieżka systemowa (" + locations.windows() + ") jest niedozwolona");
    }

    // --- absolute ---

    @Test
    void relativePathRejected() {
        List<String> errors = withWorking(Path.of("projekty"));
        assertContains(errors, "Folder roboczy: ścieżka musi być bezwzględna (projekty)");
        assertEquals(1, errors.size());
    }

    // --- system locations ---

    @Test
    void driveRootRejected() {
        Path driveRoot = root.getRoot();
        assertContains(validate(driveRoot, screenshots, templates, desktop),
                "Folder XAMPP: katalog główny dysku (" + driveRoot + ") jest niedozwolony");
        assertContains(validate(xampp, screenshots, templates, driveRoot),
                "Folder roboczy: katalog główny dysku (" + driveRoot + ") jest niedozwolony");
    }

    @Test
    void eachProtectedLocationRejectedWhenEqual() {
        for (Path p : List.of(locations.windows(), locations.programFiles(), locations.programFilesX86(),
                locations.programData(), locations.profilesRoot(), locations.userProfile(), locations.appData(),
                locations.gradle(), locations.m2(), locations.android(), locations.atlasData())) {
            assertContains(withWorking(p), "Folder roboczy: ścieżka systemowa (" + p + ") jest niedozwolona");
        }
    }

    @Test
    void pathContainingProtectedLocationRejected() {
        // the temp root contains Windows, Program Files, the profiles root...
        List<String> errors = withWorking(root);
        assertTrue(errors.stream().anyMatch(e -> e.startsWith("Folder roboczy: ścieżka zawiera lokalizację systemową")),
                errors::toString);
        // the profiles root equals a protected location and contains the profile
        assertContains(withWorking(locations.profilesRoot()),
                "Folder roboczy: ścieżka systemowa (" + locations.profilesRoot() + ") jest niedozwolona");
    }

    @Test
    void pathsInsideProtectedLocationsRejected() {
        for (Path p : List.of(locations.windows(), locations.programFiles(), locations.programFilesX86(),
                locations.appData(), locations.gradle(), locations.m2(), locations.android(),
                locations.atlasData())) {
            assertContains(withWorking(p.resolve("sub")),
                    "Folder roboczy: ścieżka leży w lokalizacji systemowej (" + p + ") i jest niedozwolona");
        }
    }

    @Test
    void systemRuleAppliesToEveryField() {
        Path inWindows = locations.windows().resolve("x");
        String reason = ": ścieżka leży w lokalizacji systemowej (" + locations.windows() + ") i jest niedozwolona";
        assertContains(validate(inWindows, screenshots, templates, desktop), "Folder XAMPP" + reason);
        assertContains(validate(xampp, inWindows, templates, desktop), "Folder ze screenami" + reason);
        assertContains(validate(xampp, screenshots, inWindows, desktop), "Folder szablonów" + reason);
    }

    // --- overlaps ---

    @Test
    void templatesInsideWorkingRejected() {
        Path inner = desktop.resolve("szablony");
        assertContains(validate(xampp, screenshots, inner, desktop),
                "Folder szablonów nie może leżeć w folderze roboczym");
    }

    @Test
    void workingInsideTemplatesRejected() {
        assertContains(validate(xampp, root.resolve("screeny"), templates, templates.resolve("konsolowa")),
                "Folder szablonów nie może zawierać folderu roboczego");
    }

    @Test
    void xamppEqualToWorkingRejected() {
        assertContains(validate(xampp, screenshots, templates, xampp),
                "Folder XAMPP nie może być tym samym folderem co folder roboczy");
    }

    @Test
    void xamppAndTemplatesOverlapReportedOnce() {
        List<String> errors = validate(xampp, screenshots, xampp.resolve("szablony"), desktop);
        assertContains(errors, "Folder XAMPP nie może zawierać folderu szablonów");
        assertFalse(errors.stream().anyMatch(e -> e.startsWith("Folder szablonów nie może")), errors::toString);
    }

    @Test
    void screenshotsInsideWorkingAllowed() {
        assertEquals(List.of(), validate(xampp, desktop.resolve("a").resolve("screeny"), templates, desktop));
    }

    @Test
    void screenshotsEqualToWorkingRejected() {
        assertContains(validate(xampp, desktop, templates, desktop),
                "Folder ze screenami nie może być tym samym folderem co folder roboczy");
    }

    @Test
    void workingInsideScreenshotsRejected() {
        assertContains(validate(xampp, desktop, templates, desktop.resolve("praca")),
                "Folder ze screenami nie może zawierać folderu roboczego");
    }

    @Test
    void screenshotsInsideTemplatesRejected() {
        assertContains(validate(xampp, templates.resolve("screeny"), templates, desktop),
                "Folder szablonów nie może zawierać folderu ze screenami");
    }

    // --- existence ---

    @Test
    void missingXamppRejected() {
        Path missing = root.resolve("brak-xampp");
        assertEquals(List.of("Folder XAMPP: folder nie istnieje (" + missing + ")"),
                validate(missing, screenshots, templates, desktop));
    }

    @Test
    void missingTemplatesRejected() {
        Path missing = root.resolve("brak-szablonow");
        assertEquals(List.of("Folder szablonów: folder nie istnieje (" + missing + ")"),
                validate(xampp, screenshots, missing, desktop));
    }

    @Test
    void eachMissingTemplateSubfolderRejected() throws IOException {
        for (String sub : StationPaths.TEMPLATE_SUBFOLDERS) {
            Files.delete(templates.resolve(sub));
            assertEquals(List.of("Folder szablonów: brak podfolderu „" + sub + "”"), validator.validate(valid()));
            Files.createDirectories(templates.resolve(sub));
        }
    }

    @Test
    void missingScreenshotsAndWorkingAllowed() {
        Path working = root.resolve("nowy-roboczy");
        assertEquals(List.of(), validate(xampp, working.resolve("screeny"), templates, working));
        assertFalse(Files.exists(working));
    }

    // --- aliases Windows resolves when opening a path (F1) ---

    private static String badName(String field, String name) {
        return field + ": nazwa „" + name + "” jest niedozwolona (kropka/spacja na końcu lub znak ~)";
    }

    @Test
    void trailingDotElementRejected() {
        assertContains(withWorking(Path.of("C:/Windows.")), badName("Folder roboczy", "Windows."));
        assertContains(withWorking(Path.of("C:/Windows./Temp")), badName("Folder roboczy", "Windows."));
        assertContains(validate(xampp, screenshots, templates.resolve("a."), desktop),
                badName("Folder szablonów", "a."));
    }

    @Test
    void shortNameElementRejected() {
        assertContains(withWorking(root.resolve("AB~1").resolve("x")), badName("Folder roboczy", "AB~1"));
    }

    @Test
    void trailingDotResolvedToRealWindowsRejected() {
        Path realWindows = Path.of("C:", "Windows");
        Assumptions.assumeTrue(Files.isDirectory(realWindows));
        PathValidator real = new PathValidator(new SystemLocations(locations.userProfile(), realWindows,
                locations.programFiles(), locations.programFilesX86(), locations.programData()));
        List<String> errors = real.validate(new StationPaths(xampp, screenshots, templates,
                Path.of("C:/Windows./Temp/atlas")));
        assertContains(errors, "Folder roboczy: ścieżka leży w lokalizacji systemowej (" + realWindows.toAbsolutePath()
                + ") i jest niedozwolona");
    }

    @Test
    void pathThroughJunctionCheckedAgainstTarget() throws IOException, InterruptedException {
        Path windows = Files.createDirectories(locations.windows());
        Path link = junction(root.resolve("skrot"), windows);
        assertContains(withWorking(link.resolve("sub")),
                "Folder roboczy: ścieżka leży w lokalizacji systemowej (" + windows + ") i jest niedozwolona");
    }

    @Test
    void overlapThroughJunctionRejected() throws IOException, InterruptedException {
        Path link = junction(root.resolve("xampp-skrot"), xampp);
        assertContains(validate(xampp, link.resolve("screeny"), templates, desktop),
                "Folder XAMPP nie może zawierać folderu ze screenami");
    }

    @Test
    void realPathComparisonIsCaseInsensitiveAndReportedOnce() throws IOException {
        Files.createDirectories(root.resolve("windows")); // on-disk case differs from locations.windows()
        String expected = "Folder roboczy: ścieżka leży w lokalizacji systemowej (" + locations.windows()
                + ") i jest niedozwolona";
        List<String> errors = withWorking(root.resolve("WINDOWS").resolve("sub"));
        assertContains(errors, expected);
        assertEquals(1, errors.stream().filter(expected::equals).count(), errors::toString);
    }

    /** Creates a directory junction (no admin rights needed); skips the test when that is not possible. */
    private static Path junction(Path link, Path target) throws IOException, InterruptedException {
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

    // --- UNC paths to this computer (F2) ---

    @Test
    void loopbackAndAdminShareUncRejected() {
        PathValidator named = new PathValidator(new SystemLocations(locations.userProfile(), locations.windows(),
                locations.programFiles(), locations.programFilesX86(), locations.programData(), "STANOWISKO-7",
                List.of(), List.of(), List.of()));
        String expected = "Folder ze screenami: ścieżka sieciowa do tego komputera lub udział administracyjny ($) "
                + "jest niedozwolona";
        for (String unc : List.of("\\\\localhost\\C$\\x", "\\\\127.0.0.1\\share\\x", "\\\\stanowisko-7\\share\\x",
                "\\\\server\\D$\\x")) {
            List<String> errors = named.validate(new StationPaths(xampp, Path.of(unc), templates, desktop));
            assertEquals(List.of(expected), errors, unc);
        }
    }

    @Test
    void networkShareAllowedForScreenshots() {
        assertEquals(List.of(), validate(xampp, Path.of("\\\\server\\share\\x"), templates, desktop));
    }

    // --- other user profiles (F3) ---

    @Test
    void otherProfilesRejected() {
        for (Path p : List.of(locations.profilesRoot().resolve("Public").resolve("x"),
                locations.profilesRoot().resolve("Other").resolve("Desktop"))) {
            assertContains(withWorking(p), "Folder roboczy: folder innego profilu użytkownika (" + p
                    + ") jest niedozwolony");
        }
        assertEquals(List.of(), validate(xampp, locations.userProfile().resolve("Desktop").resolve("screeny"),
                templates, root.resolve("praca")));
    }

    // --- fixed protected locations (F4) ---

    @Test
    void extraProtectedRootsApplied() {
        Path win2 = root.resolve("Win2");
        Path data2 = root.resolve("Data2");
        Path users2 = root.resolve("Users2");
        validator = new PathValidator(new SystemLocations(locations.userProfile(), locations.windows(),
                locations.programFiles(), locations.programFilesX86(), locations.programData(), "",
                List.of(win2), List.of(data2), List.of(users2)));
        assertContains(withWorking(win2), "Folder roboczy: ścieżka systemowa (" + win2 + ") jest niedozwolona");
        assertContains(withWorking(win2.resolve("x")),
                "Folder roboczy: ścieżka leży w lokalizacji systemowej (" + win2 + ") i jest niedozwolona");
        assertContains(withWorking(data2), "Folder roboczy: ścieżka systemowa (" + data2 + ") jest niedozwolona");
        assertEquals(List.of(), withWorking(data2.resolve("x")));
        assertContains(withWorking(users2), "Folder roboczy: ścieżka systemowa (" + users2 + ") jest niedozwolona");
        Path otherProfile = users2.resolve("anna");
        assertContains(withWorking(otherProfile),
                "Folder roboczy: folder innego profilu użytkownika (" + otherProfile + ") jest niedozwolony");
    }

    // --- project names (FR-013) ---

    private static final String CHARACTERS =
            "dozwolone litery, cyfry, „_” i „-”, na początku litera, do 50 znaków";

    private List<String> withName(Inf04Part part, String name) {
        return withNames(ProjectNames.defaults().with(part, name));
    }

    private List<String> withNames(ProjectNames names) {
        return validator.validate(new StationPaths(xampp, screenshots, templates, desktop, names));
    }

    @Test
    void defaultNamesAreValid() {
        assertEquals(ProjectNames.defaults(), valid().names());
        assertEquals(ProjectNames.defaults(), StationPaths.defaults(locations).names());
        assertEquals(List.of(), withNames(ProjectNames.defaults()));
    }

    @Test
    void blankNameRejected() {
        assertEquals(List.of("Nazwa projektu (część konsolowa): nazwa jest wymagana"),
                withName(Inf04Part.CONSOLE, ""));
        assertEquals(List.of("Nazwa projektu (część webowa frontend): nazwa jest wymagana"), withName(Inf04Part.WEB, "  "));
    }

    @Test
    void illegalCharactersRejected() {
        for (String name : List.of("1web", "_web", "-web", "moja strona", "web.", "strona.www", "a/b", "a\\b",
                "..", "zażółć", "WEB~1", "a".repeat(51))) {
            assertEquals(List.of("Nazwa projektu (część webowa frontend): " + CHARACTERS), withName(Inf04Part.WEB, name),
                    name);
        }
    }

    @Test
    void reservedDeviceNamesRejected() {
        for (String name : List.of("CON", "con", "PRN", "Aux", "NUL", "COM0", "COM1", "com9", "LPT0", "LPT1",
                "lpt9")) {
            assertEquals(List.of("Nazwa projektu (część mobilna): " + CHARACTERS),
                    withName(Inf04Part.MOBILE, name), name);
        }
        assertEquals(List.of(), withName(Inf04Part.MOBILE, "CONSOLE"));
        assertEquals(List.of(), withName(Inf04Part.MOBILE, "COM10"));
    }

    @Test
    void digitsUnderscoreAndHyphenAccepted() {
        assertEquals(List.of(), withNames(new ProjectNames(Map.of(
                Inf04Part.CONSOLE, "konsola_2024",
                Inf04Part.DESKTOP, "desktop-app",
                Inf04Part.MOBILE, "M",
                Inf04Part.WEB, "w" + "e".repeat(49),
                Inf04Part.WEB_BACKEND, "b" + "e".repeat(49)))));
    }

    @Test
    void duplicateNameRejectedIgnoringCase() {
        assertEquals(List.of("Nazwa projektu (część webowa frontend): taka sama jak dla części „desktopowa”"),
                withName(Inf04Part.WEB, "DESKTOP"));
        List<String> errors = withNames(ProjectNames.defaults()
                .with(Inf04Part.DESKTOP, "projekt")
                .with(Inf04Part.MOBILE, "projekt")
                .with(Inf04Part.WEB, "Projekt"));
        assertEquals(List.of("Nazwa projektu (część mobilna): taka sama jak dla części „desktopowa”",
                "Nazwa projektu (część webowa frontend): taka sama jak dla części „desktopowa”"), errors);
    }

    @Test
    void bootstrapReservedIgnoringCase() {
        assertEquals(List.of("Nazwa projektu (część konsolowa): zarezerwowana dla folderu „bootstrap”"),
                withName(Inf04Part.CONSOLE, "Bootstrap"));
    }

    @Test
    void nameMatchingScreenshotsFolderRejected() {
        // screenshots at <working>\screeny; Windows compares names case-insensitively
        assertEquals(List.of("Nazwa projektu (część webowa frontend): folder projektu pokrywa się z folderem ze screenami"),
                withName(Inf04Part.WEB, "Screeny"));
    }

    @Test
    void projectFolderContainingScreenshotsRejected() {
        assertEquals(List.of("Nazwa projektu (część webowa frontend): folder projektu pokrywa się z folderem ze screenami"),
                validate(xampp, desktop.resolve("web").resolve("screeny"), templates, desktop));
    }

    @Test
    void projectFolderOverlappingXamppRejected() throws IOException {
        Path work = root.resolve("praca");
        String expected = "Nazwa projektu (część konsolowa): folder projektu pokrywa się z folderem XAMPP";
        // equal
        assertContains(validate(Files.createDirectories(work.resolve("konsola")), root.resolve("screeny"),
                templates, work), expected);
        // project folder contains XAMPP
        assertContains(validate(Files.createDirectories(work.resolve("konsola").resolve("xampp")),
                root.resolve("screeny"), templates, work), expected);
        // project folder inside XAMPP (working = XAMPP)
        assertContains(validate(xampp, root.resolve("screeny"), templates, xampp), expected);
    }

    @Test
    void projectFolderThatIsJunctionOutsideWorkingRejected() throws IOException, InterruptedException {
        Path outside = Files.createDirectories(root.resolve("dane"));
        junction(desktop.resolve("web"), outside);
        assertEquals(List.of("Nazwa projektu (część webowa frontend): folder projektu jest dowiązaniem prowadzącym poza folder "
                + "roboczy (" + outside.toRealPath() + ")"), withNames(ProjectNames.defaults()));
    }

    @Test
    void projectFolderThatIsJunctionToSystemLocationRejected() throws IOException, InterruptedException {
        Path windows = Files.createDirectories(locations.windows());
        junction(desktop.resolve("konsola"), windows);
        assertContains(withNames(ProjectNames.defaults()), "Nazwa projektu (część konsolowa): folder projektu: "
                + "ścieżka systemowa (" + windows + ") jest niedozwolona");
    }

    @Test
    void projectFolderOverlappingTemplatesRejected() {
        String expected = "Nazwa projektu (część desktopowa): folder projektu pokrywa się z folderem szablonów";
        // project folder inside templates
        assertContains(validate(xampp, root.resolve("screeny"), templates, templates.resolve("x")), expected);
        // project folder equal to templates (<root>\AtlasSzablony)
        assertContains(validator.validate(new StationPaths(xampp, root.resolve("screeny"), templates, root,
                ProjectNames.defaults().with(Inf04Part.DESKTOP, "atlasszablony"))), expected);
    }

    @Test
    void environmentLocationsIncludeFixedDefaults() {
        SystemLocations env = SystemLocations.fromEnvironment();
        assertTrue(env.notInside().containsAll(List.of(Path.of("C:\\Windows"), Path.of("C:\\Program Files"),
                Path.of("C:\\Program Files (x86)"))), env.notInside()::toString);
        assertTrue(env.notEqualOrContain().containsAll(List.of(Path.of("C:\\ProgramData"), Path.of("C:\\Users"))),
                env.notEqualOrContain()::toString);
        assertTrue(env.profilesRoots().contains(Path.of("C:\\Users")), env.profilesRoots()::toString);
    }

    @Test
    void templatesLocationIgnoresMissingFolderButKeepsSafetyRules() {
        Path missing = root.resolve("NoweSzablony");
        assertEquals(List.of(), validator.validateTemplatesLocation(
                new StationPaths(xampp, screenshots, missing, desktop)));
        assertTrue(validator.validateTemplatesLocation(valid()).isEmpty());

        assertContains(validator.validateTemplatesLocation(
                        new StationPaths(xampp, screenshots, locations.windows(), desktop)),
                "Folder szablonów: ścieżka systemowa (" + locations.windows() + ") jest niedozwolona");
        assertContains(validator.validateTemplatesLocation(
                        new StationPaths(xampp, screenshots, desktop.resolve("szablony"), desktop)),
                "Folder szablonów nie może leżeć w folderze roboczym");
        assertContains(validator.validateTemplatesLocation(
                        new StationPaths(xampp, screenshots, Path.of("szablony"), desktop)),
                "Folder szablonów: ścieżka musi być bezwzględna (szablony)");
    }

    @Test
    void nameClashingWithAnotherPartsTechnologyFolderRejected() {
        // Both desktop toolkits at once create desktop-javafx and desktop-swing (FR-025)
        assertEquals(List.of("Nazwa projektu (część webowa frontend): taka sama jak dla części „desktopowa”"),
                withName(Inf04Part.WEB, "Desktop-Swing"));
        assertEquals(List.of("Nazwa projektu (część webowa backend): taka sama jak dla części „konsolowa”"),
                withNames(ProjectNames.defaults().with(Inf04Part.CONSOLE, "srv-node").with(Inf04Part.WEB_BACKEND,
                        "srv")));
    }

    @Test
    void technologyFolderMatchingScreenshotsFolderRejected() {
        assertEquals(List.of("Nazwa projektu (część webowa backend): folder projektu pokrywa się z folderem ze screenami"),
                validator.validate(new StationPaths(xampp, desktop.resolve("backend-django"), templates, desktop,
                        ProjectNames.defaults())));
    }
}
