package pl.atlas.settings;

import java.util.Objects;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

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

    private final Preferences node;

    public UiPreferences(Preferences node) {
        this.node = Objects.requireNonNull(node, "node");
    }

    /** Production wiring: user node {@code pl/atlas}. */
    public static UiPreferences createDefault() {
        return new UiPreferences(Preferences.userRoot().node("pl/atlas"));
    }

    /** The desktop toolkit chosen last time, or {@link DesktopToolkit#defaultToolkit()}. */
    public DesktopToolkit desktopToolkit() {
        String stored;
        try {
            stored = node.get(DESKTOP_TOOLKIT_KEY, null);
        } catch (IllegalStateException e) { // node removed
            return DesktopToolkit.defaultToolkit();
        }
        for (DesktopToolkit toolkit : DesktopToolkit.values()) {
            if (toolkit.name().equals(stored)) {
                return toolkit;
            }
        }
        return DesktopToolkit.defaultToolkit();
    }

    public void setDesktopToolkit(DesktopToolkit toolkit) {
        Objects.requireNonNull(toolkit, "toolkit");
        try {
            node.put(DESKTOP_TOOLKIT_KEY, toolkit.name());
            node.flush();
        } catch (BackingStoreException | IllegalStateException e) {
            System.err.println("Nie udało się zapamiętać technologii części desktopowej: " + e);
        }
    }

    /** The web backend framework chosen last time, or {@link BackendFramework#defaultFramework()} (FR-025). */
    public BackendFramework backendFramework() {
        String stored;
        try {
            stored = node.get(BACKEND_FRAMEWORK_KEY, null);
        } catch (IllegalStateException e) { // node removed
            return BackendFramework.defaultFramework();
        }
        for (BackendFramework framework : BackendFramework.values()) {
            if (framework.name().equals(stored)) {
                return framework;
            }
        }
        return BackendFramework.defaultFramework();
    }

    public void setBackendFramework(BackendFramework framework) {
        Objects.requireNonNull(framework, "framework");
        try {
            node.put(BACKEND_FRAMEWORK_KEY, framework.name());
            node.flush();
        } catch (BackingStoreException | IllegalStateException e) {
            System.err.println("Nie udało się zapamiętać technologii części webowa backend: " + e);
        }
    }
}
