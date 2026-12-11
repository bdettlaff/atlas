package pl.atlas.security;

import java.util.Arrays;
import java.util.Optional;

/**
 * Format rules for the PIN and the master password. Returns Polish messages for the UI.
 */
public final class PinPolicy {

    public static final int PIN_MIN_LENGTH = 6;
    public static final int PIN_MAX_LENGTH = 8;
    public static final int MASTER_MIN_LENGTH = 8;

    private static final String PIN_ERROR = "PIN musi składać się z 6–8 cyfr.";

    private PinPolicy() {
    }

    /** PIN must match {@code ^\d{6,8}$}. */
    public static Optional<String> validatePin(char[] pin) {
        if (pin == null || pin.length < PIN_MIN_LENGTH || pin.length > PIN_MAX_LENGTH) {
            return Optional.of(PIN_ERROR);
        }
        for (char c : pin) {
            if (c < '0' || c > '9') {
                return Optional.of(PIN_ERROR);
            }
        }
        return Optional.empty();
    }

    /** Master password must have at least 8 characters and differ from the PIN. */
    public static Optional<String> validateMaster(char[] master, char[] pin) {
        if (master == null || master.length < MASTER_MIN_LENGTH) {
            return Optional.of("Hasło główne musi mieć co najmniej 8 znaków.");
        }
        if (pin != null && Arrays.equals(master, pin)) {
            return Optional.of("Hasło główne nie może być takie samo jak PIN.");
        }
        return Optional.empty();
    }
}
