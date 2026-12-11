package pl.atlas.settings;

import java.util.Objects;
import java.util.Optional;

/**
 * Outcome of {@link SettingsStore#load()}: exactly one of {@code paths} (loaded or defaults) and
 * {@code error} (Polish message for an unreadable or incomplete file) is present.
 */
public record LoadResult(Optional<StationPaths> paths, Optional<String> error) {

    public LoadResult {
        Objects.requireNonNull(paths, "paths");
        Objects.requireNonNull(error, "error");
        if (paths.isPresent() == error.isPresent()) {
            throw new IllegalArgumentException("Exactly one of paths and error must be present");
        }
    }

    public static LoadResult loaded(StationPaths paths) {
        return new LoadResult(Optional.of(paths), Optional.empty());
    }

    public static LoadResult failed(String error) {
        return new LoadResult(Optional.empty(), Optional.of(error));
    }

    public boolean isOk() {
        return paths.isPresent();
    }
}
