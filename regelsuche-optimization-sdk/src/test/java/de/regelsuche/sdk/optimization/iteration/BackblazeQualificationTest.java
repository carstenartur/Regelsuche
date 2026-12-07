package de.regelsuche.sdk.optimization.iteration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class BackblazeQualificationTest {
    @Test
    @EnabledIfSystemProperty(named = "backblaze.checkout", matches = ".+")
    void qualifyCompleteEncodersInFreshJvms() throws Exception {
        Path root = Path.of("").toAbsolutePath().getParent();
        Path study = root.resolve("research/benchmarks/backblaze-packed-parity/RunQualification.java");
        Path output = Path.of(System.getProperty("backblaze.resultDir", "target/backblaze-qualification")).toAbsolutePath();
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var process = new ProcessBuilder(java, "-XX:-UsePerfData", study.toString(), root.toString(),
                System.getProperty("backblaze.checkout"), output.toString()).inheritIO().start();
        assertEquals(0, process.waitFor(), "qualification failed; see fork output");
    }
}
