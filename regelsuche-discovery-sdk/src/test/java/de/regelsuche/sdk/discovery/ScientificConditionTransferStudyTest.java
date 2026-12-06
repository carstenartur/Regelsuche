package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** External comparisons with complete settings withheld before discovery. */
class ScientificConditionTransferStudyTest {
    private record Sample(long series, double[] inputs, double target) {}

    private enum Signal {
        DIFFERENCE, CROSSING_DIFFERENCE, AFFINE, PRODUCT;

        double response(double a, double b, double time) {
            double frequency = switch (this) {
                case DIFFERENCE, CROSSING_DIFFERENCE -> a - b;
                case AFFINE -> 1.2 + 0.8 * a + 0.35 * b;
                case PRODUCT -> 0.7 * a * b;
            };
            double phase = this == CROSSING_DIFFERENCE ? 0 : 0.37;
            return 0.18 + 0.91 * Math.cos(time * frequency + phase);
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "conditionTransferOutput", matches = ".+")
    void scoresNewSettingsInsideAndBeyondTheTrainingTimeWindow() throws IOException {
        try (var out = output("synthetic.tsv")) {
            for (var signal : Signal.values()) {
                for (int seed : new int[] {281, 971, 1237}) {
                    var random = new Random(seed);
                    var training = new ArrayList<Sample>();
                    for (int group = 0; group < 14; group++) {
                        double a = 4 + 2.5 * random.nextDouble();
                        double b = signal == Signal.CROSSING_DIFFERENCE && group % 2 == 0
                                ? a + 2 + random.nextDouble() : 0.8 + random.nextDouble();
                        for (int row = 0; row < 72; row++) {
                            double t = (row + 0.6 * random.nextDouble()) / 6;
                            training.add(new Sample(group, new double[] {a, t, b},
                                    signal.response(a, b, t) + 0.01 * random.nextGaussian()));
                        }
                    }
                    var interior = new ArrayList<Sample>();
                    var future = new ArrayList<Sample>();
                    for (int group = 0; group < 6; group++) {
                        double a = 4.12 + group * 0.43;
                        double b = signal == Signal.CROSSING_DIFFERENCE && group % 2 == 0
                                ? a + 2.1 + 0.11 * group : 0.88 + group * 0.16;
                        for (int row = 0; row < 160; row++) {
                            double t = (row + 0.4) / 10;
                            (t < 12 ? interior : future).add(new Sample(group,
                                    new double[] {a, t, b}, signal.response(a, b, t)));
                        }
                    }
                    compare(out, signal.name(), seed, training, List.of(interior, future));
                }
            }
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "conditionPendulumDirectory", matches = ".+")
    void withholdsEachPhysicalLengthIncludingEveryDampingSettingAndRepetition() throws Exception {
        var directory = Path.of(System.getProperty("conditionPendulumDirectory"));
        var lengths = List.of(0.236, 0.330, 0.426, 0.518, 0.607);
        var references = new ArrayList<List<Double>>();
        var byLength = pendulumSamples(directory, lengths, references);
        try (var out = output("pendulum-length.tsv");
             var frequencies = writer("pendulum-frequency.tsv")) {
            frequencies.write("length_m\tseries\tobserved_rad_s\ttraining_mean_rad_s\tcalibrated_inverse_root_rad_s\tlaw_rad_s\tselected_law\n");
            for (int held = 0; held < lengths.size(); held++) {
                var train = new ArrayList<Sample>();
                for (int other = 0; other < lengths.size(); other++) {
                    if (other != held) train.addAll(byLength.get(other));
                }
                var law = RegelsucheDiscovery.discoverFrequencyLaw(
                        train.stream().map(Sample::inputs).toArray(double[][]::new),
                        train.stream().mapToDouble(Sample::target).toArray(),
                        train.stream().mapToLong(Sample::series).toArray());
                var predictor = law.map(found -> RegelsucheDiscovery.prepareEquation(found.model()));
                var baseline = new ArrayList<Double>();
                double sumProducts = 0;
                double sumSquaredBasis = 0;
                for (int other = 0; other < lengths.size(); other++) {
                    if (other == held) continue;
                    double basis = 1 / Math.sqrt(lengths.get(other));
                    for (double omega : references.get(other)) {
                        sumProducts += omega * basis;
                        sumSquaredBasis += basis * basis;
                        baseline.add(omega);
                    }
                }
                double mean = baseline.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
                double inverseRootPrediction = sumProducts / sumSquaredBasis / Math.sqrt(lengths.get(held));
                String expression = law.map(found -> found.model().expression()).orElse("");
                for (int run = 0; run < 9; run++) {
                    Sample setting = byLength.get(held).get(run * 80);
                    double observed = references.get(held).get(run);
                    String predicted = predictor.map(p -> Double.toString(p.predict(setting.inputs()))).orElse("NA");
                    frequencies.write(String.format(Locale.ROOT, "%.3f\t%d\t%.12g\t%.12g\t%.12g\t%s\t%s%n",
                            lengths.get(held), setting.series(), observed, mean, inverseRootPrediction, predicted, expression));
                }
                compare(out, "length_" + lengths.get(held), held + 1, train, List.of(byLength.get(held)));
            }
        }
    }

    private static List<List<Sample>> pendulumSamples(Path directory, List<Double> lengths, List<List<Double>> references)
            throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        var byLength = new ArrayList<List<Sample>>();
        for (int length = 0; length < lengths.size(); length++) {
            var samples = new ArrayList<Sample>();
            var reference = new ArrayList<Double>();
            for (int damping = 0; damping < 3; damping++) {
                for (int repeat = 0; repeat < 3; repeat++) {
                    String name = "len%d_cond%d_%d.csv".formatted(length + 1, damping + 1, repeat + 1);
                    byte[] raw = Files.readAllBytes(directory.resolve(name));
                    digest.update(name.getBytes(StandardCharsets.UTF_8));
                    digest.update((byte) 0);
                    digest.update(raw);
                    var lines = new String(raw, StandardCharsets.UTF_8).lines().toList();
                    assertEquals("time,angle,angular_velocity,is_peak", lines.getFirst());
                    assertEquals(6001, lines.size());
                    // Positive annotated extrema span full cycles. They are never passed to discovery.
                    var periods = new ArrayList<Double>();
                    double previousPeak = Double.NaN;
                    for (int row = 0; row < 1200; row++) {
                        String[] fields = lines.get(row + 1).split(",");
                        if (fields[3].equals("1") && Double.parseDouble(fields[1]) > 0) {
                            double peak = Double.parseDouble(fields[0]);
                            if (Double.isFinite(previousPeak)) periods.add(peak - previousPeak);
                            previousPeak = peak;
                        }
                    }
                    double[] sorted = periods.stream().mapToDouble(Double::doubleValue).sorted().toArray();
                    assertTrue(sorted.length >= 3);
                    double median = 0.5 * (sorted[(sorted.length - 1) / 2] + sorted[sorted.length / 2]);
                    reference.add(2 * Math.PI / median);
                    long series = length * 9L + damping * 3L + repeat;
                    for (int row = 0; row < 1200; row += 15) {
                        String[] values = lines.get(1 + row).split(",");
                        double t = Double.parseDouble(values[0]);
                        double[] inputs = {t, lengths.get(length), damping == 1 ? 1 : 0, damping == 2 ? 1 : 0};
                        samples.add(new Sample(series, inputs, Double.parseDouble(values[1])));
                    }
                }
            }
            byLength.add(samples);
            references.add(reference);
        }
        assertEquals("63b267650c12100712596ff93e179c4c22054c29071880c4827a398cc902ef55",
                HexFormat.of().formatHex(digest.digest()));
        return byLength;
    }

