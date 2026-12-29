package de.regelsuche.build;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MavenVisualRegressionPolicyShapeContractTest {
    private static final ObjectMapper JSON = new ObjectMapper(
        JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .build()
    );
    private static final String SCHEMA =
        "regelsuche.visual-regression-policy/v1";
    private static final String POLICY =
        "app/src/e2eTest/resources/screenshots/visual-regression-policy.json";
    private static ObjectNode fields;

    @BeforeAll
    static void readCurrentRetentionDeclaration() throws IOException {
        JsonNode shape = parseStrict(repositoryRoot().resolve(
            "regelsuche-release/src/main/resources/quality-collection/retention-map.json"
        )).required("policies").required(POLICY);
        if (!shape.isArray() || shape.size() != 2 || !SCHEMA.equals(shape.get(0).textValue())) {
            throw invalid("unexpected visual policy declaration");
        }
        fields = requireObject(shape.get(1), "policy fields");
    }

    @Test
    void repositoryVisualPolicyHasTheExactVersionedShape()
            throws IOException {
        verify(parseStrict(repositoryRoot().resolve(POLICY)));
    }

    @Test
    void retiredVisualLaunchersCannotRunGradleOrClaimSuccess() throws IOException {
        Path root = repositoryRoot();
        String command = "mvn -B -ntp -Pfull -pl regelsuche-browser-tests -am verify";
        String dockerfile = Files.readString(root.resolve("Dockerfile.visual-regression"));
        assertTrue(dockerfile.contains(command));
        assertTrue(dockerfile.contains("exit 1"));
        assertFalse(dockerfile.contains("./gradlew"));
        assertFalse(dockerfile.lines().anyMatch(line -> line.startsWith("RUN ") || line.startsWith("COPY ")));

        String legacy = Files.readString(root.resolve("gradle/visual-regression-verification.gradle"));
        assertTrue(legacy.contains("'buildVisualRegressionImage', 'verifyVisualRegression'"));
        assertTrue(legacy.contains(command));
        assertTrue(legacy.contains("throw new GradleException"));
        assertFalse(legacy.contains("commandLine"));
    }

    @Test
    void topLevelAndEnvironmentDriftFailClosed() {
        ObjectNode unknownTopLevel = validPolicy();
        unknownTopLevel.put("unexpected", true);
        expectFailure(unknownTopLevel, "visual regression policy unknown=");

        ObjectNode missingTopLevel = validPolicy();
        missingTopLevel.remove("comparison");
        expectFailure(missingTopLevel, "missing=[comparison]");

        ObjectNode unknownEnvironment = validPolicy();
        ((ObjectNode) unknownEnvironment.get("environment"))
            .put("unexpected", true);
        expectFailure(unknownEnvironment, "visual regression environment unknown=");

        ObjectNode missingEnvironment = validPolicy();
        ((ObjectNode) missingEnvironment.get("environment"))
            .remove("timezoneId");
        expectFailure(missingEnvironment, "missing=[timezoneId]");

        ObjectNode missingBrowserVersion = validPolicy();
        ((ObjectNode) missingBrowserVersion.get("environment")).remove("browserVersion");
        expectFailure(missingBrowserVersion, "missing=[browserVersion]");

        ObjectNode wrongSchema = validPolicy();
        wrongSchema.put("schema", "unsupported");
        expectFailure(wrongSchema, "unsupported visual regression policy schema");
    }

    @Test
    void historicalPolicyRemainsReadable() throws IOException {
        verify(parseStrict(repositoryRoot().resolve(
            "regelsuche-release/src/test/resources/quality-collection/historical-visual-regression-policy.json"
        )));
    }

    @Test
    void comparisonAndBaselineDriftFailClosed() {
        ObjectNode policy = validPolicy();
        verify(policy);
        ObjectNode comparison = (ObjectNode) policy.get("comparison");
        comparison.put("channelTolerance", 1.5);
        expectFailure(policy, "channelTolerance");
        comparison.put("channelTolerance", 1);
        comparison.put("maxDiffRatio", Double.NaN);
        expectFailure(policy, "maxDiffRatio");
        comparison.put("maxDiffRatio", 0.1);
        comparison.put("extra", false);
        expectFailure(policy, "unknown=[extra]");
        comparison.remove("extra");
        comparison.remove("changedPixelArgb");
        expectFailure(policy, "missing=[changedPixelArgb]");

        ObjectNode other = validPolicy();
        ObjectNode baselines = (ObjectNode) other.get("baselines");
        ObjectNode frame = (ObjectNode) baselines.get("example.png");
        frame.put("byteLength", "123");
        expectFailure(other, "byteLength");
        frame.put("byteLength", 123);
        frame.put("gitBlobSha", "  ");
        expectFailure(other, "gitBlobSha");
        frame.put("gitBlobSha", "abc");
        baselines.set(" ", frame);
        expectFailure(other, "blank key");
        baselines.removeAll();
        expectFailure(other, "empty inventory");
    }

    private static void verify(JsonNode value) {
        ObjectNode policy = requireObject(value, "visual regression policy");
        if (!SCHEMA.equals(policy.path("schema").textValue())) {
            throw invalid("unsupported visual regression policy schema");
        }
        ObjectNode body = policy.deepCopy();
        body.remove("schema");
        verifyShape(body, fields, "visual regression policy");
    }

    private static void verifyShape(JsonNode value, JsonNode shape, String label) {
        if (shape.isObject()) {
            ObjectNode object = requireObject(value, label);
            Set<String> expected = new TreeSet<>();
            shape.properties().forEach(entry -> expected.add(entry.getKey()));
            requireExactFields(object, expected, label);
            for (String key : expected) {
                String child = shape == fields ? "visual regression " + key : label + "." + key;
                verifyShape(object.get(key), shape.get(key), child);
            }
        } else if (shape.isArray()) {
            verifyInventory(value, shape, label);
        } else {
            verifyScalar(value, shape, label);
        }
    }

    private static void verifyInventory(JsonNode value, JsonNode shape, String label) {
        if (shape.size() != 3 || !"object".equals(shape.get(0).textValue())
                || !shape.get(1).isObject() || !shape.get(2).isBoolean()) {
            throw invalid("unsupported inventory shape for " + label);
        }
        ObjectNode inventory = requireObject(value, label);
        if (!shape.get(2).booleanValue() && inventory.isEmpty()) {
            throw invalid(label + " empty inventory");
        }
        inventory.properties().forEach(entry -> {
            if (entry.getKey().isBlank()) throw invalid(label + " blank key");
            verifyShape(entry.getValue(), shape.get(1), label + "." + entry.getKey());
        });
    }

    private static void verifyScalar(JsonNode value, JsonNode shape, String label) {
        boolean valid = switch (shape.asText()) {
            case "string" -> value.isTextual() && !value.textValue().isBlank();
            case "integer" -> value.isIntegralNumber();
            case "number" -> value.isNumber()
                && (value.isIntegralNumber() || Double.isFinite(value.doubleValue()));
            default -> throw invalid("unsupported declaration for " + label);
        };
        if (!valid) throw invalid(label + " expected " + shape);
    }

    private static JsonNode parseStrict(Path path) throws IOException {
        try (JsonParser parser = JSON.getFactory().createParser(path.toFile())) {
            JsonNode document = JSON.readTree(parser);
            if (document == null) {
                throw invalid("empty JSON document: " + path);
            }
            if (parser.nextToken() != null) {
                throw invalid("trailing JSON content: " + path);
            }
            return document;
        } catch (JsonProcessingException exception) {
            throw invalid(
                "invalid JSON " + path + ": "
                    + exception.getOriginalMessage(),
                exception
            );
        }
    }

    private static ObjectNode requireObject(
        JsonNode value,
        String context
    ) {
        if (!(value instanceof ObjectNode object)) {
            throw invalid(context + " must be a JSON object");
        }
        return object;
    }

    private static void requireExactFields(
        ObjectNode value,
        Set<String> expected,
        String context
    ) {
        Set<String> actual = new TreeSet<>();
        value.properties().forEach(entry -> actual.add(entry.getKey()));
        Set<String> unknown = new TreeSet<>(actual);
        unknown.removeAll(expected);
        Set<String> missing = new TreeSet<>(expected);
        missing.removeAll(actual);
        if (!unknown.isEmpty() || !missing.isEmpty()) {
            throw invalid(
                context + " unknown=" + unknown + " missing=" + missing
            );
        }
    }

    private static ObjectNode validPolicy() {
        ObjectNode policy = JSON.createObjectNode();
        policy.put("schema", SCHEMA);
        ObjectNode environment = policy.putObject("environment");
        environment.put("containerImage", "example/image:v1.2.3");
        environment.put("playwrightVersion", "1.2.3");
        environment.put("browser", "chromium");
        environment.put("browserVersion", "1.2.3.4");
        environment.put("viewportWidth", 1400);
        environment.put("viewportHeight", 900);
        environment.put("deviceScaleFactor", 1.0);
        environment.put("locale", "en-US");
        environment.put("timezoneId", "UTC");
        policy.putObject("comparison").put("channelTolerance", 1)
            .put("maxDiffRatio", 0.1).put("changedPixelArgb", "ffff00ff");
        policy.putObject("baselines").putObject("example.png")
            .put("gitBlobSha", "abc").put("byteLength", 123);
        return policy;
    }

    private static void expectFailure(JsonNode value, String fragment) {
        IllegalArgumentException failure = assertThrows(
            IllegalArgumentException.class,
            () -> verify(value)
        );
        assertTrue(
            failure.getMessage().contains(fragment),
            () -> "expected <" + fragment + "> in <"
                + failure.getMessage() + ">"
        );
    }

    private static Path repositoryRoot() {
        String configured = System.getProperty("regelsuche.repositoryRoot");
        if (configured == null || configured.isBlank()) {
            throw new AssertionError(
                "Maven must expose maven.multiModuleProjectDirectory to tests"
            );
        }
        return Path.of(configured).toAbsolutePath().normalize();
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException(
            "visual regression policy invalid: " + message
        );
    }

    private static IllegalArgumentException invalid(
        String message,
        Throwable cause
    ) {
        return new IllegalArgumentException(
            "visual regression policy invalid: " + message,
            cause
        );
    }
}
