package pl.atlas.preparation;

import java.util.Collections;
import java.util.EnumSet;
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

    /** Default selection: console part only. Returns an unmodifiable set. */
    public static Set<Inf04Part> defaults() {
        return Collections.unmodifiableSet(EnumSet.of(CONSOLE));
    }
}
