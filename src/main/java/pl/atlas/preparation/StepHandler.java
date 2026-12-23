package pl.atlas.preparation;

import pl.atlas.settings.StationPaths;

/**
 * Executes one kind of preparation step. Normal return means OK; any exception means ERROR with its message as reason.
 * <p>
 * Implementations must be safe to run again after being interrupted half-way (e.g. by a Windows logoff or shutdown,
 * which the window close guard cannot block): a re-run of the preparation must bring the station to the same state,
 * for example by deleting before creating.
 * <p>
 * Implementations use only the given {@code paths} (the snapshot validated right after confirmation) and never
 * re-read the settings.
 */
@FunctionalInterface
public interface StepHandler {

    void run(PreparationStep step, StationPaths paths) throws Exception;
}
