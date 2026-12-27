package pl.atlas.preparation;

/**
 * Kind of preparation step. Later changes dispatch on this (and {@link PreparationStep#part()}), not on strings.
 */
public enum StepKind {
    MYSQL_CLEAN("mysql-clean", false),
    SCREENSHOTS_CLEAN("screenshots-clean", false),
    BOOTSTRAP_RECREATE("bootstrap-recreate", false),
    IDE_JDK_SETUP("intellij-jdk", false),
    PROJECT_DELETE("project-delete", true),
    PROJECT_CREATE("project-create", true),
    PROJECT_VERIFY("project-verify", true);

    private final String idPrefix;
    private final boolean perPart;

    StepKind(String idPrefix, boolean perPart) {
        this.idPrefix = idPrefix;
        this.perPart = perPart;
    }

    String idPrefix() {
        return idPrefix;
    }

    /** Whether steps of this kind belong to one INF.04 part. */
    public boolean perPart() {
        return perPart;
    }
}
