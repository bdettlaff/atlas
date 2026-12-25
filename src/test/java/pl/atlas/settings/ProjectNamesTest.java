package pl.atlas.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import pl.atlas.preparation.Inf04Part;

class ProjectNamesTest {

    @Test
    void defaultsAreKonsolaDesktopMobileWeb() {
        ProjectNames names = ProjectNames.defaults();
        assertEquals("konsola", names.forPart(Inf04Part.CONSOLE));
        assertEquals("desktop", names.forPart(Inf04Part.DESKTOP));
        assertEquals("mobile", names.forPart(Inf04Part.MOBILE));
        assertEquals("web", names.forPart(Inf04Part.WEB));
    }

    @Test
    void missingPartRejected() {
        Map<Inf04Part, String> incomplete = new EnumMap<>(ProjectNames.defaults().byPart());
        incomplete.remove(Inf04Part.MOBILE);
        assertThrows(IllegalArgumentException.class, () -> new ProjectNames(incomplete));
    }

    @Test
    void withReplacesOnePart() {
        ProjectNames defaults = ProjectNames.defaults();
        ProjectNames changed = defaults.with(Inf04Part.WEB, "strona");
        assertEquals("strona", changed.forPart(Inf04Part.WEB));
        assertEquals("konsola", changed.forPart(Inf04Part.CONSOLE));
        assertEquals("desktop", changed.forPart(Inf04Part.DESKTOP));
        assertEquals("mobile", changed.forPart(Inf04Part.MOBILE));
        assertEquals("web", defaults.forPart(Inf04Part.WEB));
    }

    @Test
    void mapIsUnmodifiableAndCopied() {
        Map<Inf04Part, String> source = new EnumMap<>(ProjectNames.defaults().byPart());
        ProjectNames names = new ProjectNames(source);
        source.put(Inf04Part.WEB, "zmienione");
        assertEquals("web", names.forPart(Inf04Part.WEB));
        assertThrows(UnsupportedOperationException.class, () -> names.byPart().put(Inf04Part.WEB, "x"));
    }
}
