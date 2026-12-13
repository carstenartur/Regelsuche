package de.regelsuche.quality.aggregate;

import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.quality.supplychain.MavenDependencyInventory;
import de.regelsuche.quality.supplychain.VulnerabilityGate;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** The final reactor module owns the join of all newly resolved Maven graphs. */
class MavenSupplyChainIT {
    @Test
    void createsAndVerifiesTheActualFullReactorInventory() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        Path output = root.resolve("regelsuche-quality-aggregate/target/reports/quality/supply-chain");
        MavenDependencyInventory.generate(root, "full",
            Instant.parse(System.getProperty("regelsuche.reactorStart")),
            output);
        String supplied = System.getProperty("regelsuche.osvScannerBinary");
        var evidence = VulnerabilityGate.runLatest(root, output, output.resolve("vulnerability"),
            supplied == null ? null : Path.of(supplied),
            Path.of("config/quality/supply-chain-maven-vulnerability-policy.json"));
        assertEquals("PASS", evidence.path("decision").asText(),
            () -> "current Maven vulnerability decision: " + evidence.path("errors") + " " + evidence.path("findings"));
    }
}
