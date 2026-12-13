package de.regelsuche.quality.coverage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.junit.jupiter.api.Test;

/** Re-evaluates and renders the current run's retained Maven reactor measurements. */
class MavenCoverageEvidenceIT {
    @Test
    void verifyRetainedMavenCoverage() throws Exception {
        String evidenceRoot = System.getProperty("regelsuche.coverage.mavenEvidenceRoot");
        assertTrue(evidenceRoot != null && !evidenceRoot.isBlank(),
            "Missing required regelsuche.coverage.mavenEvidenceRoot; retained Maven coverage cannot be skipped");
        Path checkout = Path.of(System.getProperty("regelsuche.repositoryRoot")).toRealPath();
        Path evidence = checkout.resolve(evidenceRoot).toRealPath();
        assertTrue(evidence.startsWith(checkout) && !evidence.equals(checkout),
            "Retained Maven input must be isolated from the collector's own target directory");
        Path sourcePolicy = checkout.resolve("config/quality/coverage-policy.json");
        Path retainedPolicy = evidence.resolve("config/quality/coverage-policy.json");
        if (Files.exists(retainedPolicy)) {
            assertEquals(-1, Files.mismatch(sourcePolicy, retainedPolicy), "Retained policy differs from the checked-out source");
        } else {
            Files.createDirectories(retainedPolicy.getParent());
            Files.copy(sourcePolicy, retainedPolicy);
        }
        assertEquals(0, CoverageRegressionMain.run(new String[]{"--layout", "maven", "--root", evidence.toString()},
            System.out, System.err));
        CoveragePages.publishMaven(evidence, checkout.resolve("public/coverage"));
        Path report = Path.of("regelsuche-quality-aggregate/target/reports/coverage");
        Files.createDirectories(checkout.resolve(report));
        for (String name : new String[]{"coverage-report.json", "coverage-report.md"}) {
            Files.copy(evidence.resolve(report).resolve(name), checkout.resolve(report).resolve(name),
                StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
