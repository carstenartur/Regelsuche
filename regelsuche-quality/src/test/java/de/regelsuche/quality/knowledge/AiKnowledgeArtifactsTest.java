package de.regelsuche.quality.knowledge;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void requiredAdapterUsesTheJavaAuthorityAndRetainsNativeProduction() throws Exception {
        String adapter = Files.readString(
            KnowledgeFixture.repository().resolve("gradle/ai-knowledge-verification.gradle"), UTF_8);
        assertTrue(adapter.contains("dependsOn ':regelsuche-quality:test'"));
        assertTrue(adapter.contains("mainClass = 'de.regelsuche.quality.knowledge.AiKnowledgeArtifactsMain'"));
        assertTrue(adapter.contains("dependsOn pluginLifecycle, verifyAiKnowledgeCoverageControls"));
        assertTrue(adapter.contains("dependsOn pluginArtifactVerification, verifyComplexityHotspots"));
        for (String retired : List.of("aiKnowledgePython", "verify-ai-knowledge-artifacts.py",
                "test_ai_knowledge_coverage.py")) {
            assertFalse(adapter.contains(retired), "required artifact authority still uses " + retired);
        }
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
