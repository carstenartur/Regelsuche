package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Preserve the Python identity required by the retained polynomial comparisons. */
class MavenFrozenBenchmarkPythonContractTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final ObjectMapper YAML = new ObjectMapper(YAMLFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build());
    private static final String DEPENDABOT = ".github/dependabot.yml";
    private static final String POLICY = "config/quality/container-image-policy.json";
    private static final String PYTHON = "python:3.12.12-slim-bookworm@sha256:"
        + "593bd06efe90efa80dc4eee3948be7c0fde4134606dd40d8dd8dbcade98e669c";
    private static final Set<String> FILES = Set.of("Dockerfile.external-polynomial",
        "Dockerfile.external-python", "Dockerfile.native-scalar", "Dockerfile.maven-verification");
    private static final Pattern FROM = Pattern.compile("(?im)^\\s*FROM\\s+(?:--platform=\\S+\\s+)?(\\S+)");

    @Test
    void repositoryPreservesTheDeclaredBenchmarkPythonAndNarrowMaintenanceOwnership() throws IOException {
        String root = System.getProperty("regelsuche.repositoryRoot");
        assertTrue(root != null && !root.isBlank(), "Maven must expose the repository root");
        verify(Path.of(root));
    }

    @Test
    void theExplicitFourImageScopeRemainsEligibleForJavaUpdates(@TempDir Path temporary) throws IOException {
        fixture(temporary);
        assertDoesNotThrow(() -> verify(temporary));
    }

    @Test
    void synchronizedPythonAndPolicyUpdatesCannotRedefineTheRetainedRuntime(@TempDir Path temporary)
            throws IOException {
        fixture(temporary);
        for (String file : FILES) {
            Path path = temporary.resolve(file);
            Files.writeString(path, Files.readString(path).replace(PYTHON, "python:3.15.0-slim-bookworm"));
        }
        Path policy = temporary.resolve(POLICY);
        Files.writeString(policy, Files.readString(policy).replace(PYTHON, "python:3.15.0-slim-bookworm"));
        violation(temporary, "retained Python image");
    }

    @Test
    void missingPythonOwnershipRuleFailsClosed(@TempDir Path temporary) throws IOException {
        fixture(temporary);
        ObjectNode config = configuration(temporary);
        ((ObjectNode) config.required("updates").required(0)).remove("ignore");
        YAML.writeValue(temporary.resolve(DEPENDABOT).toFile(), config);
        violation(temporary, "exact Python ignore");
    }

    @Test
    void merelyIgnoringMajorPythonUpdatesIsInsufficient(@TempDir Path temporary) throws IOException {
        fixture(temporary);
        ObjectNode config = configuration(temporary);
        ((ObjectNode) config.required("updates").required(0).required("ignore").required(0))
            .putArray("update-types").add("version-update:semver-major");
        YAML.writeValue(temporary.resolve(DEPENDABOT).toFile(), config);
        violation(temporary, "exact Python ignore");
    }

    @Test
    void excludingTheWholeMixedImageWouldAlsoHideJavaMaintenance(@TempDir Path temporary) throws IOException {
        fixture(temporary);
        ObjectNode config = configuration(temporary);
        ((ObjectNode) config.required("updates").required(0)).putArray("exclude-paths")
            .add("Dockerfile.external-python");
        YAML.writeValue(temporary.resolve(DEPENDABOT).toFile(), config);
        violation(temporary, "Java maintenance");
    }

    @Test
    void newPythonImageRequiresAnExplicitOwnershipReview(@TempDir Path temporary) throws IOException {
        fixture(temporary);
        Files.writeString(temporary.resolve("Dockerfile.new-python"), "FROM " + PYTHON + "\n");
        violation(temporary, "exactly the four benchmark and verifier images");
    }

    private static void verify(Path root) throws IOException {
        Map<String, List<String>> pythonImages = pythonImages(root);
        require(pythonImages.keySet().equals(FILES), "Python ownership requires exactly the four benchmark and verifier images");
        JsonNode declarations = JSON.readTree(root.resolve(POLICY).toFile()).required("files");
        for (String file : FILES) {
            require(pythonImages.get(file).equals(List.of(PYTHON)), "retained Python image changed: " + file);
            var declaredPython = new ArrayList<String>();
            declarations.required(file).forEach(image -> {
                if (isPython(image.asText())) declaredPython.add(image.asText());
            });
            require(declaredPython.equals(List.of(PYTHON)), "retained Python policy changed: " + file);
        }
        verifyOwnership(configuration(root));
    }

    private static Map<String, List<String>> pythonImages(Path root) throws IOException {
        Map<String, List<String>> result = new TreeMap<>();
        try (var files = Files.list(root)) {
            for (Path file : files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith("Dockerfile")).toList()) {
                var images = FROM.matcher(Files.readString(file)).results().map(match -> match.group(1))
                    .filter(MavenFrozenBenchmarkPythonContractTest::isPython).toList();
                if (!images.isEmpty()) result.put(file.getFileName().toString(), images);
            }
        }
        return result;
    }

    private static boolean isPython(String image) {
        String name = image.replaceFirst("^(?:docker\\.io/)?(?:library/)?", "");
        return name.equals("python") || name.startsWith("python:") || name.startsWith("python@");
    }

    private static void verifyOwnership(ObjectNode config) {
        var jobs = new ArrayList<JsonNode>();
        config.required("updates").forEach(job -> {
            if (job.path("package-ecosystem").asText().equals("docker")) jobs.add(job);
        });
        require(jobs.size() == 1 && jobs.getFirst().path("directory").asText().equals("/"),
            "Python ownership requires one root Docker job");
        JsonNode job = jobs.getFirst();
        var ignores = new ArrayList<JsonNode>();
        job.path("ignore").forEach(rule -> {
            if (rule.path("dependency-name").asText().equals("python")) ignores.add(rule);
        });
        require(ignores.size() == 1 && ignores.getFirst().size() == 1,
            "retained runtime requires one exact Python ignore without version or update-type exceptions");
        job.path("exclude-paths").forEach(path -> require(!FILES.contains(path.asText()),
            "mixed benchmark images must retain ordinary Java maintenance"));
    }

    private static ObjectNode configuration(Path root) throws IOException {
        return (ObjectNode) YAML.readTree(root.resolve(DEPENDABOT).toFile());
    }

    private static void fixture(Path root) throws IOException {
        Files.createDirectories(root.resolve(".github"));
        Files.createDirectories(root.resolve("config/quality"));
        Files.writeString(root.resolve(DEPENDABOT), """
            version: 2
            updates:
              - package-ecosystem: docker
                directory: /
                schedule:
                  interval: weekly
                ignore:
                  - dependency-name: python
            """);
        ObjectNode policy = JSON.createObjectNode();
        ObjectNode files = policy.putObject("files");
        for (String file : FILES) {
            Files.writeString(root.resolve(file), "FROM eclipse-temurin:25.0.5.1_2-jdk-noble AS jdk\nFROM "
                + PYTHON + "\nCOPY --from=jdk /opt/java/openjdk /opt/java/openjdk\n");
            files.putArray(file).add("eclipse-temurin:25.0.5.1_2-jdk-noble").add(PYTHON);
        }
        JSON.writeValue(root.resolve(POLICY).toFile(), policy);
    }

    private static void violation(Path root, String expected) {
        var failure = assertThrows(IllegalArgumentException.class, () -> verify(root));
        assertTrue(failure.getMessage().contains(expected), failure::getMessage);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }
}
