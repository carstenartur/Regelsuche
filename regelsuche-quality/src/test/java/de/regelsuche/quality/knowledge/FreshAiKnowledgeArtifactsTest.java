package de.regelsuche.quality.knowledge;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Controls for the additional Maven freshness boundary, not a substitute for extraction tests. */
class FreshAiKnowledgeArtifactsTest {
    @TempDir Path temporary;

    @Test void requiresFreshOutputsFromEveryNativeLifecycleStage() throws Exception {
        var fixture = prepare();
        Instant start = Instant.now().minusSeconds(1);
        assertTrue(verify(fixture, start).passed());
        Path benchmark = fixture.root().resolve("benchmark.json");
        Files.setLastModifiedTime(benchmark, FileTime.from(start.minusSeconds(1)));
        assertTrue(verify(fixture, start).errors().stream().anyMatch(error -> error.contains("predates")));
        Files.writeString(benchmark, "{}");
        Files.delete(fixture.root().resolve("check.json"));
        assertTrue(verify(fixture, start).errors().stream().anyMatch(error -> error.contains("check.json")));
    }

    @Test void aFreshCheckCannotPromoteAStaleContextPackOrBypassSemanticCoverage() throws Exception {
        var fixture = prepare();
        Instant start = Instant.now().minusSeconds(1);
        Path pack = fixture.root().resolve("context-packs/old-pack.md");
        Files.writeString(pack, "old context");
        Files.setLastModifiedTime(pack, FileTime.from(start.minusSeconds(1)));
        assertFalse(verify(fixture, start).passed());
        Files.delete(pack);
        Files.writeString(fixture.root().resolve("classes.json"), "{\"classes\":[]}");
        assertTrue(verify(fixture, start).errors().stream().anyMatch(error -> error.contains("BOUNDARY_NOT_EXTRACTED")));
    }

    @Test void linkedOutputsAndMissingReactorTimeCannotPass() throws Exception {
        var fixture = prepare();
        assertFalse(verify(fixture, null).passed());
        Path original = fixture.root().resolve("check.json");
        Files.delete(original);
        Files.createSymbolicLink(original, fixture.root().resolve("benchmark.json"));
        assertTrue(verify(fixture, Instant.now().minusSeconds(1)).errors().stream()
            .anyMatch(error -> error.contains("linked")));
    }

    private KnowledgeFixture.Prepared prepare() throws Exception {
        var source = KnowledgeFixture.read();
        var fixture = KnowledgeFixture.prepare(source, source.required("cases").get(0), temporary.resolve("case"));
        // The shared fixture exercises repository checks; these sentinels isolate freshness checks only.
        for (String file : List.of("complexity.html", "metrics-snapshot.json", "trend.json", "trend.html",
                "optimization.json", "optimization.html", "benchmark.json", "benchmark.html", "check.json",
                "native-maven-extraction.json"))
            Files.writeString(fixture.root().resolve(file), "{}");
        Files.writeString(fixture.root().resolve("check.json"), "{\"passed\":true}");
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        var receipt = json.createObjectNode().put("schema", "regelsuche.native-ai-extraction/v1");
        for (String artifact : List.of("index", "complexity", "check"))
            receipt.put(artifact + "Sha256", ReleasedAiKnowledgeJar.sha256(fixture.root().resolve(artifact + ".json")));
        Files.writeString(fixture.root().resolve("native-maven-extraction.json"), json.writeValueAsString(receipt));
        return fixture;
    }

    private static AiKnowledgeArtifacts.Result verify(KnowledgeFixture.Prepared fixture, Instant start) {
        return FreshAiKnowledgeArtifacts.verify(fixture.root(), fixture.contract(), start);
    }
}
