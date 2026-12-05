package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class ScientificEquationBenchmarkTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificEquationData", matches = ".+")
    void evaluatesEveryPreparedTaskOncePerVariantAndSplit() throws Exception {
        Path data = Path.of(System.getProperty("scientificEquationData"));
        Path output = Path.of(System.getProperty("scientificEquationOutput", "target/scientific-equation-benchmark"));
        ScientificEquationBenchmark.run(data, output);
        try (var models = Files.lines(output.resolve("models.tsv")); var scores = Files.lines(output.resolve("scores.tsv"))) {
            assertEquals(1 + 6 * 240, models.count());
            assertEquals(1 + 6 * (240 + 129), scores.count());
        }
    }
}
