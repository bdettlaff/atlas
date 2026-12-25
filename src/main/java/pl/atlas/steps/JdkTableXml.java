package pl.atlas.steps;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Builds IntelliJ IDEA's SDK entry for a JDK home and merges it into the text of a {@code jdk.table.xml}
 * ({@code <application><component name="ProjectJdkTable"><jdk version="2">…}).
 * <p>
 * The merge replaces every {@code <jdk>} whose {@code name} equals the SDK name with one fresh entry, placed where
 * the first of them was (or appended), and keeps all other nodes of the document as they are; the entry is laid out
 * with IntelliJ's two-space indentation, so merging an already merged text yields the same text. Paths in the entry
 * are the absolute JDK home with forward slashes. {@link #isCurrent} tells by meaning whether a merge is needed at
 * all, since IntelliJ re-saves the file in its own layout.
 */
final class JdkTableXml {

    static final String COMPONENT = "ProjectJdkTable";

    static final String ANNOTATIONS_URL =
            "jar://$APPLICATION_HOME_DIR$/plugins/java/lib/resources/jdkAnnotations.jar!/";

    /** Text of a document with no SDKs, as the base when the file does not exist yet. */
    static final String SKELETON =
            "<application>\n  <component name=\"" + COMPONENT + "\">\n  </component>\n</application>";

    /**
     * The facts about a JDK home that IntelliJ's entry needs, read from its {@code release} file.
     *
     * @param home       absolute JDK home
     * @param version     {@code JAVA_VERSION} of the {@code release} file, e.g. {@code 21.0.13.1}
     * @param implementor {@code IMPLEMENTOR} of the {@code release} file, e.g. {@code Microsoft}; empty when absent
     * @param modules     {@code MODULES} of the {@code release} file, in its order
     * @param hasSources  whether {@code lib\src.zip} exists
     */
    record JdkInfo(Path home, String version, String implementor, List<String> modules, boolean hasSources) {

        JdkInfo {
            Objects.requireNonNull(home, "home");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(implementor, "implementor");
            modules = List.copyOf(modules);
        }

        /** SDK version text as IntelliJ writes it: {@code "<IMPLEMENTOR> OpenJDK <JAVA_VERSION>"}. */
        String versionString() {
            return implementor.isBlank() ? "OpenJDK " + version : implementor + " OpenJDK " + version;
        }

        /** JDK home with forward slashes, as written in the entry. */
        String homePath() {
            return home.toString().replace('\\', '/');
        }

        /** One {@code jrt://<home>!/<module>} class root URL per module, in module order. */
        List<String> classUrls() {
            List<String> urls = new ArrayList<>();
            for (String module : modules) {
                urls.add("jrt://" + homePath() + "!/" + module);
            }
            return urls;
        }

        /** Reads a full JDK 21 at {@code home}; any other version, or a runtime without {@code javac}, is refused. */
        static JdkInfo read(Path home) throws IOException {
            Path absolute = home.toAbsolutePath().normalize();
            Map<String, String> release = new HashMap<>();
            List<String> lines;
            try {
                lines = Files.readAllLines(absolute.resolve("release"), StandardCharsets.UTF_8);
            } catch (NoSuchFileException e) {
                throw new IOException("brak pliku release", e);
            }
            for (String line : lines) {
                int eq = line.indexOf('=');
                if (eq > 0) {
                    String value = line.substring(eq + 1).strip();
                    if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                        value = value.substring(1, value.length() - 1);
                    }
                    release.put(line.substring(0, eq).strip(), value);
                }
            }
            String version = release.get("JAVA_VERSION");
            if (version == null || version.isBlank()) {
                throw new IOException("brak JAVA_VERSION w pliku release");
            }
            if (!(version.equals("21") || version.startsWith("21."))) {
                throw new IOException("wersja " + version + " zamiast 21");
            }
            if (!Files.isRegularFile(absolute.resolve("bin").resolve("javac.exe"))) {
                throw new IOException("brak bin\\javac.exe");
            }
            String modules = release.getOrDefault("MODULES", "").strip();
            if (modules.isEmpty()) {
                throw new IOException("brak MODULES w pliku release");
            }
            boolean sources = Files.isRegularFile(absolute.resolve("lib").resolve("src.zip"));
            return new JdkInfo(absolute, version, release.getOrDefault("IMPLEMENTOR", "").strip(), Arrays.asList(modules.split("\\s+")), sources);
        }
    }

    private JdkTableXml() {
    }

    /**
     * Whether {@code xml} already registers {@code jdk} as {@code sdkName}, judged by meaning rather than text (so an
     * entry IntelliJ re-saved in its own layout still counts): exactly one {@code <jdk>} named {@code sdkName} in the
     * {@code ProjectJdkTable} component, with type {@code JavaSDK}, the expected {@code homePath} and the same set of
     * {@code classPath} root URLs.
     *
     * @throws IOException when the text is not well-formed XML
     */
    static boolean isCurrent(String xml, JdkInfo jdk, String sdkName) throws IOException {
        Objects.requireNonNull(xml, "xml");
        Objects.requireNonNull(jdk, "jdk");
        Objects.requireNonNull(sdkName, "sdkName");
        Element root = parse(xml).getDocumentElement();
        if (!"application".equals(root.getTagName())) {
            return false;
        }
        List<Element> matches = new ArrayList<>();
        for (Element component : children(root, "component")) {
            if (COMPONENT.equals(component.getAttribute("name"))) {
                for (Element e : children(component, "jdk")) {
                    if (sdkName.equals(nameOf(e))) {
                        matches.add(e);
                    }
                }
            }
        }
        if (matches.size() != 1) {
            return false;
        }
        Element entry = matches.get(0);
        if (!"JavaSDK".equals(valueOf(entry, "type")) || !jdk.homePath().equals(valueOf(entry, "homePath"))) {
            return false;
        }
        Set<String> classUrls = new HashSet<>();
        for (Element roots : children(entry, "roots")) {
            for (Element classPath : children(roots, "classPath")) {
                collectUrls(classPath, classUrls);
            }
        }
        return classUrls.equals(new HashSet<>(jdk.classUrls()));
    }

    /** Adds the {@code url} of every {@code <root>} below {@code element}. */
    private static void collectUrls(Element element, Set<String> urls) {
        for (Element r : children(element, "root")) {
            if (r.hasAttribute("url")) {
                urls.add(r.getAttribute("url"));
            }
            collectUrls(r, urls);
        }
    }

    private static List<Element> children(Element parent, String tag) {
        List<Element> result = new ArrayList<>();
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && tag.equals(e.getTagName())) {
                result.add(e);
            }
        }
        return result;
    }

    /** Value of the first {@code <tag value="…">} child, or {@code null}. */
    private static String valueOf(Element parent, String tag) {
        List<Element> found = children(parent, tag);
        return found.isEmpty() ? null : found.get(0).getAttribute("value");
    }

    /**
     * New text of {@code jdk.table.xml} with {@code sdkName} pointing at {@code jdk}.
     *
     * @param existingXmlOrNull current text, or {@code null} when the file does not exist
     * @throws IOException when the text is not a well-formed IntelliJ SDK table
     */
    static String merge(String existingXmlOrNull, JdkInfo jdk, String sdkName) throws IOException {
        Objects.requireNonNull(jdk, "jdk");
        Objects.requireNonNull(sdkName, "sdkName");
        Document doc = parse(existingXmlOrNull == null ? SKELETON : existingXmlOrNull);
        Element root = doc.getDocumentElement();
        if (!"application".equals(root.getTagName())) {
            throw new IOException("nieoczekiwany element główny <" + root.getTagName() + ">");
        }
        Element component = component(root);

        List<Element> old = new ArrayList<>();
        for (Node n = component.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && "jdk".equals(e.getTagName()) && sdkName.equals(nameOf(e))) {
                old.add(e);
            }
        }

        Element entry = entry(doc, jdk, sdkName);
        if (old.isEmpty()) {
            // Before the whitespace that closes the component, so the new entry sits on its own indented line
            Node last = component.getLastChild();
            Node before = last != null && last.getNodeType() == Node.TEXT_NODE && last.getTextContent().isBlank()
                    ? last : null;
            component.insertBefore(doc.createTextNode("\n    "), before);
            component.insertBefore(entry, before);
            if (before == null) {
                component.appendChild(doc.createTextNode("\n  "));
            }
        } else {
            component.replaceChild(entry, old.get(0));
            for (Element e : old.subList(1, old.size())) {
                Node prev = e.getPreviousSibling();
                if (prev != null && prev.getNodeType() == Node.TEXT_NODE && prev.getTextContent().isBlank()) {
                    component.removeChild(prev);
                }
                component.removeChild(e);
            }
        }
        return serialize(doc);
    }

    /** The {@code ProjectJdkTable} component, created when the document has none. */
    private static Element component(Element root) {
        for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && "component".equals(e.getTagName())
                    && COMPONENT.equals(e.getAttribute("name"))) {
                return e;
            }
        }
        Document doc = root.getOwnerDocument();
        Element component = doc.createElement("component");
        component.setAttribute("name", COMPONENT);
        component.appendChild(doc.createTextNode("\n  "));
        root.appendChild(doc.createTextNode("\n  "));
        root.appendChild(component);
        root.appendChild(doc.createTextNode("\n"));
        return component;
    }

    /** Value of the {@code <name value="…">} child, or {@code null}. */
    private static String nameOf(Element jdk) {
        for (Node n = jdk.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && "name".equals(e.getTagName())) {
                return e.getAttribute("value");
            }
        }
        return null;
    }

    /** The {@code <jdk>} element IntelliJ writes for a JDK home, indented as a child of the component. */
    private static Element entry(Document doc, JdkInfo jdk, String sdkName) {
        String home = jdk.homePath();
        Builder b = new Builder(doc);
        Element entry = doc.createElement("jdk");
        entry.setAttribute("version", "2");
        int level = 3;
        b.add(entry, level, b.value("name", sdkName));
        b.add(entry, level, b.value("type", "JavaSDK"));
        b.add(entry, level, b.value("version", jdk.versionString()));
        b.add(entry, level, b.value("homePath", home));

        Element roots = doc.createElement("roots");
        b.add(entry, level, roots);
        b.add(roots, level + 1, b.paths("annotationsPath", level + 1, List.of(ANNOTATIONS_URL)));
        List<String> classes = jdk.classUrls();
        List<String> sources = new ArrayList<>();
        for (String module : jdk.modules()) {
            sources.add("jar://" + home + "/lib/src.zip!/" + module);
        }
        b.add(roots, level + 1, b.paths("classPath", level + 1, classes));
        b.add(roots, level + 1, b.paths("javadocPath", level + 1, List.of()));
        b.add(roots, level + 1, b.paths("sourcePath", level + 1, jdk.hasSources() ? sources : List.of()));
        b.close(roots, level);
        b.close(entry, level - 1);
        return entry;
    }

    /** Appends indented children the way IntelliJ lays out its XML (two spaces per level). */
    private record Builder(Document doc) {

        Element value(String tag, String value) {
            Element e = doc.createElement(tag);
            e.setAttribute("value", value);
            return e;
        }

        /** {@code <tag><root type="composite"><root url=… type="simple"/>…</root></tag>}. */
        Element paths(String tag, int level, List<String> urls) {
            Element holder = doc.createElement(tag);
            Element composite = doc.createElement("root");
            composite.setAttribute("type", "composite");
            add(holder, level + 1, composite);
            for (String url : urls) {
                Element simple = doc.createElement("root");
                simple.setAttribute("url", url);
                simple.setAttribute("type", "simple");
                add(composite, level + 2, simple);
            }
            if (!urls.isEmpty()) {
                close(composite, level + 1);
            }
            close(holder, level);
            return holder;
        }

        void add(Element parent, int level, Element child) {
            parent.appendChild(doc.createTextNode("\n" + "  ".repeat(level)));
            parent.appendChild(child);
        }

        void close(Element parent, int level) {
            parent.appendChild(doc.createTextNode("\n" + "  ".repeat(level)));
        }
    }

    private static Document parse(String xml) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            // The default handler prints every parse error to stderr before throwing it
            builder.setErrorHandler(new ErrorHandler() {
                @Override
                public void warning(SAXParseException e) {
                }

                @Override
                public void error(SAXParseException e) throws SAXException {
                    throw e;
                }

                @Override
                public void fatalError(SAXParseException e) throws SAXException {
                    throw e;
                }
            });
            return builder.parse(new InputSource(new StringReader(xml)));
        } catch (SAXException e) {
            throw new IOException("niepoprawny plik XML: " + e.getMessage(), e);
        } catch (ParserConfigurationException e) {
            throw new IOException("nie można odczytać XML: " + e.getMessage(), e);
        }
    }

    private static String serialize(Document doc) throws IOException {
        try {
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            Transformer transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "no");
            StringWriter out = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(out));
            return out.toString();
        } catch (TransformerException e) {
            throw new IOException("nie można zapisać XML: " + e.getMessage(), e);
        }
    }
}
