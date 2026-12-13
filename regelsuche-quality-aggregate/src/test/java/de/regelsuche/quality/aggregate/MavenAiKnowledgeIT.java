package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.quality.complexity.ComplexityHotspotReportMain;
import de.regelsuche.quality.knowledge.FreshAiKnowledgeArtifacts;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Post-verifies the official Maven plugin's freshly generated, policy-checked snapshot. */
class MavenAiKnowledgeIT {
    @Test
    void nativeExtractionMeetsTheCurrentSemanticCoverageAndHotspotContracts() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        Path artifacts = root.resolve("target/ai-knowledge");
        var result = FreshAiKnowledgeArtifacts.verify(artifacts,
            root.resolve("config/ai-knowledge-capability-coverage.json"),
            Instant.parse(System.getProperty("regelsuche.reactorStart")));
        assertTrue(result.passed(), () -> String.join(System.lineSeparator(), result.errors()));
        ComplexityHotspotReportMain.main(new String[] {artifacts.resolve("complexity.json").toString(),
            root.resolve("config/quality/complexity-hotspots.json").toString(),
            root.resolve("regelsuche-quality-aggregate/target/reports/quality").toString()});
    }
}
