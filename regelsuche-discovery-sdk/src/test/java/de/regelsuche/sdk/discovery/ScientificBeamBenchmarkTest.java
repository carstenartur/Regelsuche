package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Matrix;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Task;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Paired additions to forward search. Every draw and candidate is frozen before external scoring. */
class ScientificBeamBenchmarkTest {
    private record Trial(int width, int outer, List<EquationModel> models, int relative, long nanoseconds) {}
    private record Case(Path data, Task task, Trial before, Trial after) {}
    private record Outcome(boolean standard, boolean relative, int firstPassing) {}

    private record Reports(BufferedWriter tasks, BufferedWriter diagnostic, BufferedWriter examples,
                           List<String> exampleTasks) {}

    @Test
    @EnabledIfSystemProperty(named = "scientificBeamData", matches = ".+")
    void measuresAutomaticSelectionsAndAttainableCoverage() throws IOException {
        var draws = Arrays.stream(System.getProperty("scientificBeamData").split(Pattern.quote(File.pathSeparator)))
                .map(Path::of).toList();
        assertEquals((long) draws.size(), draws.stream().map(Path::getFileName).distinct().count());
        List<Case> frozen = freeze(draws, Boolean.getBoolean("scientificBeamOuter"));
        Path output = Path.of(System.getProperty("scientificBeamOutput", "target/scientific-beam"));
        evaluate(frozen, output);
    }

    private static List<Case> freeze(List<Path> draws, boolean outer) throws IOException {
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, outer ? 3 : 1);
        var after = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3);
        if (outer) after = after.withOuterFunctions();
        var cases = new ArrayList<Case>();
        for (Path draw : draws) {
            for (Task task : ScientificEquationBenchmark.tasks(draw)) {
                Matrix training = ScientificEquationBenchmark.training(draw, task);
                Trial baseline;
                Trial extended;
                // Alternate fit order to distribute warm-up and memory effects.
                if (cases.size() % 2 == 0) {
                    baseline = fit(training, before);
                    extended = fit(training, after);
                } else {
                    extended = fit(training, after);
                    baseline = fit(training, before);
                }
                cases.add(new Case(draw, task, baseline, extended));
            }
        }
        return cases;
    }

    private static void evaluate(List<Case> frozen, Path output) throws IOException {
        Files.createDirectories(output);
        String exampleIds = System.getProperty("scientificBeamExamples", "");
        try (var tasks = Files.newBufferedWriter(output.resolve("tasks.tsv"), StandardCharsets.UTF_8);
             var diagnostic = Boolean.getBoolean("scientificBeamDiagnostics")
                     ? Files.newBufferedWriter(output.resolve("pool-loss.tsv"), StandardCharsets.UTF_8) : null;
             var examples = exampleIds.isEmpty() ? null
                     : Files.newBufferedWriter(output.resolve("examples.tsv"), StandardCharsets.UTF_8)) {
            var reports = new Reports(tasks, diagnostic, examples, Arrays.asList(exampleIds.split(",")));
            writeHeaders(reports);
            for (Case entry : frozen) {
                Matrix id = ScientificEquationBenchmark.matrix(entry.data(), entry.task(), "id");
                Matrix ood = entry.task().ood() ? ScientificEquationBenchmark.matrix(entry.data(), entry.task(), "ood") : null;
                writeTrial(reports, entry, entry.before(), id, ood);
                writeTrial(reports, entry, entry.after(), id, ood);
            }
        }
    }

    private static void writeHeaders(Reports reports) throws IOException {
        line(reports.tasks(), "draw", "task", "subset", "width", "outer", "candidate_count", "fit_ns",
                "standard", "relative", "pool");
        if (reports.diagnostic() != null) ScientificPoolDiagnostics.header(reports.diagnostic());
        if (reports.examples() != null) {
            line(reports.examples(), "draw", "task", "width", "outer", "rank", "ranked_candidates", "is_standard",
                    "is_relative", "family", "max_relative_id", "max_relative_ood", "expression");
        }
    }

    private static void writeTrial(Reports reports, Case entry, Trial trial, Matrix id, Matrix ood) throws IOException {
        Outcome result = score(trial, id, ood);
        if (reports.diagnostic() != null) {
            ScientificPoolDiagnostics.write(reports.diagnostic(), entry.data(), entry.task(), trial.width(), trial.outer(),
                    trial.models(), trial.relative(), id, ood);
        }
        if (reports.examples() != null && reports.exampleTasks().contains(entry.task().id())) {
            examples(reports.examples(), entry, trial, result.firstPassing(), id, ood);
        }
        line(reports.tasks(), entry.data().getFileName(), entry.task().id(), entry.task().subset(), trial.width(),
                trial.outer(), trial.models().size(), trial.nanoseconds(), result.standard() ? 1 : 0,
                result.relative() ? 1 : 0, result.firstPassing() >= 0 ? 1 : 0);
    }

    private static void examples(BufferedWriter output, Case entry, Trial trial,
                                 int firstPassing, Matrix id, Matrix ood) throws IOException {
        int[] ranks = IntStream.of(0, trial.relative(), firstPassing)
                .filter(i -> i >= 0 && i < trial.models().size()).distinct().sorted().toArray();
        for (int i : ranks) {
            EquationModel model = trial.models().get(i);
            line(output, entry.data().getFileName(), entry.task().id(), trial.width(), trial.outer(), i + 1, trial.models().size(),
                    i == 0 ? 1 : 0, i == trial.relative() ? 1 : 0, model.family(),
                    ScientificPoolDiagnostics.worst(model, id, Double.POSITIVE_INFINITY),
                    ood == null ? "NA" : ScientificPoolDiagnostics.worst(model, ood, Double.POSITIVE_INFINITY),
                    model.expression());
        }
    }

    private static Trial fit(Matrix training, EquationSearchOptions options) {
        long start = System.nanoTime();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(training.x(), training.y(), options);
        long elapsed = System.nanoTime() - start;
        int relative = result.relativeErrorSelection().map(result.ranked()::indexOf).orElse(-1);
        return new Trial(options.forwardSearch().orElseThrow().beamWidth(), options.outerFunctions() ? 1 : 0,
                result.ranked().stream().map(RankedEquation::model).toList(), relative, elapsed);
    }

    private static Outcome score(Trial trial, Matrix id, Matrix ood) {
        boolean standard = false;
        boolean relative = false;
        int firstPassing = -1;
        for (int index = 0; index < trial.models().size(); index++) {
            if (firstPassing >= 0 && index != trial.relative()) continue;
            EquationModel model = trial.models().get(index);
            boolean solved = passes(model, id) && (ood == null || passes(model, ood));
            if (index == 0) standard = solved;
            if (index == trial.relative()) relative = solved;
            if (solved && firstPassing < 0) firstPassing = index;
        }
        return new Outcome(standard, relative, firstPassing);
    }

    private static boolean passes(EquationModel model, Matrix data) {
        for (int i = 0; i < data.y().length; i++) {
            if (!ScientificEquationBenchmark.withinTenPercent(data.y()[i], model.predict(data.x()[i]))) return false;
        }
        return true;
    }
}
