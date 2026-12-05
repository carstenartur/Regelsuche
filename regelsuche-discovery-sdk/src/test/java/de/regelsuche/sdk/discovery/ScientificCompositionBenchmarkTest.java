package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Choice;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Frozen;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Score;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Factorial comparison on numeric inputs. All draws are fitted before reading any external targets. */
class ScientificCompositionBenchmarkTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificCompositionData", matches = ".+")
    void evaluatesSearchAndSelectionSeparately() throws IOException {
        List<Path> draws = Arrays.stream(System.getProperty("scientificCompositionData")
                .split(Pattern.quote(File.pathSeparator))).map(Path::of).toList();
        assertEquals((long) draws.size(), draws.stream().map(Path::getFileName).distinct().count());
        Path output = Path.of(System.getProperty("scientificEquationOutput", "target/scientific-composition"));
        Map<Path, List<Frozen>> frozen = new LinkedHashMap<>();
        for (Path data : draws) {
            Path directory = output.resolve(data.getFileName());
            Files.createDirectories(directory);
            frozen.put(data, fit(data, directory));
        }
        for (var draw : frozen.entrySet()) {
            evaluate(draw.getKey(), draw.getValue(), output.resolve(draw.getKey().getFileName()));
        }
    }

    private static List<Frozen> fit(Path data, Path directory) throws IOException {
        var frozen = new ArrayList<Frozen>();
        try (var models = Files.newBufferedWriter(directory.resolve("models.tsv"), StandardCharsets.UTF_8);
             var stages = Files.newBufferedWriter(directory.resolve("forward-path.tsv"), StandardCharsets.UTF_8)) {
            line(stages, "task", "terms", "interior_nmse", "edge_nmse", "expression");
            line(models, "task", "subset", "variant", "family", "expression");
            for (var task : ScientificEquationBenchmark.tasks(data)) {
                var training = ScientificEquationBenchmark.training(data, task);
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(training.x(), training.y(),
                        EquationSearchOptions.standard().withSeparableConstraints());
                var beforeConstraints = withCandidates(result, result.ranked().stream()
                        .filter(r -> !isConstrained(r.model().family())).toList());
                var original = previousFamilies(beforeConstraints);
                var forward = RegelsucheDiscovery.discoverEquationsWithOptions(training.x(), training.y(),
                        EquationSearchOptions.standard().withForwardSearch());
                for (var step : forward.forwardPath()) {
                    var fit = step.equation();
                    line(stages, task.id(), step.terms(), fit.interiorNmse(), fit.edgeNmse(), fit.model().expression());
                }
                List<Choice> choices = List.of(new Choice("bisher", original.best()),
                        new Choice("zerlegt", beforeConstraints.best()),
                        new Choice("relativ", original.relativeErrorSelection()),
                        new Choice("kombiniert", beforeConstraints.relativeErrorSelection()),
                        new Choice("gebunden", result.best()),
                        new Choice("gebunden_relativ", result.relativeErrorSelection()),
                        new Choice("gebunden_sparsam", result.parsimonious()),
                        new Choice("forward", forward.best()), new Choice("forward_relativ", forward.relativeErrorSelection()),
                        new Choice("forward_sparsam", forward.parsimonious()),
                        new Choice("forward_allein", forward.ranked().stream()
                                .filter(r -> r.model().family().equals("forward_additive")).findFirst()));
                for (var choice : choices) {
                    var model = choice.hypothesis().map(RankedEquation::model);
                    line(models, task.id(), task.subset(), choice.variant(),
                            model.map(m -> m.family()).orElse(""), model.map(m -> m.expression()).orElse(""));
                }
                frozen.add(new Frozen(task, choices));
            }
        }
        return frozen;
    }

    static EquationSearchResult previousFamilies(EquationSearchResult result) {
        List<RankedEquation> previous = result.ranked().stream()
                .filter(r -> !isSeparable(r.model().family())).toList();
        return withCandidates(result, previous);
    }

    private static EquationSearchResult withCandidates(EquationSearchResult result, List<RankedEquation> previous) {
        // Apply both selectors to the same fitted legacy candidates in their original order.
        return new EquationSearchResult(result.featureCount(), result.fitRows(),
                result.interiorValidationRows(), result.edgeValidationRows(), previous,
                Optional.empty(), Optional.empty());
    }

    private static boolean isSeparable(String family) {
        return family.equals("separable_additive") || family.equals("separable_product") || isConstrained(family);
    }

    private static boolean isConstrained(String family) {
        return family.equals("constrained_separable_additive") || family.equals("constrained_separable_product");
    }

    private static void evaluate(Path data, List<Frozen> frozen, Path directory) throws IOException {
        try (var scores = Files.newBufferedWriter(directory.resolve("scores.tsv"), StandardCharsets.UTF_8)) {
            line(scores, "task", "subset", "variant", "split", "pass10", "worst_relative");
            for (var fit : frozen) {
                for (String split : fit.task().ood() ? List.of("id", "ood") : List.of("id")) {
                    for (Score score : ScientificEquationBenchmark.scores(data, fit, split, null)) {
                        line(scores, fit.task().id(), fit.task().subset(), score.variant(),
                                split.equals("id") ? "ID" : "OOD", score.pass() ? 1 : 0, score.worst());
                    }
                }
            }
        }
    }
}
