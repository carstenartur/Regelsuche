package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.BlockValidation;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Choice;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Frozen;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Matrix;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Same scientific candidates and training budget, with or without two prospective validation intervals. */
class ScientificBlockedBenchmarkTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificBlockedData", matches = ".+")
    void freezesChemistryChoicesBeforeReadingExternalData() throws IOException {
        var data = Path.of(System.getProperty("scientificBlockedData"));
        var out = Path.of(System.getProperty("scientificBlockedOutput", "target/scientific-blocks"));
        Files.createDirectories(out);
        // Fixed portfolio of the published coupled-equation study, independent of future broadSearch additions.
        var options = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions()
                .withDynamicSignalDiagnostics().withCoupledTerms().withImplicitPowerRelations()
                .withFactoredResponses().withSimpleExponentHypotheses();
        var plans = new ArrayList<Frozen>();
        try (var models = Files.newBufferedWriter(out.resolve("models.tsv"), StandardCharsets.UTF_8);
             var measurements = Files.newBufferedWriter(out.resolve("measurements.tsv"), StandardCharsets.UTF_8)) {
            line(measurements, "task", "selector", "proposed", "candidates", "remaining", "point_index", "absolute_bound");
            line(models, "task", "selector", "expression");
            for (var task : ScientificEquationBenchmark.tasks(data)) {
                if (!task.subset().equals("lsr_synth_chem_react")) continue;
                Matrix train = ScientificEquationBenchmark.training(data, task);
                double[] times = Arrays.stream(train.x()).mapToDouble(row -> row[0]).sorted().toArray();
                double firstBoundary = times[3 * times.length / 4];
                double secondBoundary = times[7 * times.length / 8];
                int[] earlier = IntStream.range(0, times.length).filter(i -> train.x()[i][0] < firstBoundary).toArray();
                int[] later = IntStream.range(0, times.length).filter(i -> train.x()[i][0] >= firstBoundary).toArray();
                Matrix prefix = rows(train, earlier);
                Matrix future = rows(train, later);
                long[] blocks = Arrays.stream(future.x()).mapToLong(row -> row[0] < secondBoundary ? 1 : 2).toArray();
                var full = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
                var fit = RegelsucheDiscovery.discoverEquationsWithOptions(prefix.x(), prefix.y(), options);
                // The file preparation randomized row order. Its first later row is a uniform control.
                // Bound in target units fixed from prefix responses, at 0.00001 of their largest magnitude.
                double bound = 1e-5 * Arrays.stream(prefix.y()).map(Math::abs).max().orElseThrow();
                var target = acquire(fit, future, bound, false);
                var control = acquire(fit, future, bound, true);
                for (var step : List.of(target, control)) {
                    line(measurements, task.id(), step.choice().variant(), step.index() < 0 ? 0 : 1,
                            step.candidates(), step.remaining(), step.index(), bound);
                }
                var blocked = fit.validateOnBlocks(future.x(), future.y(), blocks);
                var choices = List.of(new Choice("all_relative", full.relativeErrorSelection()),
                        new Choice("prefix_relative", fit.relativeErrorSelection()),
                        new Choice("prefix_best", fit.best()), target.choice(), control.choice(),
                        new Choice("prefix_blocked", blocked.stream().findFirst().map(BlockValidation::equation)),
                        new Choice("prefix_combined", BlockValidation.selectIncludingDiscovery(blocked).map(BlockValidation::equation)));
                plans.add(new Frozen(task, choices));
                for (var choice : choices) {
                    line(models, task.id(), choice.variant(), choice.hypothesis().map(r -> r.model().expression()).orElse(""));
                }
            }
        }
        assertEquals(36, plans.size());
        try (var results = Files.newBufferedWriter(out.resolve("scores.tsv"), StandardCharsets.UTF_8)) {
            line(results, "task", "selector", "split", "pass", "max_relative_error");
            for (var frozen : plans) {
                for (var partition : List.of("id", "ood")) {
                    for (var score : ScientificEquationBenchmark.scores(data, frozen, partition, null)) {
                        line(results, frozen.task().id(), score.variant(), partition, score.pass() ? 1 : 0, score.worst());
                    }
                }
            }
        }
    }

    private record Acquisition(Choice choice, int candidates, int remaining, int index) {}

    private static Acquisition acquire(EquationSearchResult fit, Matrix menu, double bound, boolean control) {
        double[][] feasible = control ? new double[][]{menu.x()[0]} : menu.x();
        String arm = control ? "prefix_one_control" : "prefix_one_targeted";
        var design = fit.designMeasurement(feasible, bound, 0.05, 16);
        if (design.isEmpty()) return new Acquisition(new Choice(arm, fit.best()), 0, 0, -1);
        var point = design.orElseThrow();
        var survivors = point.compatibleWith(menu.y()[point.candidateIndex()]);
        Optional<RankedEquation> selected = survivors.stream().findFirst().or(fit::best);
        return new Acquisition(new Choice(arm, selected), point.predictions().size(), survivors.size(), point.candidateIndex());
    }

    private static Matrix rows(Matrix data, int[] indexes) {
        return new Matrix(Arrays.stream(indexes).mapToObj(i -> data.x()[i]).toArray(double[][]::new),
                Arrays.stream(indexes).mapToDouble(i -> data.y()[i]).toArray());
    }
}
