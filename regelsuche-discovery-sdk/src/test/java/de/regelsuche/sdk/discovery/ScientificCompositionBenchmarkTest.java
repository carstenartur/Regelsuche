package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
        try (var models = Files.newBufferedWriter(directory.resolve("models.tsv"), StandardCharsets.UTF_8)) {
            line(models, "task", "subset", "variant", "family", "expression");
            for (var task : ScientificEquationBenchmark.tasks(data)) {
                var training = ScientificEquationBenchmark.training(data, task);
                var result = RegelsucheDiscovery.discoverEquations(training.x(), training.y());
                var original = previousFamilies(result);
                List<Choice> choices = List.of(new Choice("bisher", original.best()),
                        new Choice("zerlegt", result.best()),
                        new Choice("relativ", original.relativeErrorSelection()),
                        new Choice("kombiniert", result.relativeErrorSelection()));
                for (var choice : choices) {
                    var model = choice.hypothesis().orElseThrow().model();
                    line(models, task.id(), task.subset(), choice.variant(), model.family(), model.expression());
                }
                frozen.add(new Frozen(task, choices));
            }
        }
        return frozen;
    }

    static EquationSearchResult previousFamilies(EquationSearchResult result) {
        List<RankedEquation> previous = result.ranked().stream()
                .filter(r -> !isSeparable(r.model().family())).toList();
        // Apply both selectors to the same fitted legacy candidates in their original order.
        return new EquationSearchResult(result.featureCount(), result.fitRows(),
                result.interiorValidationRows(), result.edgeValidationRows(), previous,
                Optional.empty(), Optional.empty());
    }

    private static boolean isSeparable(String family) {
        return family.equals("separable_additive") || family.equals("separable_product");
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
