package pl.atlas.preparation;

/**
 * Executes one kind of preparation step. Normal return means OK; any exception means ERROR with its message as reason.
 */
@FunctionalInterface
public interface StepHandler {

    void run(PreparationStep step) throws Exception;
}
