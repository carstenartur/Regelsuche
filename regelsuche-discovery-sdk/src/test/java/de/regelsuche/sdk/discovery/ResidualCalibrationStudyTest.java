package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.scientific.ActiveEquationExperiments;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.ResidualCalibration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed paired protocol in docs/research/measurement-residual-calibration-20261214/protocol.md. */
@EnabledIfSystemProperty(named = "residualCalibrationOutput", matches = ".+")
class ResidualCalibrationStudyTest {
    private record Row(String id, String role, double[] x, double y, int cost) {}
    private record Data(String name, long seed, List<Row> rows) {
        List<Row> role(String role) { return rows.stream().filter(r -> r.role().equals(role)).toList(); }
    }

    @Test
    void pairedCalibrationPilotKeepsEveryCaseAndIndependentEvaluation() throws IOException {
        var output = Path.of(System.getProperty("residualCalibrationOutput"));
        Files.createDirectories(output);
        var cases = new ArrayList<Data>();
        for (String scenario : List.of("exact", "misspecified", "insufficient")) {
            for (int seed : new int[]{31, 47}) cases.add(synthetic(scenario, seed));
        }
        cases.add(pendulum(Path.of(System.getProperty("residualCalibrationSource"))));
        var datasets = new ArrayList<String>();
        datasets.add("case\tseed\trole\tid\tinputs\ttarget\tcost");
        for (var data : cases) for (var row : data.rows()) datasets.add(data.name() + "\t" + data.seed()
                + "\t" + row.role() + "\t" + row.id() + "\t" + coordinates(row.x()) + "\t" + row.y() + "\t" + row.cost());
        Files.write(output.resolve("datasets.tsv"), datasets);
        var rounds = new ArrayList<String>();
        rounds.add("case\tseed\tarm\tround\tmenu_index\trow_id\tcost\trepeat_sd\tforecast\tcandidates\tworst_remaining\tcompatible\tobserved");
        var forecasts = new ArrayList<String>();
        forecasts.add("case\tseed\tarm\tround\tcandidate_rank\tprediction\tabsolute_radius\tcompatible\tfamily\texpression");
        var evaluation = new ArrayList<String>();
        evaluation.add("case\tseed\tarm\trow_id\ttarget\tprediction\tabsolute_error\tfamily\texpression");
        var summary = new ArrayList<String>();
        summary.add("case\tseed\tarm\tinitial_rows\tcalibration_rows\tmenu_rows\tbudget\tspent\trounds\tabstentions\tno_compatible\texternal_rows\texternal_nonfinite\tmae\tmax_abs");
        try {
            for (var data : cases) for (boolean calibrated : new boolean[]{false, true}) {
                run(data, calibrated, rounds, forecasts, evaluation, summary);
            }
            assertEquals(15, summary.size(), "all seven cases and both arms must be reported");
            assertEquals(29, rounds.size(), "two purchases per arm, no hidden extra observations");
        } finally {
            Files.write(output.resolve("rounds.tsv"), rounds);
            Files.write(output.resolve("forecasts.tsv"), forecasts);
            Files.write(output.resolve("evaluation.tsv"), evaluation);
            Files.write(output.resolve("summary.tsv"), summary);
        }
    }

    private static void run(Data data, boolean calibrated, List<String> rounds, List<String> forecasts,
                            List<String> evaluation, List<String> summary) {
        String arm = calibrated ? "calibrated" : "legacy";
        String prefix = data.name() + "\t" + data.seed() + "\t" + arm;
        var training = data.role("training");
        var heldOut = data.role("calibration");
        var menuRows = data.role("menu");
        var menu = menuRows.stream().map(r -> new ActiveEquationExperiments.Offer(r.x(), r.cost(), .01)).toList();
        var options = new ActiveEquationExperiments.Options(EquationSearchConfiguration.standard(), .05, 8, 2,
                ActiveEquationExperiments.Policy.DISAGREEMENT_PER_COST, data.seed());
        if (calibrated) options = options.withResidualCalibration(new ResidualCalibration(inputs(heldOut), targets(heldOut)));
        var calls = new AtomicInteger();
        var result = RegelsucheDiscovery.runEquationExperiment(inputs(training), targets(training), menu, 2, options, offer -> {
            int index = menu.indexOf(offer);
            assertTrue(index >= 0, "only offered rows can be purchased");
            calls.incrementAndGet();
            return menuRows.get(index).y();
        });
        assertEquals(2, calls.get());
        assertEquals(2, result.spent());
        assertEquals(training.size() + 2, result.equations().fitRows() + result.equations().interiorValidationRows()
                + result.equations().edgeValidationRows());
        assertEquals(3, result.searchHistory().size());
        int abstentions = 0, noCompatible = 0;
        for (int i = 0; i < result.rounds().size(); i++) {
            var round = result.rounds().get(i);
            int count = 0, worst = 0, compatible = -1;
            if (round.forecast().isEmpty()) abstentions++;
            else {
                var forecast = round.forecast().orElseThrow();
                var survivors = forecast.compatibleWith(round.observed());
                count = forecast.predictions().size();
                worst = forecast.worstCaseRemaining();
                compatible = survivors.size();
                if (compatible == 0) noCompatible++;
                for (int rank = 0; rank < forecast.predictions().size(); rank++) {
                    var prediction = forecast.predictions().get(rank);
                    forecasts.add(prefix + "\t" + i + "\t" + rank + "\t" + prediction.value() + "\t"
                            + prediction.absoluteError() + "\t" + survivors.contains(prediction.equation()) + "\t"
                            + clean(prediction.equation().model().family()) + "\t" + clean(prediction.equation().model().expression()));
                }
            }
            rounds.add(prefix + "\t" + i + "\t" + round.menuIndex() + "\t" + menuRows.get(round.menuIndex()).id()
                    + "\t" + round.cost() + "\t" + round.repeatNoise() + "\t" + round.forecast().isPresent()
                    + "\t" + count + "\t" + worst + "\t" + compatible + "\t" + round.observed());
        }
        var model = result.equations().ranked().getFirst().model();
        double sum = 0, maximum = 0;
        int nonfinite = 0;
        for (var row : data.role("evaluation")) {
            double prediction = model.predict(row.x());
            double error = Double.isFinite(prediction) ? Math.abs(prediction - row.y()) : Double.POSITIVE_INFINITY;
            if (!Double.isFinite(prediction)) nonfinite++;
            sum += error;
            maximum = Math.max(maximum, error);
            evaluation.add(prefix + "\t" + row.id() + "\t" + row.y() + "\t" + prediction + "\t" + error
                    + "\t" + clean(model.family()) + "\t" + clean(model.expression()));
        }
        int external = data.role("evaluation").size();
        summary.add(prefix + "\t" + training.size() + "\t" + heldOut.size() + "\t" + menuRows.size()
                + "\t2\t" + result.spent() + "\t" + result.rounds().size() + "\t" + abstentions + "\t" + noCompatible
                + "\t" + external + "\t" + nonfinite + "\t" + sum / external + "\t" + maximum);
    }

