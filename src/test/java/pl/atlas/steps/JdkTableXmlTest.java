package pl.atlas.steps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import pl.atlas.steps.JdkTableXml.JdkInfo;

class JdkTableXmlTest {

    private static final String MODULES = "java.base java.compiler java.desktop jdk.compiler";

    /** An SDK entry as IntelliJ writes it, for a JDK that is not ours. */
    static final String OTHER_SDK_TABLE = """
            <application>
              <component name="ProjectJdkTable">
                <jdk version="2">
                  <name value="openjdk-26" />
                  <type value="JavaSDK" />
                  <version value="Oracle OpenJDK 26.0.1" />
                  <homePath value="$USER_HOME$/.jdks/openjdk-26.0.1" />
                  <roots>
                    <annotationsPath>
                      <root type="composite">
                        <root url="jar://$APPLICATION_HOME_DIR$/plugins/java/lib/resources/jdkAnnotations.jar!/" type="simple" />
                      </root>
                    </annotationsPath>
                    <classPath>
                      <root type="composite">
                        <root url="jrt://$USER_HOME$/.jdks/openjdk-26.0.1!/java.base" type="simple" />
                      </root>
                    </classPath>
                    <javadocPath>
                      <root type="composite" />
                    </javadocPath>
                    <sourcePath>
                      <root type="composite" />
                    </sourcePath>
                  </roots>
                </jdk>
              </component>
            </application>
            """;

    @TempDir
    Path root;

    /** A fake JDK home: {@code release}, {@code bin\javac.exe} and optionally {@code lib\src.zip}. */
    static Path fakeJdk(Path dir, String version, boolean javac, boolean sources) throws IOException {
        return fakeJdk(dir, "Microsoft", version, javac, sources);
    }

    /** As {@link #fakeJdk(Path, String, boolean, boolean)}; a {@code null} implementor leaves the line out. */
    static Path fakeJdk(Path dir, String implementor, String version, boolean javac, boolean sources)
            throws IOException {
        Files.createDirectories(dir.resolve("bin"));
        Files.writeString(dir.resolve("release"), (implementor == null ? "" : "IMPLEMENTOR=\"" + implementor + "\"\n")
                + "JAVA_VERSION=\"" + version + "\"\nMODULES=\"" + MODULES + "\"\nOS_NAME=\"Windows\"\n");
        if (javac) {
            Files.writeString(dir.resolve("bin").resolve("javac.exe"), "");
        }
        if (sources) {
            Files.createDirectories(dir.resolve("lib"));
            Files.writeString(dir.resolve("lib").resolve("src.zip"), "");
        }
        return dir;
    }

    private JdkInfo jdk(boolean sources) throws IOException {
        return JdkInfo.read(fakeJdk(root.resolve("jdk"), "21.0.13.1", true, sources));
    }

    private static Document parse(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }

    private static List<Element> sdks(Document doc) {
        List<Element> result = new ArrayList<>();
        NodeList list = doc.getElementsByTagName("jdk");
        for (int i = 0; i < list.getLength(); i++) {
            result.add((Element) list.item(i));
        }
        return result;
    }

    private static String child(Element parent, String tag) {
        return ((Element) parent.getElementsByTagName(tag).item(0)).getAttribute("value");
    }

    private static List<String> urls(Element sdk, String holder) {
        Element element = (Element) sdk.getElementsByTagName(holder).item(0);
        List<String> result = new ArrayList<>();
        NodeList roots = element.getElementsByTagName("root");
        for (int i = 0; i < roots.getLength(); i++) {
            Element r = (Element) roots.item(i);
            if (r.hasAttribute("url")) {
                result.add(r.getAttribute("url"));
            }
        }
        return result;
    }

    @Test
    void readsRelease() throws IOException {
        JdkInfo info = jdk(true);
        assertEquals("21.0.13.1", info.version());
        assertEquals(List.of("java.base", "java.compiler", "java.desktop", "jdk.compiler"), info.modules());
        assertTrue(info.hasSources());
        assertTrue(info.home().isAbsolute());
    }

