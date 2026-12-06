package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Chronologically freeze the portfolio before computing any target on the two test partitions. */
class ScientificCoordinateTransferTest {
    private static final int ROWS = 256;
    private record Case(int family, int seed, List<Integer> order, double k, double d) {
        double response(double[] x, Random random) {
            double a = x[order.get(0)], b = x[order.get(1)], c = x[order.get(2)];
            return switch (family) {
                case 0 -> k * Math.sqrt(d + 3 + a - b);
                case 1 -> k / Math.sqrt(d + a * b);
                case 2 -> Math.hypot(a - b, k * c);
                case 3 -> Math.sqrt((a + b) / (d + c * c));
                case 4 -> d + k * a / (1 + b);
                case 5 -> d + a / (1 + Math.exp(-k * (b - c)));
                case 6 -> d + Math.sin(a + k * a * a);
                case 7 -> 1 + random.nextDouble();
                default -> throw new IllegalArgumentException("unknown family");
            };
        }

        Matrix sample(int partition) {
            var random = new Random(seed + 1_000_003L * family + 91_007L * partition);
            double[][] x = new double[ROWS][3];
            double[] y = new double[ROWS];
            for (int i = 0; i < ROWS; i++) {
                for (int j = 0; j < 3; j++) {
                    double u = random.nextDouble();
                    x[i][order.get(j)] = partition == 2 && i % 3 == j ? 2 + u : 0.25 + 1.75 * u;
                }
                y[i] = response(x[i], random);
            }
            return new Matrix(x, y);
        }
    }

    private record Matrix(double[][] x, double[] y) {}
    private record Model(Case source, String profile, EquationModel model, int candidates, double seconds) {}

    @Test
    @EnabledIfSystemProperty(named = "coordinateTransferOutput", matches = ".+")
    void evaluatesAllDrawsWithoutReadingHeldOutTargetsDuringSelection() throws IOException {
        var frozen = new ArrayList<Model>();
        for (int seed : List.of(183, 2027, 4651)) {
            var random = new Random(seed);
            var order = new ArrayList<>(List.of(0, 1, 2));
            Collections.shuffle(order, random);
            double k = 0.7 + 0.7 * random.nextDouble();
            double d = 1 + random.nextDouble();
            for (int family = 0; family < 8; family++) {
                var source = new Case(family, seed, List.copyOf(order), k, d);
                var train = source.sample(0);
                for (String profile : List.of("modulated", "coordinate")) {
                    long start = System.nanoTime();
                    var options = ScientificPairedComparisonTest.profile(profile);
                    var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
                    var choice = result.relativeErrorSelection().orElseThrow().model();
                    frozen.add(new Model(source, profile, choice, result.ranked().size(), (System.nanoTime() - start) / 1e9));
                }
            }
        }
        assertEquals(48, frozen.size());
        Path output = Path.of(System.getProperty("coordinateTransferOutput")).toAbsolutePath();
        Files.createDirectories(output.getParent());
        try (var rows = Files.newBufferedWriter(output)) {
            line(rows, "family", "seed", "profile", "id_max_relative", "ood_max_relative", "pass", "candidates",
                    "fit_seconds", "chosen_family", "expression");
            for (var fit : frozen) {
                double id = maximumError(fit.model(), fit.source().sample(1));
                double ood = maximumError(fit.model(), fit.source().sample(2));
                line(rows, fit.source().family() + 1, fit.source().seed(), fit.profile(), id, ood,
                        Math.max(id, ood) <= 0.1 ? 1 : 0, fit.candidates(), fit.seconds(),
                        fit.model().family(), fit.model().expression());
            }
        }
    }

    private static double maximumError(EquationModel model, Matrix sample) {
        double worst = 0;
        for (int i = 0; i < sample.y().length; i++) {
            double y = sample.y()[i];
            double p = model.predict(sample.x()[i]);
            if (!Double.isFinite(p) || y == 0 && p != 0) return Double.POSITIVE_INFINITY;
            if (y != 0) worst = Math.max(worst, Math.abs((p - y) / y));
        }
        return worst;
    }
}
