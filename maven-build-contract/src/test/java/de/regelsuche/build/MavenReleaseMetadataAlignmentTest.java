package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

/**
 * Read-only JDK/Maven authority for the version-alignment check in the release
 * lifecycle. ReleaseMetadataTransition uses the same verifier before and after a metadata change.
 */
class MavenReleaseMetadataAlignmentTest {
    private static final JsonFactory JSON_FACTORY = JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
    private static final ObjectMapper JSON = new ObjectMapper(JSON_FACTORY);
    private static final Pattern VERSION_LINE = Pattern.compile(
        "(?m)^[ \\t]*version[ \\t]*=[ \\t]*(\\S+)[ \\t]*$");
    private static final Pattern MODULE = Pattern.compile(
        "[A-Za-z0-9_.-]+(?:/[A-Za-z0-9_.-]+)*");
    private static final String OPENAPI = "app/src/main/resources/web/openapi/openapi.json";

    @Test
    void checkedInReactorAndPublicationMetadataAgree() throws Exception {
        Path root = MavenPomTestSupport.repositoryRoot();
        String declared = ReleaseMetadata.version(root);
        String requested = System.getProperty("regelsuche.expectedDevelopmentVersion", declared);
        verify(root, requested);
    }

    @Test
    void exactPublishedVersionUsesTheSameMavenMetadataContract(@TempDir Path temp)
            throws Exception {
        Path root = fixture(temp);
        for (String relative : List.of(
                "product-version.properties", "CITATION.cff", "CITATION.md",
                ".zenodo.json", "codemeta.json", OPENAPI, "pom.xml",
                "child/pom.xml")) {
            Path file = root.resolve(relative);
            Files.writeString(file, Files.readString(file).replace(
                "1.2.3-SNAPSHOT", "1.2.3"));
        }
        addReleaseDates(root, "2026-11-18");
        assertDoesNotThrow(() -> verify(root, "1.2.3"));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.4"));
    }

