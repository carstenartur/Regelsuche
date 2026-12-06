package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.BenchmarkValidationRows;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Freeze the predictions for all Transform tasks before evaluating any external point. */
class ScientificSharedSelectionTest {
    private static final Comparator<RankedEquation> SHARED = Comparator
            .comparingDouble(ScientificSharedSelectionTest::score)
            .thenComparingInt(r -> compact(r).length()).thenComparing(ScientificSharedSelectionTest::compact);

    private static double score(RankedEquation row) {
        return Math.max(32 * Math.ulp(1.0), Math.max(row.interiorRelativeTailError(), row.edgeRelativeTailError()));
    }

    private static String compact(RankedEquation row) {
        return row.model().expression().replaceAll("\\s+", "");
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificSharedData", matches = ".+")
    void compareSelectedModels() throws IOException {
        Path data = Path.of(System.getProperty("scientificSharedData"));
        Path output = Path.of(System.getProperty("scientificSharedOutput", "target/scientific-shared"));
        Files.createDirectories(output);
        var options = ScientificPairedComparisonTest.profile(System.getProperty("scientificSharedProfile", "modulated"));
        var frozen = new ArrayList<ScientificEquationBenchmark.Frozen>();
        try (var models = Files.newBufferedWriter(output.resolve("models.tsv"));
             var folds = Files.newBufferedWriter(output.resolve("folds.tsv"));
             var laws = Files.newBufferedWriter(output.resolve("laws.tsv"));
             var regular = Files.newBufferedWriter(output.resolve("regular.tsv"))) {
            line(models, "task", "expression", "fit_seconds", "candidates");
            line(laws, "task", "expression", "fit_seconds");
            line(regular, "task", "expression", "fit_seconds");
            line(folds, "task", "fit_rows", "interior_rows", "edge_rows");
            for (var task : ScientificEquationBenchmark.tasks(data)) {
                if (!task.subset().equals("lsr_transform")) continue;
                var train = ScientificEquationBenchmark.training(data, task);
                long start = System.nanoTime();
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
                var shared = result.ranked().stream().filter(r -> Double.isFinite(score(r))).min(SHARED);
                var pair = result.comparePredictionAndLaw(new double[0][], 0);
                double seconds = (System.nanoTime() - start) / 1e9;
                var choices = List.of(new ScientificEquationBenchmark.Choice("shared", shared),
                        new ScientificEquationBenchmark.Choice("regular", pair.prediction()),
                        new ScientificEquationBenchmark.Choice("law", pair.law()));
                frozen.add(new ScientificEquationBenchmark.Frozen(task, choices));
                line(models, task.id(), shared.orElseThrow().model().expression(), seconds, result.ranked().size());
                line(laws, task.id(), pair.law().orElseThrow().model().expression(), seconds);
                line(regular, task.id(), pair.prediction().orElseThrow().model().expression(), seconds);
                int[][] groups = BenchmarkValidationRows.split(train.x());
                assertEquals(groups[0].length, result.fitRows());
                assertEquals(groups[1].length, result.interiorValidationRows());
                assertEquals(groups[2].length, result.edgeValidationRows());
                line(folds, task.id(), indices(groups[0]), indices(groups[1]), indices(groups[2]));
            }
        }
        assertEquals(111, frozen.size());
        try (var scores = Files.newBufferedWriter(output.resolve("scores.tsv"))) {
            line(scores, "task", "choice", "id_pass");
            for (var entry : frozen) {
                for (var row : ScientificEquationBenchmark.scores(data, entry, "id", null))
                    line(scores, entry.task().id(), row.variant(), row.pass() ? 1 : 0);
            }
        }
    }

    private static String indices(int[] rows) {
        return Arrays.stream(rows).mapToObj(Integer::toString).collect(Collectors.joining(","));
    }
}
