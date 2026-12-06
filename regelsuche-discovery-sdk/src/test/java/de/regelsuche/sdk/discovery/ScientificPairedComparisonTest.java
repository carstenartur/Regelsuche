package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.BenchmarkValidationRows;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Choice;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Frozen;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Freeze the broad SDK portfolio before exposing any external targets in a paired comparison. */
class ScientificPairedComparisonTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificPairedData", matches = ".+")
    void evaluatesTheChosenModelsAndExportsMatchedTrainingFolds() throws IOException {
        Path data = Path.of(System.getProperty("scientificPairedData"));
        Path output = Path.of(System.getProperty("scientificPairedOutput", "target/paired-scientific"));
        Files.createDirectories(output);
        var options = profile(System.getProperty("scientificPairedProfile", "full"));
        var frozen = new ArrayList<Frozen>();
        try (var models = Files.newBufferedWriter(output.resolve("java.tsv"));
             var folds = Files.newBufferedWriter(output.resolve("folds.tsv"))) {
            line(models, "task", "expression", "fit_seconds", "family", "candidates");
            line(folds, "task", "fit_rows", "interior_rows", "edge_rows");
            for (var task : ScientificEquationBenchmark.tasks(data)) {
                var train = ScientificEquationBenchmark.training(data, task);
                long start = System.nanoTime();
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                        train.x(), train.y(), options);
                double seconds = (System.nanoTime() - start) / 1e9;
                var relative = result.relativeErrorSelection();
                frozen.add(new Frozen(task, List.of(new Choice("relative", relative), new Choice("standard", result.best()))));
                if (task.subset().equals("lsr_transform")) {
                    var model = relative.orElseThrow().model();
                    int[][] groups = BenchmarkValidationRows.split(train.x());
                    assertEquals(groups[0].length, result.fitRows());
                    assertEquals(groups[1].length, result.interiorValidationRows());
                    assertEquals(groups[2].length, result.edgeValidationRows());
                    line(folds, task.id(), indices(groups[0]), indices(groups[1]), indices(groups[2]));
                    line(models, task.id(), model.expression(), seconds, model.family(), result.ranked().size());
                }
            }
        }
        assertEquals(240, frozen.size());
        try (var scores = Files.newBufferedWriter(output.resolve("java-scores.tsv"))) {
            line(scores, "task", "variant", "partition", "rows", "finite", "pass10", "nmse", "max_relative");
            for (var entry : frozen) {
                for (var split : entry.task().ood() ? List.of("id", "ood") : List.of("id")) {
                    for (var score : ScientificEquationBenchmark.scores(data, entry, split, null)) {
                        line(scores, entry.task().id(), score.variant(), split, score.rows(), score.finite(),
                                score.pass() ? 1 : 0, score.nmse(), score.worst());
                    }
                }
            }
        }
        assertTrue(Files.size(output.resolve("java-scores.tsv")) > 0);
    }

    static EquationSearchOptions profile(String name) {
        if (name.equals("full")) return EquationSearchOptions.broadSearch();
        // Freeze the baseline portfolio, so new broad-search options cannot enter the ablation.
        var baseline = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions()
                .withDynamicSignalDiagnostics().withCoupledTerms().withImplicitPowerRelations()
                .withFactoredResponses().withSimpleExponentHypotheses().withJointFrequencies().withConditionFrequencyLaws();
        var compositional = baseline.withSimpleConstants().withNestedArguments().withResidualRefinement();
        return switch (name) {
            case "baseline" -> baseline;
            case "simple" -> baseline.withSimpleConstants();
            case "compositional" -> compositional;
            case "coordinate" -> compositional.withModulatedHarmonics().withComposedCoordinateLaws();
            case "modulated" -> compositional.withModulatedHarmonics();
            default -> throw new IllegalArgumentException("unknown scientificPairedProfile: " + name);
        };
    }

    private static String indices(int[] rows) {
        return Arrays.stream(rows).mapToObj(Integer::toString).collect(Collectors.joining(","));
    }
}
