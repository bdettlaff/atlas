package pl.atlas.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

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
    void inf04ConsoleHasFiveSteps() {
        List<PreparationStep> steps = PreparationPlanner.plan(Exam.INF_04, Set.of(Inf04Part.CONSOLE));
        assertEquals(List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate",
                "project-delete:console", "project-create:console"), ids(steps));
        assertEquals("Usuń projekt — część konsolowa", steps.get(3).label());
        assertEquals("Utwórz projekt — część konsolowa", steps.get(4).label());
    }

    @Test
    void inf04AllPartsFollowDeclarationOrderRegardlessOfSetOrder() {
        Set<Inf04Part> reversed = new LinkedHashSet<>(List.of(
                Inf04Part.WEB, Inf04Part.MOBILE, Inf04Part.DESKTOP, Inf04Part.CONSOLE));
        List<String> expected = List.of("mysql-clean", "screenshots-clean", "bootstrap-recreate",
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
    void idsAreUniqueWithinPlan() {
        List<String> ids = ids(PreparationPlanner.plan(Exam.INF_04, EnumSet.allOf(Inf04Part.class)));
        assertEquals(ids.size(), new HashSet<>(ids).size());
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
        assertEquals("desktopowa", Inf04Part.DESKTOP.displayName());
        assertEquals("mobilna", Inf04Part.MOBILE.displayName());
        assertEquals("webowa", Inf04Part.WEB.displayName());
    }
}
