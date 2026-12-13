package de.regelsuche.build;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/** Validates the Root POM and its derived publication metadata. */
final class ReleaseMetadata {
    private static final JsonFactory JSON_FACTORY = JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
    private static final ObjectMapper JSON = new ObjectMapper(JSON_FACTORY);
    private static final Pattern VERSION_LINE = Pattern.compile(
        "(?m)^[ \\t]*version[ \\t]*=[ \\t]*(\\S+)[ \\t]*$");
    private static final Pattern MODULE = Pattern.compile(
        "[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*");
    private static final String OPENAPI = "app/src/main/resources/web/openapi/openapi.json";

    static String version(Path root) throws Exception {
        Path pom = root.resolve("pom.xml");
        checkNoSymbolicPath(pom);
        String version = ReleasePom.directChildText(ReleasePom.parse(pom).getDocumentElement(), "version");
        require(version != null && version.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-SNAPSHOT)?"), "root POM must declare one product version");
        return version;
    }

    static Set<Path> verify(Path root, String expected) throws Exception {
        require(expected != null && expected.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-SNAPSHOT)?"),
            "invalid required release version");
        require(expected.equals(oneVersion(read(root, "product-version.properties"))),
            "product-version.properties version differs from expected " + expected);
        String cff = read(root, "CITATION.cff");
        require(Pattern.compile("(?m)^version:[ \\t]*[\"']?"
            + Pattern.quote(expected) + "[\"']?[ \\t]*$")
            .matcher(cff).find(), "CITATION.cff version differs");
        String citation = read(root, "CITATION.md");
        require(citation.contains("Version " + expected + ".")
                && Pattern.compile("(?m)^[ \\t]*version[ \\t]*=[ \\t]*\\{"
                    + Pattern.quote(expected) + "\\},[ \\t]*$")
                    .matcher(citation).find(),
            "CITATION.md prose or BibTeX version differs");
        for (String path : List.of(".zenodo.json", "codemeta.json")) {
            require(expected.equals(jsonVersion(root.resolve(path), "version")),
                path + " version differs");
        }
        require(expected.equals(jsonVersion(root.resolve(OPENAPI), "info", "version")),
            "OpenAPI info.version differs");
        verifyPublicationDates(root, expected);

