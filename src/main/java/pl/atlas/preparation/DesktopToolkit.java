package pl.atlas.preparation;

/**
 * Technology of the INF.04 desktop project (FR-020); each has its own template subfolder under
 * {@code <templates>\desktopowa}.
 */
public enum DesktopToolkit {
    JAVAFX("JavaFX", "javafx"),
    SWING("Swing", "swing");

    private final String displayName;
    private final String folder;

    DesktopToolkit(String displayName, String folder) {
        this.displayName = displayName;
        this.folder = folder;
    }

    public String displayName() {
        return displayName;
    }

    /** Template subfolder of {@code desktopowa}. */
    public String folder() {
        return folder;
    }

    /** Default choice: JavaFX. */
    public static DesktopToolkit defaultToolkit() {
        return JAVAFX;
    }
}
