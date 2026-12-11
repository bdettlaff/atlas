package pl.atlas.security;

/**
 * Independent "station was initialized" flag, kept apart from the security file
 * so that deleting the file alone does not bring back the first-run setup.
 */
public interface SetupMarker {

    boolean isSet();

    void set();
}
