package pl.atlas.steps;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the station's Android SDK for the mobile build check (FR-011): {@code ANDROID_HOME}, {@code ANDROID_SDK_ROOT},
 * the SDK path Android Studio stores in {@code %APPDATA%\Google\AndroidStudio*\options\android.sdk.path.xml} (newest
 * version first), then {@code %LOCALAPPDATA%\Android\Sdk}. The first folder holding {@code platforms} wins.
 */
final class AndroidSdk {

    private static final Pattern SDK_PATH = Pattern.compile("name=\"androidSdkAbsolutePath\"\\s+value=\"([^\"]+)\"");

    private final Function<String, String> env;

    AndroidSdk(Function<String, String> env) {
        this.env = env;
    }

    /** Production wiring: the process environment. */
    static AndroidSdk fromEnvironment() {
        return new AndroidSdk(System::getenv);
    }

    Optional<Path> find() {
        List<Path> candidates = new ArrayList<>();
        for (String name : List.of("ANDROID_HOME", "ANDROID_SDK_ROOT")) {
            pathOf(env.apply(name)).ifPresent(candidates::add);
        }
        pathOf(env.apply("APPDATA")).ifPresent(appData -> candidates.addAll(fromStudioSettings(appData)));
        pathOf(env.apply("LOCALAPPDATA")).ifPresent(local -> candidates.add(local.resolve("Android").resolve("Sdk")));
        return candidates.stream().filter(sdk -> Files.isDirectory(sdk.resolve("platforms"))).findFirst();
    }

    /** SDK paths from every Android Studio settings folder, newest folder name first. */
    private static List<Path> fromStudioSettings(Path appData) {
        Path google = appData.resolve("Google");
        List<Path> studios = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(google, "AndroidStudio*")) {
            entries.forEach(studios::add);
        } catch (IOException e) {
            return List.of();
        }
        studios.sort(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed());
        List<Path> paths = new ArrayList<>();
        for (Path studio : studios) {
            try {
                String xml = Files.readString(studio.resolve("options").resolve("android.sdk.path.xml"));
                Matcher matcher = SDK_PATH.matcher(xml);
                if (matcher.find()) {
                    pathOf(matcher.group(1)).ifPresent(paths::add);
                }
            } catch (IOException | RuntimeException e) {
                // no or unreadable settings in this version; try the next one
            }
        }
        return paths;
    }

    private static Optional<Path> pathOf(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            Path path = Path.of(value.strip());
            return path.isAbsolute() ? Optional.of(path) : Optional.empty();
        } catch (RuntimeException e) { // InvalidPathException
            return Optional.empty();
        }
    }
}
