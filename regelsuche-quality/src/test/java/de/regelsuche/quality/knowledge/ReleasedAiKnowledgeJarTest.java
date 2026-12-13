package de.regelsuche.quality.knowledge;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReleasedAiKnowledgeJarTest {
    @TempDir Path repository;

    @Test void reusesVerifiedContentOfflineAndRejectsChangedCachedBytes() throws Exception {
        Path fixture = Files.writeString(repository.resolve("fixture.jar"), "controlled cache input");
        String hash = ReleasedAiKnowledgeJar.sha256(fixture);
        var release = new ObjectMapper().createObjectNode().put("version", "9.8.7")
            .put("sha256", hash).put("bytes", Files.size(fixture));
        Path cached = repository.resolve("regelsuche-tools/ai-knowledge-extractor/9.8.7/" + hash + "/core-9.8.7.jar");
        Files.createDirectories(cached.getParent());
        Files.copy(fixture, cached);
        assertEquals(cached, ReleasedAiKnowledgeJar.obtain(release, repository, true));
        Files.writeString(cached, "changed cached artifact");
        assertThrows(IllegalArgumentException.class, () -> ReleasedAiKnowledgeJar.obtain(release, repository, true));
    }

    @Test void missingOfflineContentFailsInsteadOfDisablingTheGate() {
        var release = new ObjectMapper().createObjectNode().put("version", "0.1.10")
            .put("sha256", "0".repeat(64)).put("bytes", 196336);
        var failure = assertThrows(IllegalArgumentException.class,
            () -> ReleasedAiKnowledgeJar.obtain(release, repository, true));
        assertTrue(failure.getMessage().contains("absent from the Maven cache"));
    }
}
