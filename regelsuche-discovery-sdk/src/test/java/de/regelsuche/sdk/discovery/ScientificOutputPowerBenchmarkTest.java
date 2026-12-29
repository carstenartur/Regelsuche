package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Choice;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Frozen;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Score;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fit every draw before opening any external test split; count a Synth task only if both splits pass. */
@SuppressWarnings("deprecation") // Explicit compatibility check of the SDK entry points.
class ScientificOutputPowerBenchmarkTest {
    @Test
    @EnabledIfSystemProperty(named = "scientificOutputPowerData", matches = ".+")
    void comparesBothPublicSearchesAcrossPreparedDraws() throws IOException {
        var data = Arrays.stream(System.getProperty("scientificOutputPowerData").split(Pattern.quote(File.pathSeparator)))
                .map(Path::of).toList();
        Path output = Path.of(System.getProperty("scientificEquationOutput", "target/scientific-output-powers"));
        assertEquals((long) data.size(), data.stream().map(Path::getFileName).distinct().count(),
                "Each draw needs its own directory name in the output");
        Map<Path, List<Frozen>> draws = new LinkedHashMap<>();
        for (Path draw : data) {
            draws.put(draw, freeze(draw, output.resolve(draw.getFileName())));
        }
        for (var entry : draws.entrySet()) {
            evaluate(entry.getKey(), entry.getValue(), output.resolve(entry.getKey().getFileName()));
        }
    }

    private static List<Frozen> freeze(Path data, Path output) throws IOException {
        Files.createDirectories(output);
        List<Frozen> frozen = new ArrayList<>();
        try (var writer = Files.newBufferedWriter(output.resolve("models.tsv"))) {
            line(writer, "task", "ordinary_family", "powers_family", "ordinary_expression", "powers_expression",
                    "ordinary_score", "powers_score");
            for (var task : ScientificEquationBenchmark.tasks(data)) {
                var train = ScientificEquationBenchmark.training(data, task);
                var ordinary = RegelsucheDiscovery.discoverEquations(train.x(), train.y()).best();
                var powers = RegelsucheDiscovery.discoverEquationsWithOutputPowers(train.x(), train.y()).best();
                var before = ordinary.orElseThrow();
                var after = powers.orElseThrow();
                line(writer, task.id(), before.model().family(), after.model().family(), before.model().expression(),
                        after.model().expression(), before.selectionScore(), after.selectionScore());
                frozen.add(new Frozen(task, List.of(new Choice("ordinary", ordinary), new Choice("powers", powers))));
            }
        }
        return frozen;
    }

    private static void evaluate(Path data, List<Frozen> frozen, Path output) throws IOException {
        Map<String, Counts> metrics = new LinkedHashMap<>();
        for (String metric : List.of("Primary", "Transform ID", "Synth both", "Synth ID", "Synth OOD")) {
            metrics.put(metric, new Counts());
        }
        try (var cases = Files.newBufferedWriter(output.resolve("cases.tsv"))) {
            line(cases, "task", "powers_family", "switched", "ordinary_pass", "powers_pass", "ordinary_id",
                    "powers_id", "ordinary_id_max_rel", "powers_id_max_rel", "ordinary_ood", "powers_ood",
                    "ordinary_ood_max_rel", "powers_ood_max_rel");
            for (var fit : frozen) {
                var id = ScientificEquationBenchmark.scores(data, fit, "id", null);
                var ood = fit.task().ood() ? ScientificEquationBenchmark.scores(data, fit, "ood", null) : List.<Score>of();
                var ordinary = fit.choices().getFirst().hypothesis().orElseThrow().model();
                var powers = fit.choices().getLast().hypothesis().orElseThrow().model();
                boolean changed = !ordinary.expression().equals(powers.expression());
                boolean before = id.getFirst().pass() && (ood.isEmpty() || ood.getFirst().pass());
                boolean after = id.getLast().pass() && (ood.isEmpty() || ood.getLast().pass());
                metrics.get("Primary").add(before, after, changed);
                metrics.get(ood.isEmpty() ? "Transform ID" : "Synth both").add(before, after, changed);
                if (!ood.isEmpty()) {
                    metrics.get("Synth ID").add(id.getFirst().pass(), id.getLast().pass(), changed);
                    metrics.get("Synth OOD").add(ood.getFirst().pass(), ood.getLast().pass(), changed);
                }
                List<Object> row = new ArrayList<>(List.of(fit.task().id(), powers.family(),
                        bit(changed), bit(before), bit(after)));
                row.addAll(splitColumns(id));
                row.addAll(splitColumns(ood));
                line(cases, row.toArray());
            }
        }
        try (var summary = Files.newBufferedWriter(output.resolve("summary.tsv"))) {
            line(summary, "metric", "n", "switch", "base", "new", "gain", "loss");
            for (var entry : metrics.entrySet()) {
                var count = entry.getValue();
                line(summary, entry.getKey(), count.tasks, count.switched, count.before, count.after,
                        count.gained, count.lost);
            }
        }
        assertEquals(240, metrics.get("Primary").tasks);
        assertEquals(111, metrics.get("Transform ID").tasks);
        assertEquals(129, metrics.get("Synth both").tasks);
    }

    private static List<Object> splitColumns(List<Score> split) {
        if (split.isEmpty()) return List.of("", "", "", "");
        var ordinary = split.getFirst();
        var powers = split.getLast();
        return List.of(bit(ordinary.pass()), bit(powers.pass()), ordinary.worst(), powers.worst());
    }

    private static int bit(boolean value) {
        return value ? 1 : 0;
    }

    private static final class Counts {
        int tasks, switched, before, after, gained, lost;

        void add(boolean oldPass, boolean newPass, boolean newExpression) {
            tasks++;
            switched += bit(newExpression);
            before += bit(oldPass);
            after += bit(newPass);
            gained += bit(!oldPass && newPass);
            lost += bit(oldPass && !newPass);
        }
    }
}