    private static String cost(OptionalInt operations) {
        return operations.isPresent() ? Integer.toString(operations.getAsInt()) : "NA";
    }

    private static BufferedWriter writer(String file) throws IOException {
        var folder = Path.of(System.getProperty("conditionTransferOutput", "target/condition-transfer"));
        Files.createDirectories(folder);
        return Files.newBufferedWriter(folder.resolve(file), StandardCharsets.UTF_8);
    }

    private static BufferedWriter output(String file) throws IOException {
        var writer = writer(file);
        writer.write("case\tdraw\tprofile\tregion\tpoints\tfamily\trmse\tmax_abs\trepresentation\tsource_ops\tselected_ops\n");
        return writer;
    }

    private static void compare(BufferedWriter out, String name, int seed, List<Sample> train,
                                List<List<Sample>> external) throws IOException {
        double[][] x = train.stream().map(Sample::inputs).toArray(double[][]::new);
        double[] y = train.stream().mapToDouble(Sample::target).toArray();
        long[] ids = train.stream().mapToLong(Sample::series).toArray();
        var baseline = EquationSearchOptions.standard();
        for (boolean enabled : new boolean[] {false, true}) {
            var options = enabled ? baseline.withConditionFrequencyLaws() : baseline;
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, ids, options);
            var model = result.best().orElseThrow().model();
            var prepared = RegelsucheDiscovery.prepareEquation(model);
            var evaluator = prepared.newEvaluator();
            for (int region = 0; region < external.size(); region++) {
                var rows = external.get(region);
                double sse = 0;
                double maximum = 0;
                for (var row : rows) {
                    double prediction = evaluator.applyAsDouble(row.inputs());
                    assertEquals(Double.doubleToLongBits(model.predict(row.inputs())),
                            Double.doubleToLongBits(prediction));
                    double error = prediction - row.target();
                    assertTrue(Double.isFinite(error));
                    sse += error * error;
                    maximum = Math.max(maximum, Math.abs(error));
                }
                out.write(String.format(Locale.ROOT, "%s\t%d\t%s\t%s\t%d\t%s\t%.12g\t%.12g\t%s\t%s\t%s%n",
                        name, seed, enabled ? "condition" : "standard", region == 0 ? "within_time" : "future",
                        rows.size(), model.family(), Math.sqrt(sse / rows.size()), maximum,
                        prepared.representation(), cost(prepared.sourceOperations()), cost(prepared.selectedOperations())));
            }
        }
    }
}
