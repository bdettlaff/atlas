package pl.atlas.settings;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Windows locations protected by the path rules. Injectable so tests can use a fake tree.
 * All paths are normalized absolute paths.
 *
 * <p>The {@code extra*} lists hold fixed locations protected in addition to the environment-derived ones,
 * because user-level environment variables can be edited without admin rights (impl-review F4):
 * {@code extraSystemRoots} must neither be equal to, contained in, nor contain a configured path;
 * {@code extraDataRoots} must not be equal to or contained in one; {@code extraProfilesRoots} are treated like
 * {@link #profilesRoot()}. {@code computerName} is this machine's name, for rejecting loopback UNC paths.
 */
public record SystemLocations(Path userProfile, Path windows, Path programFiles, Path programFilesX86,
                              Path programData, String computerName, List<Path> extraSystemRoots,
                              List<Path> extraDataRoots, List<Path> extraProfilesRoots) {

    public SystemLocations {
        userProfile = clean(userProfile, "userProfile");
        windows = clean(windows, "windows");
        programFiles = clean(programFiles, "programFiles");
        programFilesX86 = clean(programFilesX86, "programFilesX86");
        programData = clean(programData, "programData");
        computerName = Objects.requireNonNull(computerName, "computerName").strip();
        extraSystemRoots = cleanAll(extraSystemRoots, "extraSystemRoots");
        extraDataRoots = cleanAll(extraDataRoots, "extraDataRoots");
        extraProfilesRoots = cleanAll(extraProfilesRoots, "extraProfilesRoots");
    }

    /** Test convenience: no computer name and no extra protected roots. */
    SystemLocations(Path userProfile, Path windows, Path programFiles, Path programFilesX86, Path programData) {
        this(userProfile, windows, programFiles, programFilesX86, programData, "", List.of(), List.of(), List.of());
    }

    /**
     * Reads {@code USERPROFILE}, {@code WINDIR}, {@code ProgramFiles}, {@code ProgramFiles(x86)},
     * {@code PROGRAMDATA} and {@code COMPUTERNAME}; additionally protects {@code SystemRoot}, {@code ProgramW6432}
     * and the fixed default locations.
     */
    public static SystemLocations fromEnvironment() {
        List<Path> extraSystem = new ArrayList<>();
        optionalEnv("SystemRoot").ifPresent(value -> extraSystem.add(Path.of(value)));
        extraSystem.add(Path.of("C:\\Windows"));
        optionalEnv("ProgramW6432").ifPresent(value -> extraSystem.add(Path.of(value)));
        extraSystem.add(Path.of("C:\\Program Files"));
        extraSystem.add(Path.of("C:\\Program Files (x86)"));
        return new SystemLocations(
                Path.of(env("USERPROFILE", System.getProperty("user.home"))),
                Path.of(env("WINDIR", "C:\\Windows")),
                Path.of(env("ProgramFiles", "C:\\Program Files")),
                Path.of(env("ProgramFiles(x86)", "C:\\Program Files (x86)")),
                Path.of(env("PROGRAMDATA", "C:\\ProgramData")),
                env("COMPUTERNAME", ""),
                extraSystem,
                List.of(Path.of("C:\\ProgramData")),
                List.of(Path.of("C:\\Users")));
    }

    /** Parent of the user profile, e.g. {@code C:\Users}. Falls back to the profile itself when it has no parent. */
    public Path profilesRoot() {
        Path parent = userProfile.getParent();
        return parent != null ? parent : userProfile;
    }

    /** {@link #profilesRoot()} plus the extra profiles roots. */
    List<Path> profilesRoots() {
        return Stream.concat(Stream.of(profilesRoot()), extraProfilesRoots.stream()).distinct().toList();
    }

    public Path appData() {
        return userProfile.resolve("AppData");
    }

    public Path gradle() {
        return userProfile.resolve(".gradle");
    }

    public Path m2() {
        return userProfile.resolve(".m2");
    }

    public Path android() {
        return userProfile.resolve(".android");
    }

    /** Atlas' own data folder ({@code %PROGRAMDATA%\Atlas}). */
    public Path atlasData() {
        return programData.resolve("Atlas");
    }

    /** Locations a configured path must neither equal nor contain. */
    List<Path> notEqualOrContain() {
        return Stream.of(
                        Stream.of(windows, programFiles, programFilesX86, programData, profilesRoot(), userProfile,
                                appData(), gradle(), m2(), android(), atlasData()),
                        extraSystemRoots.stream(), extraDataRoots.stream(), extraProfilesRoots.stream())
                .flatMap(s -> s)
                .distinct()
                .toList();
    }

    /** Locations a configured path must not lie inside. */
    List<Path> notInside() {
        return Stream.concat(
                        Stream.of(windows, programFiles, programFilesX86, appData(), gradle(), m2(), android(),
                                atlasData()),
                        extraSystemRoots.stream())
                .distinct()
                .toList();
    }

    private static Path clean(Path path, String name) {
        return Objects.requireNonNull(path, name).toAbsolutePath().normalize();
    }

    private static List<Path> cleanAll(List<Path> paths, String name) {
        return Objects.requireNonNull(paths, name).stream().map(p -> clean(p, name)).toList();
    }

    private static Optional<String> optionalEnv(String name) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
