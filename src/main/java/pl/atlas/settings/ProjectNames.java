package pl.atlas.settings;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import pl.atlas.preparation.Inf04Part;

/**
 * The folder name of each INF.04 part's project inside the working folder (FR-013). Values are stored as given
 * (callers strip them); {@link PathValidator} decides whether they are acceptable.
 */
public record ProjectNames(Map<Inf04Part, String> byPart) {

    public ProjectNames {
        Objects.requireNonNull(byPart, "byPart");
        Map<Inf04Part, String> copy = new EnumMap<>(Inf04Part.class);
        for (Inf04Part part : Inf04Part.values()) {
            String name = byPart.get(part);
            if (name == null) {
                throw new IllegalArgumentException("Missing project name for part " + part);
            }
            copy.put(part, name);
        }
        byPart = Collections.unmodifiableMap(copy);
    }

    /** {@code konsola}, {@code desktop}, {@code mobile}, {@code web}. */
    public static ProjectNames defaults() {
        return new ProjectNames(Map.of(
                Inf04Part.CONSOLE, "konsola",
                Inf04Part.DESKTOP, "desktop",
                Inf04Part.MOBILE, "mobile",
                Inf04Part.WEB, "web"));
    }

    public String forPart(Inf04Part part) {
        return byPart.get(Objects.requireNonNull(part, "part"));
    }

    /** A copy with {@code part}'s name replaced. */
    public ProjectNames with(Inf04Part part, String name) {
        Map<Inf04Part, String> copy = new EnumMap<>(byPart);
        copy.put(Objects.requireNonNull(part, "part"), Objects.requireNonNull(name, "name"));
        return new ProjectNames(copy);
    }
}
