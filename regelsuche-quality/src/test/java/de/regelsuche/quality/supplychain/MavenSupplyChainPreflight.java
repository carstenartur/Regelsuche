package de.regelsuche.quality.supplychain;

import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Explicitly selected after the complete reactor's dependency:tree invocation, before product execution. */
class MavenSupplyChainPreflight {
    @Test
    void verifiesTheFreshFullReactorInventoryAndPinnedAdvisories() throws Exception {
        String startedAt = System.getProperty("regelsuche.preflight.graphStartedAt");
        if (startedAt == null || startedAt.isBlank()) {
            throw new IllegalArgumentException(
                "regelsuche.preflight.graphStartedAt must be captured before the complete Maven dependency graph is generated");
        }
        Instant graphStartedAt = Instant.parse(startedAt);
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        Path output = root.resolve("regelsuche-quality/target/reports/quality/supply-chain-preflight");
        String supplied = System.getProperty("regelsuche.osvScannerBinary");
        MavenSupplyChainProducer.verify(root, graphStartedAt, output,
            supplied == null ? null : Path.of(supplied));
    }
}
