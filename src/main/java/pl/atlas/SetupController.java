package pl.atlas;

import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import pl.atlas.security.PinPolicy;
import pl.atlas.security.SecurityStore;

public class SetupController {

    private static final String MISMATCH = "Wartości się nie zgadzają";

    private final SecurityStore securityStore;

    @FXML
    private PasswordField pinField;
    @FXML
    private PasswordField pinRepeatField;
    @FXML
    private PasswordField masterField;
    @FXML
    private PasswordField masterRepeatField;
    @FXML
    private Label errorLabel;

    public SetupController(SecurityStore securityStore) {
        this.securityStore = securityStore;
    }

    @FXML
    private void save() throws IOException {
        char[] pin = pinField.getText().toCharArray();
        char[] pinRepeat = pinRepeatField.getText().toCharArray();
        char[] master = masterField.getText().toCharArray();
        char[] masterRepeat = masterRepeatField.getText().toCharArray();
        try {
            Optional<String> error = validate(pin, pinRepeat, master, masterRepeat);
            if (error.isPresent()) {
                errorLabel.setText(error.get());
                return;
            }
            try {
                securityStore.initialize(pin, master);
            } catch (IllegalArgumentException e) {
                errorLabel.setText(e.getMessage());
                return;
            } catch (IOException | RuntimeException e) {
                errorLabel.setText("Nie udało się zapisać zabezpieczeń. Skontaktuj się z administratorem.");
                return;
            }
        } finally {
            Arrays.fill(pin, '\0');
            Arrays.fill(pinRepeat, '\0');
            Arrays.fill(master, '\0');
            Arrays.fill(masterRepeat, '\0');
            pinField.clear();
            pinRepeatField.clear();
            masterField.clear();
            masterRepeatField.clear();
        }
        App.setRoot("main");
    }

    private static Optional<String> validate(char[] pin, char[] pinRepeat, char[] master, char[] masterRepeat) {
        Optional<String> pinError = PinPolicy.validatePin(pin);
        if (pinError.isPresent()) {
            return pinError;
        }
        if (!Arrays.equals(pin, pinRepeat)) {
            return Optional.of(MISMATCH);
        }
        Optional<String> masterError = PinPolicy.validateMaster(master, pin);
        if (masterError.isPresent()) {
            return masterError;
        }
        if (!Arrays.equals(master, masterRepeat)) {
            return Optional.of(MISMATCH);
        }
        return Optional.empty();
    }
}
