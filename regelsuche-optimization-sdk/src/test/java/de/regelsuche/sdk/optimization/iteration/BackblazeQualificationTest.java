package de.regelsuche.sdk.optimization.iteration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class BackblazeQualificationTest {
    @Test
    void replayHostedResultsOrQualifyCompleteEncodersInFreshJvms() throws Exception {
        Path root = Path.of("").toAbsolutePath().getParent();
        Path study = root.resolve("research/benchmarks/backblaze-packed-parity");
        String runner = study.resolve("RunQualification.java").toString();
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String checkout = System.getProperty("backblaze.checkout");
        if (checkout != null) {
            Path output = Path.of(System.getProperty("backblaze.resultDir", "target/backblaze-qualification")).toAbsolutePath();
            var process = new ProcessBuilder(java, "-XX:-UsePerfData", runner, root.toString(), checkout,
                    output.toString()).inheritIO().start();
            assertEquals(0, process.waitFor(), "native qualification failed; see fork output");
            return;
        }
        for (String evidence : List.of("hosted-arm64.csv", "hosted-x86.csv")) {
            Path csv = study.resolve("results").resolve(evidence);
            var process = new ProcessBuilder(java, "-XX:-UsePerfData", runner, csv.toString())
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            String summary = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertEquals(0, process.waitFor(), () -> "invalid qualification evidence in " + csv);
            List<String> geometries = summary.lines().skip(1).toList();
            assertEquals(3, geometries.size(), summary);
            assertTrue(geometries.stream().allMatch(row -> row.endsWith("\ttrue")), summary);
        }
    }
}
