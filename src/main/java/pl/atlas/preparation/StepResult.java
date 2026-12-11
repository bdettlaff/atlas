package pl.atlas.preparation;

import java.util.Objects;
import java.util.Optional;

/**
 * Outcome (or current state) of one step. {@code reason} is present exactly when the status is {@link StepStatus#ERROR}.
 */
public record StepResult(PreparationStep step, StepStatus status, Optional<String> reason) {

    public StepResult {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(reason, "reason");
        if ((status == StepStatus.ERROR) != reason.isPresent()) {
            throw new IllegalArgumentException("Powód wymagany wyłącznie dla statusu " + StepStatus.ERROR);
        }
    }

    public static StepResult pending(PreparationStep step) {
        return new StepResult(step, StepStatus.PENDING, Optional.empty());
    }

    public static StepResult running(PreparationStep step) {
        return new StepResult(step, StepStatus.RUNNING, Optional.empty());
    }

    public static StepResult ok(PreparationStep step) {
        return new StepResult(step, StepStatus.OK, Optional.empty());
    }

    public static StepResult error(PreparationStep step, String reason) {
        return new StepResult(step, StepStatus.ERROR, Optional.of(reason));
    }
}
