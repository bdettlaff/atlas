package pl.atlas.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
}
