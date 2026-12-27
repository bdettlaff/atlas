package pl.atlas.preparation;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Parts of the INF.04 exam. Declaration order is the execution order. The frontend part keeps its constant, step id
 * and template folder {@code webowa} from before FR-025, so existing settings and templates stay valid.
 */
public enum Inf04Part {
    CONSOLE("konsolowa", "konsolowa"),
    DESKTOP("desktopowa", "desktopowa"),
    MOBILE("mobilna", "mobilna"),
    WEB("webowa frontend", "webowa"),
    WEB_BACKEND("webowa backend", "webowa-backend");

    private final String displayName;
    private final String templateFolder;

    Inf04Part(String displayName, String templateFolder) {
        this.displayName = displayName;
        this.templateFolder = templateFolder;
    }

    public String displayName() {
        return displayName;
    }

    /** Folder of this part's template inside the templates folder. */
    public String templateFolder() {
        return templateFolder;
    }

    /**
     * Template subfolders of the technologies this part can be created in, which are also the suffixes of their
     * project folders when several are created at once (FR-025): {@code javafx}, {@code swing} for the desktop part,
     * {@code node}, {@code django} for the web backend part, none for the others.
     */
    public List<String> variantFolders() {
        return switch (this) {
            case DESKTOP -> Arrays.stream(DesktopToolkit.values()).map(DesktopToolkit::folder).toList();
            case WEB_BACKEND -> Arrays.stream(BackendFramework.values()).map(BackendFramework::folder).toList();
            default -> List.of();
        };
    }

    /** Default selection: console part only. Returns an unmodifiable set. */
    public static Set<Inf04Part> defaults() {
        return Collections.unmodifiableSet(EnumSet.of(CONSOLE));
    }
}
