package pl.atlas.preparation;

/**
 * State of one preparation step. {@link #PENDING} is shown before a run; the runner emits only
 * {@link #RUNNING} and a final {@link #OK}/{@link #ERROR}.
 */
public enum StepStatus {
    PENDING("oczekuje"),
    RUNNING("w toku"),
    OK("OK"),
    ERROR("BŁĄD");

    private final String displayName;

    StepStatus(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
