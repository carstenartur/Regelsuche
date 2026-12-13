package de.regelsuche.quality.knowledge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

class AiKnowledgeArtifactsTest {
    @TempDir Path temporary;

    @TestFactory
    Stream<DynamicTest> replaysFrozenLegacyDecisionsWithTwoExplicitNullRejections() throws Exception {
        JsonNode fixture = KnowledgeFixture.read();
        assertEquals("regelsuche.ai-knowledge-legacy-characterization/v1", fixture.path("schema").asText());
        assertEquals(97, fixture.path("cases").size());
        byte[] source = Files.readAllBytes(KnowledgeFixture.repository().resolve(
            fixture.path("referenceSource").asText()));
        assertEquals(fixture.path("referenceSourceSha256").asText(),
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(source)));
        var tests = new ArrayList<DynamicTest>();
        for (JsonNode scenario : fixture.path("cases")) {
            tests.add(DynamicTest.dynamicTest(scenario.path("name").asText(), () -> replay(fixture, scenario)));
        }
        return tests.stream();
    }

    private void replay(JsonNode fixture, JsonNode scenario) throws Exception {
        var input = KnowledgeFixture.prepare(fixture, scenario,
            temporary.resolve(scenario.path("name").asText()));
        var actual = AiKnowledgeArtifacts.verify(input.root(), input.contract());
        assertEquals(scenario.path("expectedJavaExit").asInt(), actual.passed() ? 0 : 1);
        assertEquals(strings(scenario.path("legacyWarnings")), normalize(actual.warnings(), input));
        if (scenario.path("explicitNullHardening").asBoolean()) {
            assertEquals(0, scenario.path("legacyExit").asInt(), "the old acceptance must remain visible");
            String error = scenario.path("name").asText().startsWith("evidence-")
                ? "evidence.json is empty; expected repository evidence artifacts"
                : "complexity.json must contain an object";
            assertEquals(List.of(error), actual.errors());
        } else {
            assertEquals(scenario.path("legacyExit").asInt(), actual.passed() ? 0 : 1);
            assertEquals(strings(scenario.path("legacyErrors")), normalize(actual.errors(), input));
        }
        input.assertUnchanged();
    }

    @Test
    void missingRootFailsWithoutCreatingArtifacts() {
        Path missing = temporary.resolve("absent");
        var result = AiKnowledgeArtifacts.verify(missing, temporary.resolve("contract.json"));
        assertFalse(result.passed());
        assertEquals(List.of("artifact root does not exist: " + missing), result.errors());
        assertFalse(Files.exists(missing));
    }

    @Test
    void nativeMavenPolicyKeepsTheQualifiedReleaseAndAllExistingRatchets() throws Exception {
        JsonNode policy = new com.fasterxml.jackson.databind.ObjectMapper().readTree(KnowledgeFixture.repository()
            .resolve("config/quality/ai-knowledge-maven-policy.json").toFile());
        assertEquals("0.1.10", policy.at("/release/version").asText());
        assertEquals("75fbcd25df9f4ad32b047e809ed1a237fb7967bdc9637c397de4ed9b36ce48af",
            policy.at("/release/sha256").asText());
        assertEquals(21.7, policy.required("maxCognitiveDebt").doubleValue());
        assertEquals(65, policy.required("maxMethodCognitiveComplexity").intValue());
        assertEquals(35, policy.required("maxMethodCyclomaticComplexity").intValue());
        assertEquals(4.0, policy.required("maxAverageMethodCognitiveComplexity").doubleValue());
        assertEquals(4.0, policy.required("maxAverageMethodCyclomaticComplexity").doubleValue());
        assertEquals(10.0, policy.required("maxCognitiveDebtIncrease").doubleValue());
        assertEquals(3.0, policy.required("maxConceptRadiusIncrease").doubleValue());
        assertEquals(15000.0, policy.required("maxContextTokenIncrease").doubleValue());
    }

    private static List<String> strings(JsonNode array) {
        var values = new ArrayList<String>();
        array.forEach(value -> values.add(value.asText()));
        return values;
    }

    private static List<String> normalize(List<String> messages, KnowledgeFixture.Prepared input) {
        return messages.stream().map(message -> {
            String value = message.replace(input.root().toString(), "<ARTIFACT_ROOT>")
                .replace(input.contract().toString(), "<COVERAGE_CONTRACT>");
            // Parser implementation details are not part of the legacy decision contract.
            if (value.startsWith("cannot parse ")) {
                int colon = value.indexOf(": ");
                if (colon >= 0) value = value.substring(0, colon);
            }
            return value;
        }).toList();
    }
}