    @Test
    void skeletonFromNullHasTheEntry() throws Exception {
        JdkInfo info = jdk(true);
        String xml = JdkTableXml.merge(null, info, "21");
        Document doc = parse(xml);
        assertEquals("application", doc.getDocumentElement().getTagName());
        Element component = (Element) doc.getElementsByTagName("component").item(0);
        assertEquals("ProjectJdkTable", component.getAttribute("name"));

        List<Element> sdks = sdks(doc);
        assertEquals(1, sdks.size());
        Element sdk = sdks.get(0);
        String home = info.home().toString().replace('\\', '/');
        assertEquals("2", sdk.getAttribute("version"));
        assertEquals("21", child(sdk, "name"));
        assertEquals("JavaSDK", child(sdk, "type"));
        assertEquals("Microsoft OpenJDK 21.0.13.1", child(sdk, "version"));
        assertEquals(home, child(sdk, "homePath"));
        assertFalse(home.contains("\\"));
        assertEquals(List.of(JdkTableXml.ANNOTATIONS_URL), urls(sdk, "annotationsPath"));
        assertEquals(List.of("jrt://" + home + "!/java.base", "jrt://" + home + "!/java.compiler",
                "jrt://" + home + "!/java.desktop", "jrt://" + home + "!/jdk.compiler"), urls(sdk, "classPath"));
        assertEquals(List.of(), urls(sdk, "javadocPath"));
        assertEquals(1, ((Element) sdk.getElementsByTagName("javadocPath").item(0))
                .getElementsByTagName("root").getLength());
        assertEquals(List.of("jar://" + home + "/lib/src.zip!/java.base", "jar://" + home + "/lib/src.zip!/java.compiler",
                "jar://" + home + "/lib/src.zip!/java.desktop", "jar://" + home + "/lib/src.zip!/jdk.compiler"),
                urls(sdk, "sourcePath"));
    }

    @Test
    void versionWithoutImplementorIsPlainOpenJdk() throws Exception {
        JdkInfo info = JdkInfo.read(fakeJdk(root.resolve("bez-dostawcy"), null, "21.0.2", true, false));
        assertEquals("", info.implementor());
        Element sdk = sdks(parse(JdkTableXml.merge(null, info, "21"))).get(0);
        assertEquals("OpenJDK 21.0.2", child(sdk, "version"));
    }

    /** The entry for {@code info} laid out the way IntelliJ re-saves it: url before type, {@code " />"}. */
    static String intellijFormatted(JdkInfo info, String otherSdks) {
        String home = info.homePath();
        StringBuilder classes = new StringBuilder();
        // IntelliJ sorts the class roots; the order must not matter
        info.modules().stream().sorted().forEach(m -> classes.append("            <root url=\"jrt://").append(home)
                .append("!/").append(m).append("\" type=\"simple\" />\n"));
        return "<application>\n  <component name=\"ProjectJdkTable\">\n" + otherSdks
                + "    <jdk version=\"2\">\n"
                + "      <name value=\"21\" />\n"
                + "      <type value=\"JavaSDK\" />\n"
                + "      <version value=\"Microsoft OpenJDK 21.0.13.1\" />\n"
                + "      <homePath value=\"" + home + "\" />\n"
                + "      <roots>\n"
                + "        <annotationsPath>\n          <root type=\"composite\">\n"
                + "            <root url=\"" + JdkTableXml.ANNOTATIONS_URL + "\" type=\"simple\" />\n"
                + "          </root>\n        </annotationsPath>\n"
                + "        <classPath>\n          <root type=\"composite\">\n" + classes
                + "          </root>\n        </classPath>\n"
                + "        <javadocPath>\n          <root type=\"composite\" />\n        </javadocPath>\n"
                + "        <sourcePath>\n          <root type=\"composite\" />\n        </sourcePath>\n"
                + "      </roots>\n    </jdk>\n  </component>\n</application>\n";
    }

    @Test
    void currentEntryIsRecognisedByMeaning() throws IOException {
        JdkInfo info = jdk(true);
        assertTrue(JdkTableXml.isCurrent(intellijFormatted(info, ""), info, "21"));
        assertTrue(JdkTableXml.isCurrent(JdkTableXml.merge(OTHER_SDK_TABLE, info, "21"), info, "21"));
        assertFalse(JdkTableXml.isCurrent(OTHER_SDK_TABLE, info, "21"));
    }

