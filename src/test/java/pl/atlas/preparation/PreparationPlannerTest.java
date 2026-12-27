package pl.atlas.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class PreparationPlannerTest {

    private static final List<String> COMMON = List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate");

    private static List<String> ids(List<PreparationStep> steps) {
        return steps.stream().map(PreparationStep::id).toList();
    }

    @Test
    void inf03HasOnlyCommonSteps() {
        assertEquals(COMMON, ids(PreparationPlanner.plan(Exam.INF_03, Set.of())));
        assertEquals(COMMON, ids(PreparationPlanner.plan(Exam.INF_03, null)));
    }

    @Test
    void inf03IgnoresNonEmptyParts() {
        assertEquals(COMMON, ids(PreparationPlanner.plan(Exam.INF_03, EnumSet.allOf(Inf04Part.class))));
        assertEquals(Optional.empty(), PreparationPlanner.validate(Exam.INF_03, Set.of()));
    }

    @Test
    void commonStepLabelsArePolish() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_03, Set.of());
        assertEquals("Wyczyść bazy danych MySQL (poza systemowymi)", steps.get(0).label());
        assertEquals("Wyczyść folder ze screenami", steps.get(1).label());
        assertEquals("Odtwórz folder „bootstrap” na pulpicie", steps.get(2).label());
    }

    @Test
    void inf04ConsoleHasSixSteps() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.CONSOLE));
        assertEquals(List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate", "intellij-jdk",
                "project-delete:console", "project-create:console"), ids(steps));
        assertEquals("Skonfiguruj JDK 21 w IntelliJ", steps.get(3).label());
        assertEquals("Usuń projekt — część konsolowa", steps.get(4).label());
        assertEquals("Utwórz projekt — część konsolowa", steps.get(5).label());
    }

    @Test
    void intellijJdkStepOnlyWithConsoleOrDesktop() {
        assertTrue(ids(PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.DESKTOP))).contains("intellij-jdk"));
        assertFalse(ids(PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.MOBILE, Inf04Part.WEB)))
                .contains("intellij-jdk"));
        assertFalse(ids(PreparationPlanner.plan(Exam.INF_03, Set.of())).contains("intellij-jdk"));
    }

    @Test
    void inf04AllPartsFollowDeclarationOrderRegardlessOfSetOrder() {
        Set<Inf04Part> reversed = new LinkedHashSet<>(List.of(
                Inf04Part.WEB, Inf04Part.MOBILE, Inf04Part.DESKTOP, Inf04Part.CONSOLE));
        List<String> expected = List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate", "intellij-jdk",
                "project-delete:console", "project-create:console",
                "project-delete:desktop", "project-create:desktop",
                "project-delete:mobile", "project-create:mobile",
                "project-delete:web", "project-create:web");
        assertEquals(expected, ids(PreparationPlanner.plan(Exam.INF_04, reversed)));
        assertEquals(expected, ids(PreparationPlanner.plan(Exam.INF_04, new HashSet<>(reversed))));
    }

    @Test
    void inf04OnlyWebHasNoConsoleSteps() {
        assertEquals(List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate",
                "project-delete:web", "project-create:web"),
                ids(PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.WEB))));
    }

    @Test
    void inf04WithoutPartsIsRejected() {
        String message = "Zaznacz co najmniej jedną część egzaminu INF.04.";
        assertEquals(Optional.of(message), PreparationPlanner.validate(Exam.INF_04, Set.of()));
        assertEquals(Optional.of(message), PreparationPlanner.validate(Exam.INF_04, null));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> PreparationPlanner.plan(Exam.INF_04, Set.of()));
        assertEquals(message, e.getMessage());
    }

    @Test
    void nullExamIsRejected() {
        assertThrows(NullPointerException.class, () -> PreparationPlanner.validate(null, Set.of()));
        assertThrows(NullPointerException.class, () -> PreparationPlanner.plan(null, Set.of()));
    }

    @Test
    void idsFollowStableFormat() {
        for (PreparationStep step : PreparationPlanner.plan(Exam.INF_04, EnumSet.allOf(Inf04Part.class))) {
            assertTrue(step.id().matches("^[a-z-]+(:[a-z_]+)?(:[a-z]+)?$"), step.id());
        }
    }

    @ParameterizedTest
    @EnumSource(Inf04Part.class)
    void eachPartHasDeleteThenCreateStep(Inf04Part part) {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, Set.of(part));
        String key = part.name().toLowerCase(Locale.ROOT);
        // Console and desktop are preceded by the IntelliJ JDK setup
        int first = part == Inf04Part.CONSOLE || part == Inf04Part.DESKTOP ? 4 : 3;
        PreparationStep delete = steps.get(first);
        PreparationStep create = steps.get(first + 1);

        assertEquals(first + 2, steps.size());
        assertEquals(StepKind.PROJECT_DELETE, delete.kind());
        assertEquals(Optional.of(part), delete.part());
        assertEquals("project-delete:" + key, delete.id());
        assertEquals("Usuń projekt — część " + part.displayName(), delete.label());
        assertEquals(StepKind.PROJECT_CREATE, create.kind());
        assertEquals(Optional.of(part), create.part());
        assertEquals("project-create:" + key, create.id());
        assertEquals("Utwórz projekt — część " + part.displayName()
                + (part == Inf04Part.DESKTOP ? " (JavaFX)" : part == Inf04Part.WEB_BACKEND ? " (Node.js)" : ""),
                create.label());
    }

    @ParameterizedTest
    @EnumSource(DesktopToolkit.class)
    void desktopCreateStepCarriesChosenToolkit(DesktopToolkit toolkit) {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, EnumSet.allOf(Inf04Part.class), toolkit);

        for (PreparationStep step : steps) {
            boolean desktopCreate = step.kind() == StepKind.PROJECT_CREATE
                    && step.part().equals(Optional.of(Inf04Part.DESKTOP));
            assertEquals(desktopCreate ? Optional.of(toolkit) : Optional.empty(), step.toolkit(), step.id());
            if (desktopCreate) {
                assertEquals("project-create:desktop", step.id());
                assertEquals("Utwórz projekt — część desktopowa (" + toolkit.displayName() + ")", step.label());
            }
        }
    }

    @Test
    void defaultToolkitIsJavafx() {
        assertEquals(DesktopToolkit.JAVAFX, DesktopToolkit.defaultToolkit());
        assertEquals(PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.DESKTOP), DesktopToolkit.JAVAFX),
                PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.DESKTOP)));
        assertEquals("JavaFX", DesktopToolkit.JAVAFX.displayName());
        assertEquals("Swing", DesktopToolkit.SWING.displayName());
        assertEquals("javafx", DesktopToolkit.JAVAFX.folder());
        assertEquals("swing", DesktopToolkit.SWING.folder());
    }

    @Test
    void nullToolkitIsRejected() {
        assertThrows(NullPointerException.class,
                () -> PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.DESKTOP), null));
    }

    @Test
    void toolkitOnlyOnDesktopCreateStep() {
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_CREATE,
                Optional.of(Inf04Part.DESKTOP), Optional.empty(), "x"));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_CREATE,
                Optional.of(Inf04Part.CONSOLE), Optional.of(DesktopToolkit.SWING), "x"));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_DELETE,
                Optional.of(Inf04Part.DESKTOP), Optional.of(DesktopToolkit.SWING), "x"));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.MYSQL_CLEAN,
                Optional.empty(), Optional.of(DesktopToolkit.SWING), "x"));
        assertEquals(Optional.empty(),
                PreparationStep.projectCreate(Inf04Part.CONSOLE, DesktopToolkit.SWING).toolkit());
    }

    @Test
    void commonStepsHaveKindsAndNoPart() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_03, Set.of());
        assertEquals(List.of(StepKind.MYSQL_CLEAN, StepKind.SCREENSHOTS_CLEAN, StepKind.BOOTSTRAP_RECREATE),
                steps.stream().map(PreparationStep::kind).toList());
        steps.forEach(step -> assertEquals(Optional.empty(), step.part()));
    }

    @Test
    void stepKindAndPartMustAgree() {
        assertThrows(IllegalArgumentException.class,
                () -> new PreparationStep(StepKind.PROJECT_CREATE, Optional.empty(), "x"));
        assertThrows(IllegalArgumentException.class,
                () -> new PreparationStep(StepKind.MYSQL_CLEAN, Optional.of(Inf04Part.WEB), "x"));
    }

    @Test
    void defaultPartsAreConsoleOnly() {
        assertEquals(EnumSet.of(Inf04Part.CONSOLE), Inf04Part.defaults());
        assertThrows(UnsupportedOperationException.class, () -> Inf04Part.defaults().add(Inf04Part.WEB));
    }

    @Test
    void returnedListIsUnmodifiable() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, Inf04Part.defaults());
        assertThrows(UnsupportedOperationException.class, () -> steps.add(steps.get(0)));
        assertFalse(steps.isEmpty());
    }

    @Test
    void displayNames() {
        assertEquals("INF.03", Exam.INF_03.displayName());
        assertEquals("INF.04", Exam.INF_04.displayName());
        assertEquals("konsolowa", Inf04Part.CONSOLE.displayName());
        assertEquals("desktopowa", Inf04Part.DESKTOP.displayName());
        assertEquals("mobilna", Inf04Part.MOBILE.displayName());
        assertEquals("webowa frontend", Inf04Part.WEB.displayName());
        assertEquals("webowa backend", Inf04Part.WEB_BACKEND.displayName());
        assertEquals("webowa", Inf04Part.WEB.templateFolder());
        assertEquals("webowa-backend", Inf04Part.WEB_BACKEND.templateFolder());
    }

    @Test
    void backendFrameworkIsOnTheBackendCreateStepOnly() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04,
                EnumSet.of(Inf04Part.WEB, Inf04Part.WEB_BACKEND), DesktopToolkit.SWING, BackendFramework.DJANGO);

        assertEquals(List.of("project-delete:web", "project-create:web", "project-delete:web_backend",
                "project-create:web_backend"), steps.stream().skip(3).map(PreparationStep::id).toList());
        PreparationStep create = steps.get(6);
        assertEquals(Optional.of(BackendFramework.DJANGO), create.backend());
        assertEquals("Utwórz projekt — część webowa backend (Django)", create.label());
        assertTrue(steps.stream().limit(6).allMatch(step -> step.backend().isEmpty()));
        assertEquals("Utwórz projekt — część webowa frontend", steps.get(4).label());
    }

    @Test
    void backendFrameworkInvariant() {
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_CREATE,
                Optional.of(Inf04Part.WEB_BACKEND), "x"));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_CREATE,
                Optional.of(Inf04Part.WEB), Optional.empty(), Optional.of(BackendFramework.NODE), "x"));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_DELETE,
                Optional.of(Inf04Part.WEB_BACKEND), Optional.empty(), Optional.of(BackendFramework.NODE), "x"));
        assertThrows(NullPointerException.class, () -> PreparationPlanner.plan(Exam.INF_04,
                Set.of(Inf04Part.WEB_BACKEND), DesktopToolkit.JAVAFX, null));
        assertEquals(BackendFramework.NODE, BackendFramework.defaultFramework());
        assertEquals("Node.js", BackendFramework.NODE.displayName());
        assertEquals("django", BackendFramework.DJANGO.folder());
    }

    @Test
    void bothTechnologiesGetOwnCreateStepsAfterOneDelete() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04,
                EnumSet.of(Inf04Part.DESKTOP, Inf04Part.WEB_BACKEND), EnumSet.allOf(DesktopToolkit.class),
                EnumSet.allOf(BackendFramework.class));

        assertEquals(List.of("intellij-jdk", "project-delete:desktop", "project-create:desktop:javafx",
                "project-create:desktop:swing", "project-delete:web_backend", "project-create:web_backend:node",
                "project-create:web_backend:django"), steps.stream().skip(3).map(PreparationStep::id).toList());
        assertEquals("Utwórz projekt — część desktopowa (Swing)", steps.get(6).label());
        assertTrue(steps.stream().filter(s -> s.kind() == StepKind.PROJECT_CREATE)
                .allMatch(PreparationStep::variantFolder));
        assertEquals(steps.size(), steps.stream().map(PreparationStep::id).distinct().count());
    }

    @Test
    void oneTechnologyKeepsThePlainFolder() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, EnumSet.of(Inf04Part.DESKTOP),
                Set.of(DesktopToolkit.SWING), Set.of(BackendFramework.DJANGO));

        PreparationStep create = steps.get(steps.size() - 1);
        assertEquals("project-create:desktop", create.id());
        assertFalse(create.variantFolder());
        assertEquals(Optional.of(DesktopToolkit.SWING), create.toolkit());
    }

    @Test
    void checkedPartWithoutTechnologyIsRejected() {
        assertEquals(Optional.of("Zaznacz co najmniej jedną technologię części desktopowa."),
                PreparationPlanner.validate(Exam.INF_04, Set.of(Inf04Part.DESKTOP), Set.of(),
                        Set.of(BackendFramework.NODE)));
        assertEquals(Optional.of("Zaznacz co najmniej jedną technologię części webowa backend."),
                PreparationPlanner.validate(Exam.INF_04, Set.of(Inf04Part.WEB_BACKEND), Set.of(DesktopToolkit.JAVAFX),
                        Set.of()));
        assertEquals(Optional.empty(), PreparationPlanner.validate(Exam.INF_04, Set.of(Inf04Part.CONSOLE), Set.of(),
                Set.of()));
        assertEquals(Optional.empty(), PreparationPlanner.validate(Exam.INF_03, Set.of(), Set.of(), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> PreparationPlanner.plan(Exam.INF_04,
                Set.of(Inf04Part.DESKTOP), Set.of(), Set.of(BackendFramework.NODE)));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_CREATE,
                Optional.of(Inf04Part.WEB), Optional.empty(), Optional.empty(), true, "x"));
        assertEquals(List.of("javafx", "swing"), Inf04Part.DESKTOP.variantFolders());
        assertEquals(List.of(), Inf04Part.MOBILE.variantFolders());
    }

    @Test
    void verifyStepFollowsEachCreateStep() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04,
                EnumSet.of(Inf04Part.MOBILE, Inf04Part.WEB_BACKEND), Set.of(DesktopToolkit.JAVAFX),
                EnumSet.allOf(BackendFramework.class), true);

        assertEquals(List.of("project-delete:mobile", "project-create:mobile", "project-verify:mobile",
                "project-delete:web_backend", "project-create:web_backend:node", "project-verify:web_backend:node",
                "project-create:web_backend:django", "project-verify:web_backend:django"),
                steps.stream().skip(3).map(PreparationStep::id).toList());
        PreparationStep verify = steps.get(steps.size() - 1);
        assertEquals("Sprawdź build — część webowa backend (Django)", verify.label());
        assertEquals(Optional.of(BackendFramework.DJANGO), verify.backend());
        assertTrue(verify.variantFolder());
        assertEquals(PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.MOBILE)).size() + 1,
                PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.MOBILE), Set.of(DesktopToolkit.JAVAFX),
                        Set.of(BackendFramework.NODE), true).size());
        assertThrows(IllegalArgumentException.class, () -> PreparationStep.projectVerify(steps.get(3)));
        assertThrows(IllegalArgumentException.class, () -> new PreparationStep(StepKind.PROJECT_VERIFY,
                Optional.of(Inf04Part.DESKTOP), "x"));
    }
}
