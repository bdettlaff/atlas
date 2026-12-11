package pl.atlas.preparation;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Parts of the INF.04 exam. Declaration order is the execution order.
 */
public enum Inf04Part {
    CONSOLE("konsolowa"),
    DESKTOP("desktopowa"),
    MOBILE("mobilna"),
    WEB("webowa");

    private final String displayName;

    Inf04Part(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    /** Default selection: console part only. Returns an unmodifiable set. */
    public static Set<Inf04Part> defaults() {
        return Collections.unmodifiableSet(EnumSet.of(CONSOLE));
    }
}
