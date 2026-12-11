package pl.atlas.security;

import java.util.Optional;

/**
 * Independent "station was initialized" marker, kept apart from the security file.
 * It holds a fingerprint of the file, so neither deleting nor swapping the file
 * alone brings back the first-run setup or a foreign PIN.
 */
public interface SetupMarker {

    Optional<String> get();

    void set(String fingerprint);
}
