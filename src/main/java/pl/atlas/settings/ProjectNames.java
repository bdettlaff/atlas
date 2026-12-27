package pl.atlas.settings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import pl.atlas.preparation.Inf04Part;

/**
 * The folder name of each INF.04 part's project inside the working folder (FR-013). Values are stored as given
 * (callers strip them); {@link PathValidator} decides whether they are acceptable.
 */
public record ProjectNames(Map<Inf04Part, String> byPart) {

    /** Project folder names: safe for Windows, Java, Gradle/Android and npm (FR-010 lowercases it). */
    private static final Pattern NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_-]{0,49}");

    /** Windows reserved device names, which cannot be used as folder names. */
    private static final Pattern RESERVED_DEVICE_NAME =
            Pattern.compile("CON|PRN|AUX|NUL|COM[0-9]|LPT[0-9]", Pattern.CASE_INSENSITIVE);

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

    /** {@code konsola}, {@code desktop}, {@code mobile}, {@code web}, {@code backend}. */
    public static ProjectNames defaults() {
        return new ProjectNames(Map.of(
                Inf04Part.CONSOLE, "konsola",
                Inf04Part.DESKTOP, "desktop",
                Inf04Part.MOBILE, "mobile",
                Inf04Part.WEB, "web",
                Inf04Part.WEB_BACKEND, "backend"));
    }

    /**
     * The name syntax rule, the single source for {@link PathValidator} and the steps: a letter, then up to 49
     * letters, digits, {@code _} or {@code -}, and not a Windows reserved device name. Null is not valid.
     */
    public static boolean isValidName(String name) {
        return name != null && NAME.matcher(name).matches() && !RESERVED_DEVICE_NAME.matcher(name).matches();
    }

    public String forPart(Inf04Part part) {
        return byPart.get(Objects.requireNonNull(part, "part"));
    }

    /**
     * Every project folder {@code part} can have (FR-025): its name, then {@code <name>-<technology folder>} for each
     * of its {@link Inf04Part#variantFolders()}.
     */
    public List<String> folders(Inf04Part part) {
        String name = forPart(part);
        List<String> folders = new ArrayList<>();
        folders.add(name);
        part.variantFolders().forEach(folder -> folders.add(variantFolder(name, folder)));
        return List.copyOf(folders);
    }

    /** Folder of the project made with one of several technologies: {@code <name>-<technology folder>}. */
    public static String variantFolder(String name, String technologyFolder) {
        return name + "-" + technologyFolder;
    }

    /** A copy with {@code part}'s name replaced. */
    public ProjectNames with(Inf04Part part, String name) {
        Map<Inf04Part, String> copy = new EnumMap<>(byPart);
        copy.put(Objects.requireNonNull(part, "part"), Objects.requireNonNull(name, "name"));
        return new ProjectNames(copy);
    }
}