    @Test
    void rejectsConflictingMissingOrMalformedReleaseDates(@TempDir Path temp)
            throws Exception {
        Path root = fixture(temp);
        for (String relative : List.of(
                "product-version.properties", "CITATION.cff", "CITATION.md",
                ".zenodo.json", "codemeta.json", OPENAPI, "pom.xml",
                "child/pom.xml")) {
            Path file = root.resolve(relative);
            Files.writeString(file, Files.readString(file).replace(
                "1.2.3-SNAPSHOT", "1.2.3"));
        }
        addReleaseDates(root, "2026-11-18");
        assertDoesNotThrow(() -> verify(root, "1.2.3"));

        Path zenodo = root.resolve(".zenodo.json");
        Files.writeString(zenodo, Files.readString(zenodo)
            .replace("2026-11-18", "2026-11-19"));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Files.writeString(zenodo, Files.readString(zenodo)
            .replace("2026-11-19", "2026-11-18"));

        Path cff = root.resolve("CITATION.cff");
        String originalCff = Files.readString(cff);
        Files.writeString(cff, originalCff.replace(
            "date-released: \"2026-11-18\"\n", ""));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Files.writeString(cff, originalCff + "date-released: \"2026-11-18\"\n");
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));
        Files.writeString(cff, originalCff);

        Path codemeta = root.resolve("codemeta.json");
        Files.writeString(codemeta, Files.readString(codemeta)
            .replace("2026-11-18", "2026-02-30"));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3"));

        Path snapshot = fixture(temp.resolve("snapshot"));
        addReleaseDates(snapshot, "2026-11-18");
        assertThrows(IllegalArgumentException.class,
            () -> verify(snapshot, "1.2.3-SNAPSHOT"));
    }

    @Test
    void rejectsPartialMetadataAndUnlistedProfileModules(@TempDir Path temp) throws Exception {
        Path root = fixture(temp);
        assertDoesNotThrow(() -> verify(root, "1.2.3-SNAPSHOT"));
        Path openapi = root.resolve(OPENAPI);
        Files.writeString(openapi, "{\"info\":{\"version\":\"1.2.4-SNAPSHOT\"}}");
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3-SNAPSHOT"));
        Files.writeString(openapi, "{\"info\":{\"version\":\"1.2.3-SNAPSHOT\"}}");
        Path properties = root.resolve("product-version.properties");
        Files.writeString(properties, "version=1.2.3-SNAPSHOT\nversion=1.2.3-SNAPSHOT\n");
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3-SNAPSHOT"));
        Files.writeString(properties, "version=1.2.3-SNAPSHOT\n");
        Path rootPom = root.resolve("pom.xml");
        Files.writeString(rootPom, Files.readString(rootPom).replace(
            "</project>", "<profiles><profile><id>hidden</id><modules>"
                + "<module>missing</module></modules></profile></profiles></project>"));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3-SNAPSHOT"));
    }

    @Test
    void rejectsSpoofedReactorVersionAndDuplicateJson(@TempDir Path temp) throws Exception {
        Path root = fixture(temp);
        Path child = root.resolve("child/pom.xml");
        Files.writeString(child, Files.readString(child).replace(
            "<version>1.2.3-SNAPSHOT</version>",
            "<version>1.2.4-SNAPSHOT</version>"));
        assertThrows(IllegalArgumentException.class, () -> verify(root, "1.2.3-SNAPSHOT"));
        Files.writeString(child, modulePom("1.2.3-SNAPSHOT"));
        Files.writeString(root.resolve(".zenodo.json"),
            "{\"version\":\"1.2.3-SNAPSHOT\",\"version\":\"1.2.3-SNAPSHOT\"}");
        assertThrows(IOException.class, () -> verify(root, "1.2.3-SNAPSHOT"));
    }

    static Set<Path> verify(Path root, String expected) throws Exception {
        return ReleaseMetadata.verify(root, expected);
    }

    static String oneVersion(String properties) { return ReleaseMetadata.oneVersion(properties); }
    static void checkNoSymbolicPath(Path path) { ReleaseMetadata.checkNoSymbolicPath(path); }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    private static void addReleaseDates(Path root, String date) throws IOException {
        Path cff = root.resolve("CITATION.cff");
        Files.writeString(cff, Files.readString(cff) + "date-released: \"" + date + "\"\n");
        Path citation = root.resolve("CITATION.md");
        Files.writeString(citation, Files.readString(citation)
            + "  date         = {" + date + "},\n");
        for (String file : List.of(".zenodo.json", "codemeta.json")) {
            Path path = root.resolve(file);
            String field = ".zenodo.json".equals(file) ? "publication_date" : "datePublished";
            com.fasterxml.jackson.databind.node.ObjectNode node =
                (com.fasterxml.jackson.databind.node.ObjectNode) JSON.readTree(path.toFile());
            node.put(field, date);
            Files.writeString(path, JSON.writeValueAsString(node));
        }
    }

    private static Path fixture(Path root) throws IOException {
        Files.createDirectories(root.resolve("child"));
        Files.createDirectories(root.resolve("app/src/main/resources/web/openapi"));
        Files.writeString(root.resolve("product-version.properties"), "version=1.2.3-SNAPSHOT\n");
        Files.writeString(root.resolve("CITATION.cff"), "version: \"1.2.3-SNAPSHOT\"\n");
        Files.writeString(root.resolve("CITATION.md"),
            "Version 1.2.3-SNAPSHOT.\n  version = {1.2.3-SNAPSHOT},\n");
        Files.writeString(root.resolve(".zenodo.json"), "{\"version\":\"1.2.3-SNAPSHOT\"}");
        Files.writeString(root.resolve("codemeta.json"), "{\"version\":\"1.2.3-SNAPSHOT\"}");
        Files.writeString(root.resolve(OPENAPI),
            "{\"info\":{\"version\":\"1.2.3-SNAPSHOT\"}}");
        Files.writeString(root.resolve("pom.xml"),
            "<project xmlns=\"http://maven.apache.org/POM/4.0.0\">"
                + "<modelVersion>4.0.0</modelVersion><groupId>de.regelsuche</groupId>"
                + "<artifactId>regelsuche-parent</artifactId><version>1.2.3-SNAPSHOT</version>"
                + "<modules><module>child</module></modules></project>");
        Files.writeString(root.resolve("child/pom.xml"), modulePom("1.2.3-SNAPSHOT"));
        return root;
    }

    private static String modulePom(String version) {
        return "<project xmlns=\"http://maven.apache.org/POM/4.0.0\">"
            + "<modelVersion>4.0.0</modelVersion><parent><groupId>de.regelsuche</groupId>"
            + "<artifactId>regelsuche-parent</artifactId><version>" + version
            + "</version><relativePath>../pom.xml</relativePath></parent>"
            + "<artifactId>child</artifactId></project>";
    }
}
