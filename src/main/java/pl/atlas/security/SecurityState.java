package pl.atlas.security;

/**
 * Security state of the station, decided by {@link SecurityStore#state()}.
 */
public enum SecurityState {
    FIRST_RUN,
    READY,
    TAMPERED
}
