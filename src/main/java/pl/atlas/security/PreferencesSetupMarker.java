package pl.atlas.security;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * {@link SetupMarker} stored in the user preferences (registry on Windows).
 */
public class PreferencesSetupMarker implements SetupMarker {

    private static final String KEY = "initialized";

    private final Preferences prefs = Preferences.userRoot().node("pl/atlas");

    @Override
    public boolean isSet() {
        return prefs.getBoolean(KEY, false);
    }

    @Override
    public void set() {
        prefs.putBoolean(KEY, true);
        try {
            prefs.flush();
        } catch (BackingStoreException e) {
            throw new IllegalStateException("Nie udało się zapisać znacznika konfiguracji.", e);
        }
    }
}
