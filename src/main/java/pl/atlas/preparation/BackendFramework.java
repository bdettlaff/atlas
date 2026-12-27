package pl.atlas.preparation;

/**
 * Technology of the INF.04 web backend project (FR-025); each has its own template subfolder under
 * {@code <templates>\webowa-backend}.
 */
public enum BackendFramework {
    NODE("Node.js", "node"),
    DJANGO("Django", "django");

    private final String displayName;
    private final String folder;

    BackendFramework(String displayName, String folder) {
        this.displayName = displayName;
        this.folder = folder;
    }

    public String displayName() {
        return displayName;
    }

    /** Template subfolder of {@code webowa-backend}. */
    public String folder() {
        return folder;
    }

    /** Default choice: Node.js. */
    public static BackendFramework defaultFramework() {
        return NODE;
    }
}
