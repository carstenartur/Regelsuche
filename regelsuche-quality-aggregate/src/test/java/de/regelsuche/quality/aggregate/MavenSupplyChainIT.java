package de.regelsuche.quality.aggregate;

import de.regelsuche.quality.supplychain.MavenSupplyChainProducer;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** The final reactor module owns the join of all newly resolved Maven graphs. */
class MavenSupplyChainIT {
    @Test
    void createsAndVerifiesTheActualFullReactorInventory() throws Exception {
        Path root = Path.of(System.getProperty("regelsuche.repositoryRoot"));
        Path output = root.resolve("regelsuche-quality-aggregate/target/reports/quality/supply-chain");
        String supplied = System.getProperty("regelsuche.osvScannerBinary");
        MavenSupplyChainProducer.verify(root, Instant.parse(System.getProperty("regelsuche.reactorStart")),
            output, supplied == null ? null : Path.of(supplied));
    }
}
