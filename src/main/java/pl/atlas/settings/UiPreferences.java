package pl.atlas.settings;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;

import pl.atlas.preparation.BackendFramework;
import pl.atlas.preparation.DesktopToolkit;

/**
 * Choices remembered between runs for the teacher's convenience (FR-021), kept in the user preferences (registry on
 * Windows) apart from the validated {@code settings.properties}. A missing or unknown value means the default; a
 * failed write is reported on stderr and otherwise ignored, so it never blocks the UI.
 */
public class UiPreferences {

    private static final String DESKTOP_TOOLKIT_KEY = "desktop.toolkit";
    private static final String BACKEND_FRAMEWORK_KEY = "web.backend";
    private static final String VERIFY_BUILDS_KEY = "verify.builds";

    private final Preferences node;

    public UiPreferences(Preferences node) {
        this.node = Objects.requireNonNull(node, "node");
    }

    /** Production wiring: user node {@code pl/atlas}. */
    public static UiPreferences createDefault() {
        return new UiPreferences(Preferences.userRoot().node("pl/atlas"));
    }

    /** The desktop toolkits checked last time (FR-021, FR-025), or {@link DesktopToolkit#defaultToolkit()}. */
    public Set<DesktopToolkit> desktopToolkits() {
        Set<DesktopToolkit> toolkits = read(DESKTOP_TOOLKIT_KEY, DesktopToolkit.class);
        return toolkits.isEmpty() ? EnumSet.of(DesktopToolkit.defaultToolkit()) : toolkits;
    }

    public void setDesktopToolkits(Set<DesktopToolkit> toolkits) {
        write(DESKTOP_TOOLKIT_KEY, toolkits, "technologii części desktopowej");
    }

    /** The web backend frameworks checked last time (FR-025), or {@link BackendFramework#defaultFramework()}. */
    public Set<BackendFramework> backendFrameworks() {
        Set<BackendFramework> frameworks = read(BACKEND_FRAMEWORK_KEY, BackendFramework.class);
        return frameworks.isEmpty() ? EnumSet.of(BackendFramework.defaultFramework()) : frameworks;
    }

    public void setBackendFrameworks(Set<BackendFramework> frameworks) {
        write(BACKEND_FRAMEWORK_KEY, frameworks, "technologii części webowa backend");
    }

    /** Whether created projects are verified to build (FR-011); on unless turned off. */
    public boolean verifyBuilds() {
        try {
            return node.getBoolean(VERIFY_BUILDS_KEY, true);
        } catch (IllegalStateException e) { // node removed
            return true;
        }
    }

    public void setVerifyBuilds(boolean verify) {
        try {
            node.putBoolean(VERIFY_BUILDS_KEY, verify);
            node.flush();
        } catch (BackingStoreException | IllegalStateException e) {
            System.err.println("Nie udało się zapamiętać sprawdzania buildów: " + e);
        }
    }

    /** The constants stored under {@code key} as a comma list (an old single value too); unknown ones are skipped. */
    private <E extends Enum<E>> Set<E> read(String key, Class<E> type) {
        Set<E> values = EnumSet.noneOf(type);
        String stored;
        try {
            stored = node.get(key, null);
        } catch (IllegalStateException e) { // node removed
            return values;
        }
        if (stored == null) {
            return values;
        }
        for (String item : stored.split(",")) {
            for (E constant : type.getEnumConstants()) {
                if (constant.name().equals(item.strip())) {
                    values.add(constant);
                }
            }
        }
        return values;
    }

    private void write(String key, Set<? extends Enum<?>> values, String what) {
        Objects.requireNonNull(values, "values");
        try {
            node.put(key, values.stream().map(Enum::name).collect(Collectors.joining(",")));
            node.flush();
        } catch (BackingStoreException | IllegalStateException e) {
            System.err.println("Nie udało się zapamiętać " + what + ": " + e);
        }
    }
}