        Set<Path> poms = verifyPoms(root, expected);
        System.out.println("releaseMetadata=VERIFIED version=" + expected
            + " mavenPoms=" + poms.size() + " openapi=true");
        return poms;
    }

    static Set<Path> verifyPoms(Path root, String expected) throws Exception {
        Set<Path> visited = new HashSet<>();
        visitPom(root.toAbsolutePath().normalize(),
            root.toAbsolutePath().normalize().resolve("pom.xml"), expected,
            new HashSet<>(), visited);
        require(!visited.isEmpty(), "no Maven POMs visited");
        return Set.copyOf(visited);
    }

    private static void verifyPublicationDates(Path root, String version) throws IOException {
        String cff = read(root, "CITATION.cff");
        String citation = read(root, "CITATION.md");
        String cffDate = singleDateLine(cff,
            Pattern.compile("(?m)^date-released[ \\t]*:[ \\t]*([^\\r\\n]*)$"),
            false, "CITATION.cff date-released");
        String citationDate = singleDateLine(citation,
            Pattern.compile("(?m)^[ \\t]*date[ \\t]*=[ \\t]*([^\\r\\n]*)$"),
            true, "CITATION.md BibTeX date");
        String zenodoDate = optionalJsonString(root.resolve(".zenodo.json"),
            "publication_date");
        String codemetaDate = optionalJsonString(root.resolve("codemeta.json"),
            "datePublished");
        if (version.endsWith("-SNAPSHOT")) {
            require(cffDate == null && citationDate == null
                    && zenodoDate == null && codemetaDate == null,
                "snapshot metadata must not retain publication dates");
            return;
        }
        require(cffDate != null && citationDate != null
                && zenodoDate != null && codemetaDate != null,
            "published metadata must declare all four release dates");
        require(cffDate.equals(citationDate) && cffDate.equals(zenodoDate)
                && cffDate.equals(codemetaDate),
            "release dates differ across CFF, BibTeX, Zenodo and CodeMeta");
        require(cffDate.matches("\\d{4}-\\d{2}-\\d{2}"),
            "publication date must be an ISO local date");
        try {
            require(cffDate.equals(LocalDate.parse(cffDate).toString()),
                "publication date must be canonical ISO local date");
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("invalid calendar date: " + cffDate, exception);
        }
    }

    private static String singleDateLine(String text, Pattern pattern,
            boolean bibtex, String field) {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) return null;
        String value = matcher.group(1).trim();
        require(!matcher.find(), "duplicate " + field);
        if (bibtex) {
            Matcher wrapped = Pattern.compile("\\{([^{}]*)\\},").matcher(value);
            require(wrapped.matches(), "malformed " + field);
            return wrapped.group(1);
        }
        if ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'"))) {
            value = value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String optionalJsonString(Path path, String key) throws IOException {
        checkNoSymbolicPath(path);
        try (JsonParser parser = JSON_FACTORY.createParser(path.toFile())) {
            JsonNode root = JSON.readTree(parser);
            require(root != null && root.isObject(), "not a JSON object: " + path);
            require(parser.nextToken() == null, "trailing JSON content: " + path);
            JsonNode value = root.get(key);
            if (value == null) return null;
            require(value.isTextual(), "non-string publication date: " + path);
            return value.textValue();
        }
    }

    private static String jsonVersion(Path path, String... keys) throws IOException {
        checkNoSymbolicPath(path);
        try (JsonParser parser = JSON_FACTORY.createParser(path.toFile())) {
            JsonNode node = JSON.readTree(parser);
            require(node != null && node.isObject(), "not a JSON object: " + path);
            for (String key : keys) {
                require(node.isObject() && node.has(key),
                    "missing JSON metadata " + key + ": " + path);
                node = node.get(key);
            }
            require(node.isTextual(), "metadata version must be textual: " + path);
            require(parser.nextToken() == null, "trailing JSON content: " + path);
            return node.textValue();
        }
    }

    static String oneVersion(String properties) {
        Matcher matcher = VERSION_LINE.matcher(properties);
        require(matcher.find(), "product-version.properties has no version");
        String version = matcher.group(1);
        require(!matcher.find(), "product-version.properties declares more than one version");
        return version;
    }

    private static String read(Path root, String path) throws IOException {
        Path file = root.resolve(path);
        checkNoSymbolicPath(file);
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    private static void visitPom(Path root, Path pom, String version,
            Set<Path> active, Set<Path> visited) throws Exception {
        require(pom.normalize().startsWith(root), "Maven module escaped repository");
        checkNoSymbolicPath(pom);
        require(Files.isRegularFile(pom), "missing Maven POM: " + pom);
        require(!active.contains(pom), "cyclic Maven reactor module: " + pom);
        if (visited.contains(pom)) return;
        active.add(pom);
        Document document = ReleasePom.parse(pom);
        Element project = document.getDocumentElement();
        require("project".equals(project.getLocalName())
                && "http://maven.apache.org/POM/4.0.0".equals(project.getNamespaceURI()),
            "unexpected Maven POM namespace: " + pom);
        Element parent = ReleasePom.directChild(project, "parent");
        if (pom.equals(root.resolve("pom.xml"))) {
            require("regelsuche-parent".equals(
                ReleasePom.directChildText(project, "artifactId")),
                "unexpected root Maven artifact");
            require(version.equals(ReleasePom.directChildText(project, "version")),
                "root POM version differs");
        } else {
            require(parent != null && "regelsuche-parent".equals(
                ReleasePom.directChildText(parent, "artifactId")),
                "module does not inherit Regelsuche parent: " + pom);
            require(version.equals(ReleasePom.directChildText(parent, "version")),
                "module parent version differs: " + pom);
            String ownVersion = ReleasePom.directChildText(project, "version");
            require(ownVersion == null || version.equals(ownVersion),
                "module declares conflicting own version: " + pom);
        }
        List<String> modules = new ArrayList<>();
        Element directModules = ReleasePom.directChild(project, "modules");
        if (directModules != null) {
            modules.addAll(ReleasePom.directChildTexts(directModules, "module"));
        }
        Element profiles = ReleasePom.directChild(project, "profiles");
        for (Element profile : children(profiles, "profile")) {
            Element profileModules = ReleasePom.directChild(profile, "modules");
            if (profileModules != null) {
                modules.addAll(ReleasePom.directChildTexts(profileModules, "module"));
            }
        }
        for (String name : modules) {
            require(MODULE.matcher(name).matches() && !List.of(name.split("/")).contains(".."), "invalid Maven module path: " + name);
            Path child = pom.getParent().resolve(name).resolve("pom.xml").normalize();
            require(child.startsWith(root), "Maven module escaped repository: " + name);
            visitPom(root, child, version, active, visited);
        }
        active.remove(pom);
        visited.add(pom);
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> result = new ArrayList<>();
        if (parent != null) {
            for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node instanceof Element element && name.equals(element.getLocalName())) {
                    result.add(element);
                }
            }
        }
        return result;
    }

    static void checkNoSymbolicPath(Path path) {
        Path absolute = path.toAbsolutePath().normalize();
        for (Path parent = absolute; parent != null; parent = parent.getParent()) {
            require(!Files.isSymbolicLink(parent), "symlink in metadata path: " + parent);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

}
