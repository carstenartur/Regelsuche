package de.regelsuche.quality.knowledge;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Read-only replay of a real native extraction; this profile does not replace its producer. */
class AiKnowledgeArtifactsMavenEvidenceIT {
    @Test
    void verifiesTheActualExtractionAgainstTheCheckoutCoverageContract() {
        Path root = KnowledgeFixture.repository();
        String supplied = System.getProperty("regelsuche.aiKnowledge.artifactRoot");
        assertTrue(supplied != null && !supplied.isBlank(),
            "provide -Dregelsuche.aiKnowledge.artifactRoot for the retained native extraction");
        Path artifacts = root.resolve(supplied);
        var result = AiKnowledgeArtifacts.verify(artifacts,
            root.resolve("config/ai-knowledge-capability-coverage.json"));
        assertTrue(result.passed(), () -> String.join(System.lineSeparator(), result.errors()));
    }
}
