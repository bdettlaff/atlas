package pl.atlas.settings;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Windows locations protected by the path rules. Injectable so tests can use a fake tree.
 * All paths are normalized absolute paths.
 */
public record SystemLocations(Path userProfile, Path windows, Path programFiles, Path programFilesX86,
                              Path programData) {

    public SystemLocations {
        userProfile = clean(userProfile, "userProfile");
        windows = clean(windows, "windows");
        programFiles = clean(programFiles, "programFiles");
        programFilesX86 = clean(programFilesX86, "programFilesX86");
        programData = clean(programData, "programData");
    }

    /** Reads {@code USERPROFILE}, {@code WINDIR}, {@code ProgramFiles}, {@code ProgramFiles(x86)}, {@code PROGRAMDATA}. */
    public static SystemLocations fromEnvironment() {
        return new SystemLocations(
                Path.of(env("USERPROFILE", System.getProperty("user.home"))),
                Path.of(env("WINDIR", "C:\\Windows")),
                Path.of(env("ProgramFiles", "C:\\Program Files")),
                Path.of(env("ProgramFiles(x86)", "C:\\Program Files (x86)")),
                Path.of(env("PROGRAMDATA", "C:\\ProgramData")));
    }

    /** Parent of the user profile, e.g. {@code C:\Users}. Falls back to the profile itself when it has no parent. */
    public Path profilesRoot() {
        Path parent = userProfile.getParent();
        return parent != null ? parent : userProfile;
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
        return List.of(windows, programFiles, programFilesX86, programData, profilesRoot(), userProfile,
                appData(), gradle(), m2(), android(), atlasData());
    }

    /** Locations a configured path must not lie inside. */
    List<Path> notInside() {
        return List.of(windows, programFiles, programFilesX86, appData(), gradle(), m2(), android(), atlasData());
    }

    private static Path clean(Path path, String name) {
        return Objects.requireNonNull(path, name).toAbsolutePath().normalize();
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
