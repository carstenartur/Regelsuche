package de.regelsuche.quality.knowledge;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/** Frozen observations from the old verifier, independent of the Java implementation. */
final class KnowledgeFixture {
    private KnowledgeFixture() {}

    static JsonNode read() throws IOException {
        try (var stream = KnowledgeFixture.class.getResourceAsStream(
                "/ai-knowledge/legacy-verifier-cases-v1.json")) {
            assertNotNull(stream, "frozen legacy observations are required");
            return new ObjectMapper().readTree(stream);
        }
    }

    static Prepared prepare(JsonNode fixture, JsonNode scenario, Path directory) throws IOException {
        Files.createDirectories(directory);
        Path root = Files.createDirectory(directory.resolve("artifacts"));
        var files = new LinkedHashMap<String, String>();
        fixture.path("files").properties().forEach(entry -> files.put(entry.getKey(), entry.getValue().asText()));
        scenario.path("files").properties().forEach(entry -> {
            if (entry.getValue().isNull()) files.remove(entry.getKey());
            else files.put(entry.getKey(), entry.getValue().asText());
        });
        for (var entry : files.entrySet()) {
            Path target = root.resolve(entry.getKey());
            Files.createDirectories(target.getParent());
            Files.writeString(target, entry.getValue(), UTF_8);
        }
        Path contract = directory.resolve("coverage-contract.json");
        String contractText = scenario.path("contract").isTextual()
            ? scenario.path("contract").asText() : fixture.path("coverageContract").asText();
        Files.writeString(contract, contractText, UTF_8);
        return new Prepared(root, contract, Map.copyOf(files), contractText);
    }

    static Path repository() {
        String root = System.getProperty("regelsuche.repositoryRoot");
        assertNotNull(root, "Maven/Gradle must supply the checkout root");
        return Path.of(root);
    }

    record Prepared(Path root, Path contract, Map<String, String> files, String contractText) {
        void assertUnchanged() throws IOException {
            try (var entries = Files.walk(root)) {
                assertEquals(files.size(), entries.filter(Files::isRegularFile).count(),
                    "verification must not add or remove evidence");
            }
            for (var entry : files.entrySet()) {
                assertEquals(entry.getValue(), Files.readString(root.resolve(entry.getKey()), UTF_8),
                    entry.getKey());
            }
            assertEquals(contractText, Files.readString(contract, UTF_8), "coverage contract");
        }
    }
}