    @Test
    void entryWithOtherMeaningIsNotCurrent() throws IOException {
        JdkInfo info = jdk(true);
        String good = intellijFormatted(info, "");
        assertFalse(JdkTableXml.isCurrent(good.replace("<homePath value=\"" + info.homePath(),
                "<homePath value=\"C:/inny"), info, "21"));
        assertFalse(JdkTableXml.isCurrent(good.replace("<type value=\"JavaSDK\"", "<type value=\"Android SDK\""),
                info, "21"));
        assertFalse(JdkTableXml.isCurrent(good.replace("!/jdk.compiler\" type=\"simple\" />\n", "\" type=\"simple\" />\n"),
                info, "21"));
        // Two entries named 21 must be merged into one
        String twice = good.replace("  </component>", good.substring(good.indexOf("    <jdk"),
                good.indexOf("  </component>")) + "  </component>");
        assertFalse(JdkTableXml.isCurrent(twice, info, "21"));
        assertThrows(IOException.class, () -> JdkTableXml.isCurrent("<application>", info, "21"));
    }

    @Test
    void noSourcePathRootsWithoutSrcZip() throws Exception {
        Element sdk = sdks(parse(JdkTableXml.merge(null, jdk(false), "21"))).get(0);
        assertEquals(List.of(), urls(sdk, "sourcePath"));
        assertEquals(4, urls(sdk, "classPath").size());
    }

    @Test
    void mergingTwiceGivesTheSameText() throws IOException {
        JdkInfo info = jdk(true);
        String once = JdkTableXml.merge(OTHER_SDK_TABLE, info, "21");
        assertEquals(once, JdkTableXml.merge(once, info, "21"));
        String fromNull = JdkTableXml.merge(null, info, "21");
        assertEquals(fromNull, JdkTableXml.merge(fromNull, info, "21"));
    }

    @Test
    void otherSdksAreKept() throws Exception {
        Document doc = parse(JdkTableXml.merge(OTHER_SDK_TABLE, jdk(true), "21"));
        List<Element> sdks = sdks(doc);
        assertEquals(2, sdks.size());
        Element other = sdks.get(0);
        assertEquals("openjdk-26", child(other, "name"));
        assertEquals("$USER_HOME$/.jdks/openjdk-26.0.1", child(other, "homePath"));
        assertEquals(List.of("jrt://$USER_HOME$/.jdks/openjdk-26.0.1!/java.base"), urls(other, "classPath"));
        assertEquals("21", child(sdks.get(1), "name"));
    }

    @Test
    void existingEntryIsReplaced() throws Exception {
        String stale = OTHER_SDK_TABLE.replace("""
                    </jdk>
                  </component>""", """
                    </jdk>
                    <jdk version="2">
                      <name value="21" />
                      <type value="JavaSDK" />
                      <homePath value="C:/stary/jdk" />
                    </jdk>
                    <jdk version="2">
                      <name value="21" />
                      <homePath value="C:/drugi/jdk" />
                    </jdk>
                  </component>""");
        JdkInfo info = jdk(true);
        String merged = JdkTableXml.merge(stale, info, "21");
        List<Element> sdks = sdks(parse(merged));
        assertEquals(2, sdks.size());
        assertEquals("openjdk-26", child(sdks.get(0), "name"));
        assertEquals(info.home().toString().replace('\\', '/'), child(sdks.get(1), "homePath"));
        assertFalse(merged.contains("C:/stary/jdk"));
        assertFalse(merged.contains("C:/drugi/jdk"));
        assertEquals(merged, JdkTableXml.merge(merged, info, "21"));
    }

    @Test
    void malformedXmlIsAnError() throws IOException {
        JdkInfo info = jdk(true);
        assertThrows(IOException.class, () -> JdkTableXml.merge("<application><component", info, "21"));
        assertThrows(IOException.class, () -> JdkTableXml.merge("", info, "21"));
        assertThrows(IOException.class, () -> JdkTableXml.merge("<settings/>", info, "21"));
    }

    @Test
    void versionOtherThan21IsAnError() throws IOException {
        Path home = fakeJdk(root.resolve("jdk17"), "17.0.2", true, true);
        IOException e = assertThrows(IOException.class, () -> JdkInfo.read(home));
        assertTrue(e.getMessage().contains("17.0.2"), e.getMessage());
        Path home210 = fakeJdk(root.resolve("jdk210"), "210.0.1", true, true);
        assertThrows(IOException.class, () -> JdkInfo.read(home210));
    }

    @Test
    void missingJavacIsAnError() throws IOException {
        Path home = fakeJdk(root.resolve("jre"), "21.0.13.1", false, true);
        IOException e = assertThrows(IOException.class, () -> JdkInfo.read(home));
        assertTrue(e.getMessage().contains("javac"), e.getMessage());
    }

    @Test
    void missingReleaseIsAnError() {
        assertThrows(IOException.class, () -> JdkInfo.read(root.resolve("brak")));
    }
}
