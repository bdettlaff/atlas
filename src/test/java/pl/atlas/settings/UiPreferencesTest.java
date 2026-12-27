package pl.atlas.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import pl.atlas.preparation.BackendFramework;
import pl.atlas.preparation.DesktopToolkit;

class UiPreferencesTest {

    private Preferences node;

    @BeforeEach
    void setUp() {
        node = Preferences.userRoot().node("pl/atlas-test-" + UUID.randomUUID());
    }

    @AfterEach
    void tearDown() throws BackingStoreException {
        node.removeNode();
        node.flush();
    }

    @Test
    void nothingStoredMeansJavafx() {
        assertEquals(DesktopToolkit.JAVAFX, new UiPreferences(node).desktopToolkit());
    }

    @Test
    void choiceRoundTripsAndSurvivesNewInstance() {
        new UiPreferences(node).setDesktopToolkit(DesktopToolkit.SWING);
        assertEquals(DesktopToolkit.SWING, new UiPreferences(node).desktopToolkit());

        new UiPreferences(node).setDesktopToolkit(DesktopToolkit.JAVAFX);
        assertEquals(DesktopToolkit.JAVAFX, new UiPreferences(node).desktopToolkit());
    }

    @Test
    void unknownValueMeansJavafx() {
        node.put("desktop.toolkit", "QT");
        assertEquals(DesktopToolkit.JAVAFX, new UiPreferences(node).desktopToolkit());
    }

    @Test
    void removedNodeNeverThrows() throws BackingStoreException {
        UiPreferences prefs = new UiPreferences(node);
        node.removeNode();
        node = Preferences.userRoot().node("pl/atlas-test-" + UUID.randomUUID());

        prefs.setDesktopToolkit(DesktopToolkit.SWING);
        assertEquals(DesktopToolkit.JAVAFX, prefs.desktopToolkit());
    }

    @Test
    void backendChoiceRoundTripsIndependentlyOfTheToolkit() {
        assertEquals(BackendFramework.NODE, new UiPreferences(node).backendFramework());

        new UiPreferences(node).setBackendFramework(BackendFramework.DJANGO);
        new UiPreferences(node).setDesktopToolkit(DesktopToolkit.SWING);

        assertEquals(BackendFramework.DJANGO, new UiPreferences(node).backendFramework());
        assertEquals(DesktopToolkit.SWING, new UiPreferences(node).desktopToolkit());
        node.put("web.backend", "RAILS");
        assertEquals(BackendFramework.NODE, new UiPreferences(node).backendFramework());
    }
}
