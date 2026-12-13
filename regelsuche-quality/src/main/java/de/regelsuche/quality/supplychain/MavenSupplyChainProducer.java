package de.regelsuche.quality.supplychain;

import static de.regelsuche.quality.supplychain.SupplyChainJson.require;

import java.nio.file.Path;
import java.time.Instant;

/** The same complete, freshly resolved Maven inventory and OSV decision for both CI entry points. */
public final class MavenSupplyChainProducer {
    private static final Path POLICY = Path.of("config/quality/supply-chain-maven-vulnerability-policy.json");

    private MavenSupplyChainProducer() {}

    /** Retains the actual scanner outcome and fails unless that invocation decides PASS. */
    public static void verify(Path root, Instant graphStartedAt, Path output, Path scannerBinary) throws Exception {
        MavenDependencyInventory.generate(root, "full", graphStartedAt, output);
        var evidence = VulnerabilityGate.runLatest(root, output, output.resolve("vulnerability"),
            scannerBinary, POLICY);
        require("PASS".equals(evidence.path("decision").asText()),
            "current Maven vulnerability decision: " + evidence.path("decision") + " "
                + evidence.path("errors") + " " + evidence.path("findings"));
    }
}
