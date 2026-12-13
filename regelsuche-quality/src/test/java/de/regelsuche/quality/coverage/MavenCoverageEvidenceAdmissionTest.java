package de.regelsuche.quality.coverage;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.parallel.ResourceLock;

class MavenCoverageEvidenceAdmissionTest {
    @Test
    @ResourceLock("system-properties")
    void missingOrBlankEvidenceLocationFailsInsteadOfDisablingTheGate() throws Exception {
        String key = "regelsuche.coverage.mavenEvidenceRoot";
        String original = System.getProperty(key);
        assertNull(MavenCoverageEvidenceIT.class.getDeclaredMethod("verifyRetainedMavenCoverage")
            .getAnnotation(EnabledIfSystemProperty.class), "The mandatory gate must never be conditionally disabled");
        try {
            System.clearProperty(key);
            assertMissingLocation();
            System.setProperty(key, "   ");
            assertMissingLocation();
        } finally {
            if (original == null) System.clearProperty(key);
            else System.setProperty(key, original);
        }
    }

    private static void assertMissingLocation() {
        var failure = assertThrows(AssertionError.class,
            () -> new MavenCoverageEvidenceIT().verifyRetainedMavenCoverage());
        assertTrue(failure.getMessage().contains("Missing required regelsuche.coverage.mavenEvidenceRoot"));
    }
}