    private static Data synthetic(String scenario, int seed) {
        var random = new SplittableRandom(seed);
        var rows = new ArrayList<Row>();
        for (int i = 0; i < 40; i++) {
            double v = random.nextDouble(-2, 2);
            double[] x = {v, v};
            rows.add(new Row("training-" + i, "training", x, truth(scenario, x) + noise(i, seed), 0));
        }
        double[] calibration = {-1.25, -.75, .75, 1.25};
        for (int i = 0; i < calibration.length; i++) {
            double v = calibration[i];
            double[] x = {v, scenario.equals("insufficient") ? v : -v};
            rows.add(new Row("calibration-" + i, "calibration", x, truth(scenario, x) + noise(100 + i, seed), 0));
        }
        var menu = new ArrayList<double[]>();
        for (int i = 0; i < 6; i++) { double v = -1.5 + .5 * i; menu.add(new double[]{v, v}); }
        menu.add(new double[]{2, -2});
        menu.add(new double[]{-2, 2});
        menu.add(new double[]{4, -4});
        for (int i = 0; i < menu.size(); i++) {
            var x = menu.get(i);
            rows.add(new Row("menu-" + i, "menu", x, truth(scenario, x) + noise(200 + i, seed), i == 8 ? 9 : 1));
        }
        double[][] evaluation = {{-.9, 1.1}, {1.1, -.9}, {2.5, -2}, {-2, 2.5}};
        for (int i = 0; i < evaluation.length; i++) {
            var x = evaluation[i];
            rows.add(new Row("evaluation-" + i, "evaluation", x, truth(scenario, x), 0));
        }
        return new Data(scenario, seed, List.copyOf(rows));
    }

    private static Data pendulum(Path source) throws IOException {
        var rows = new ArrayList<Row>();
        for (String line : Files.readAllLines(source).subList(1, 46)) {
            var fields = line.split("\t");
            int series = Integer.parseInt(fields[1]);
            int withinLength = series % 9;
            String role = withinLength < 4 ? "training" : withinLength < 6 ? "calibration"
                    : withinLength == 6 ? "menu" : "evaluation";
            rows.add(new Row("series-" + series, role, new double[]{Double.parseDouble(fields[0])},
                    Double.parseDouble(fields[2]), role.equals("menu") ? 1 : 0));
        }
        var data = new Data("pendulum-replay", 317, List.copyOf(rows));
        assertEquals(20, data.role("training").size());
        assertEquals(10, data.role("calibration").size());
        assertEquals(5, data.role("menu").size());
        assertEquals(10, data.role("evaluation").size());
        return data;
    }

    private static double truth(String scenario, double[] x) {
        return 1.2 * x[0] + .35 + (!scenario.equals("exact") && x[0] != x[1] ? .4 : 0);
    }
    private static double noise(int index, int seed) { return ((index + seed) & 1) == 0 ? .005 : -.005; }
    private static double[][] inputs(List<Row> rows) { return rows.stream().map(r -> r.x().clone()).toArray(double[][]::new); }
    private static double[] targets(List<Row> rows) { return rows.stream().mapToDouble(Row::y).toArray(); }
    private static String coordinates(double[] x) { return java.util.Arrays.toString(x); }
    private static String clean(String value) { return value.replace('\t', ' ').replace('\n', ' '); }
}
