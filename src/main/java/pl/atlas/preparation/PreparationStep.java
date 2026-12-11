package pl.atlas.preparation;

import java.util.Locale;

/**
 * One preparation step, described but not executed. Behaviour is attached later by {@code id}.
 */
public record PreparationStep(String id, String label) {

    static final PreparationStep MYSQL_CLEAN =
            new PreparationStep("mysql-clean", "Wyczyść bazy danych MySQL (poza systemowymi)");
    static final PreparationStep SCREENSHOTS_CLEAN =
            new PreparationStep("screenshots-clean", "Wyczyść folder ze screenami");
    static final PreparationStep BOOTSTRAP_RECREATE =
            new PreparationStep("bootstrap-recreate", "Odtwórz folder „bootstrap” na pulpicie");

    static PreparationStep projectDelete(Inf04Part part) {
        return new PreparationStep("project-delete:" + key(part),
                "Usuń projekt — część " + part.displayName());
    }

    static PreparationStep projectCreate(Inf04Part part) {
        return new PreparationStep("project-create:" + key(part),
                "Utwórz projekt — część " + part.displayName());
    }

    private static String key(Inf04Part part) {
        return part.name().toLowerCase(Locale.ROOT);
    }
}
