package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class ScientificEquationBenchmarkTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificEquationData", matches = ".+")
    void evaluatesEveryPreparedTaskOncePerVariantAndSplit() throws Exception {
        Path data = Path.of(System.getProperty("scientificEquationData"));
        Path output = Path.of(System.getProperty("scientificEquationOutput", "target/scientific-equation-benchmark"));
        ScientificEquationBenchmark.run(data, output);
        var variants = List.of("sparse_unrestricted", "without_linked_additive", "without_linked_rational", "full", "parsimonious", "interior_only", "previous", "previous_plus_elementary",
                "previous_plus_additive", "previous_plus_rational", "fixed_grammar", "scalar", "scalar_power");
        var expectedModels = new HashSet<String>();
        var expectedScores = new HashSet<String>();
        for (String row : Files.readAllLines(data.resolve("manifest.tsv")).stream().skip(1).toList()) {
            String[] cells = row.split("\t");
            for (String variant : variants) {
                String key = cells[0] + "\t" + variant;
                expectedModels.add(key);
                expectedScores.add(key + "\tID");
                if (cells[2].equals("1")) expectedScores.add(key + "\tOOD");
            }
        }
        for (String row : Files.readAllLines(output.resolve("models.tsv")).stream().skip(1).toList()) {
            String[] cells = row.split("\t");
            assertTrue(expectedModels.remove(cells[0] + "\t" + cells[2]), row);
        }
        for (String row : Files.readAllLines(output.resolve("scores.tsv")).stream().skip(1).toList()) {
            String[] cells = row.split("\t");
            assertTrue(expectedScores.remove(cells[0] + "\t" + cells[2] + "\t" + cells[3]), row);
        }
        assertTrue(expectedModels.isEmpty(), expectedModels::toString);
        assertTrue(expectedScores.isEmpty(), expectedScores::toString);
    }
}
