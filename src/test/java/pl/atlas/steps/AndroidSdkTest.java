package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AndroidSdkTest {

    @TempDir
    Path root;

    private final Map<String, String> env = new HashMap<>();

    private Path sdk(String name) throws IOException {
        return Files.createDirectories(root.resolve(name).resolve("platforms")).getParent();
    }

    private void studio(String version, Path sdk) throws IOException {
        Path options = Files.createDirectories(root.resolve("appdata").resolve("Google").resolve(version)
                .resolve("options"));
        Files.writeString(options.resolve("android.sdk.path.xml"), "<application>\n"
                + "  <component name=\"AndroidSdkPathStore\">\n"
                + "    <option name=\"androidSdkAbsolutePath\" value=\"" + sdk + "\" />\n"
                + "  </component>\n</application>");
        env.put("APPDATA", root.resolve("appdata").toString());
    }

    private Optional<Path> find() {
        return new AndroidSdk(env::get).find();
    }

    @Test
    void androidHomeComesFirst() throws IOException {
        Path home = sdk("home");
        studio("AndroidStudio2025.1.2", sdk("studio"));
        env.put("ANDROID_HOME", home.toString());

        assertEquals(Optional.of(home), find());
    }

    @Test
    void newestAndroidStudioSettingsAreUsed() throws IOException {
        studio("AndroidStudio2024.3", sdk("old"));
        Path current = sdk("current");
        studio("AndroidStudio2025.1.2", current);

        assertEquals(Optional.of(current), find());
    }

    @Test
    void folderWithoutPlatformsIsSkipped() throws IOException {
        env.put("ANDROID_HOME", Files.createDirectories(root.resolve("pusty")).toString());
        env.put("ANDROID_SDK_ROOT", "wzgledna");
        Path local = Files.createDirectories(root.resolve("local").resolve("Android").resolve("Sdk")
                .resolve("platforms")).getParent();
        env.put("LOCALAPPDATA", root.resolve("local").toString());

        assertEquals(Optional.of(local), find());
    }

    @Test
    void nothingFoundIsEmpty() {
        assertEquals(Optional.empty(), find());
    }
}
