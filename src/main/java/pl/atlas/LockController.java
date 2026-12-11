package pl.atlas;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import pl.atlas.security.AttemptThrottle;
import pl.atlas.security.SecurityState;
import pl.atlas.security.SecurityStore;

public class LockController {

    private static final String TAMPERED_MESSAGE =
            "Brak lub uszkodzony plik zabezpieczeń. Skontaktuj się z administratorem (zob. README).";

    private final SecurityStore securityStore;
    private final AttemptThrottle throttle;
    private final Timeline countdown;

    @FXML
    private PasswordField pinField;
    @FXML
    private Button unlockButton;
    @FXML
    private Label messageLabel;

    public LockController(SecurityStore securityStore, AttemptThrottle throttle) {
        this.securityStore = securityStore;
        this.throttle = throttle;
        this.countdown = new Timeline(new KeyFrame(javafx.util.Duration.seconds(1), e -> tick()));
        this.countdown.setCycleCount(Timeline.INDEFINITE);
    }

    @FXML
    private void initialize() {
        if (securityStore.state() == SecurityState.TAMPERED) {
            showTampered();
            return;
        }
        refreshLockout();
    }

    @FXML
    private void unlock() throws IOException {
        if (pinField.isDisabled() || !throttle.remainingLockout().isZero()) {
            return;
        }
        // The file may have been removed or swapped while this screen was open.
        if (securityStore.state() == SecurityState.TAMPERED) {
            pinField.clear();
            showTampered();
            return;
        }
        char[] pin = pinField.getText().toCharArray();
        boolean ok;
        String failureMessage = "Nieprawidłowy PIN";
        try {
            ok = securityStore.verifyPin(pin);
        } catch (RuntimeException e) {
            ok = false;
            failureMessage = "Nie udało się sprawdzić PIN-u.";
        } finally {
            Arrays.fill(pin, '\0');
            pinField.clear();
        }
        if (ok) {
            throttle.recordSuccess();
            App.setRoot("main");
            return;
        }
        throttle.recordFailure();
        messageLabel.setText(failureMessage);
        refreshLockout();
    }

    private void showTampered() {
        countdown.stop();
        setInputDisabled(true);
        messageLabel.setText(TAMPERED_MESSAGE);
    }

    private void refreshLockout() {
        Duration remaining = throttle.remainingLockout();
        if (remaining.isZero()) {
            countdown.stop();
            setInputDisabled(false);
            pinField.requestFocus();
            return;
        }
        setInputDisabled(true);
        showCountdown(remaining);
        countdown.play();
    }

    private void tick() {
        Duration remaining = throttle.remainingLockout();
        if (remaining.isZero()) {
            messageLabel.setText("");
            refreshLockout();
            return;
        }
        showCountdown(remaining);
    }

    private void showCountdown(Duration remaining) {
        long seconds = (remaining.toMillis() + 999) / 1000;
        messageLabel.setText("Nieprawidłowy PIN. Kolejna próba za " + seconds + " s.");
    }

    private void setInputDisabled(boolean disabled) {
        pinField.setDisable(disabled);
        unlockButton.setDisable(disabled);
    }
}
