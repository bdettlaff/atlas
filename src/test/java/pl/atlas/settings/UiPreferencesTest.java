package pl.atlas.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Set;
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
    void nothingStoredMeansJavafxAndNode() {
        assertEquals(Set.of(DesktopToolkit.JAVAFX), new UiPreferences(node).desktopToolkits());
        assertEquals(Set.of(BackendFramework.NODE), new UiPreferences(node).backendFrameworks());
    }

    @Test
    void choiceRoundTripsAndSurvivesNewInstance() {
        new UiPreferences(node).setDesktopToolkits(Set.of(DesktopToolkit.SWING));
        assertEquals(Set.of(DesktopToolkit.SWING), new UiPreferences(node).desktopToolkits());

        new UiPreferences(node).setDesktopToolkits(EnumSet.allOf(DesktopToolkit.class));
        assertEquals(EnumSet.allOf(DesktopToolkit.class), new UiPreferences(node).desktopToolkits());
        assertEquals("JAVAFX,SWING", node.get("desktop.toolkit", null));
    }

    @Test
    void oldSingleValueStillReads() {
        node.put("desktop.toolkit", "SWING");
        assertEquals(Set.of(DesktopToolkit.SWING), new UiPreferences(node).desktopToolkits());
    }

    @Test
    void unknownOrEmptyValueMeansTheDefault() {
        node.put("desktop.toolkit", "QT");
        assertEquals(Set.of(DesktopToolkit.JAVAFX), new UiPreferences(node).desktopToolkits());
        node.put("desktop.toolkit", "QT, SWING");
        assertEquals(Set.of(DesktopToolkit.SWING), new UiPreferences(node).desktopToolkits());
        new UiPreferences(node).setBackendFrameworks(Set.of());
        assertEquals(Set.of(BackendFramework.NODE), new UiPreferences(node).backendFrameworks());
    }

    @Test
    void backendChoiceRoundTripsIndependentlyOfTheToolkit() {
        new UiPreferences(node).setBackendFrameworks(EnumSet.allOf(BackendFramework.class));
        new UiPreferences(node).setDesktopToolkits(Set.of(DesktopToolkit.SWING));

        assertEquals(EnumSet.allOf(BackendFramework.class), new UiPreferences(node).backendFrameworks());
        assertEquals(Set.of(DesktopToolkit.SWING), new UiPreferences(node).desktopToolkits());
        node.put("web.backend", "RAILS");
        assertEquals(Set.of(BackendFramework.NODE), new UiPreferences(node).backendFrameworks());
    }

    @Test
    void removedNodeNeverThrows() throws BackingStoreException {
        UiPreferences prefs = new UiPreferences(node);
        node.removeNode();
        node = Preferences.userRoot().node("pl/atlas-test-" + UUID.randomUUID());

        prefs.setDesktopToolkits(Set.of(DesktopToolkit.SWING));
        assertEquals(Set.of(DesktopToolkit.JAVAFX), prefs.desktopToolkits());
    }

    @Test
    void buildVerificationIsOnUntilTurnedOff() {
        assertEquals(true, new UiPreferences(node).verifyBuilds());
        new UiPreferences(node).setVerifyBuilds(false);
        assertEquals(false, new UiPreferences(node).verifyBuilds());
    }
}
