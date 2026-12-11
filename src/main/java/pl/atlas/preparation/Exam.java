package pl.atlas.preparation;

/**
 * Exam the station is prepared for.
 */
public enum Exam {
    INF_03("INF.03"),
    INF_04("INF.04");

    private final String displayName;

    Exam(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
