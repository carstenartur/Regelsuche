package de.regelsuche.sdk.discovery;

import static de.regelsuche.sdk.discovery.ScientificEquationBenchmark.line;
import static org.junit.jupiter.api.Assertions.assertEquals;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.sdk.discovery.ScientificEquationBenchmark.Matrix;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Independent three-input generating laws. Extrapolation changes all three input ranges. */
class ScientificCoupledTransferTest {
    private enum Law {
        AFFINE, LOG_ROOT_PRODUCTS, DECAY_COSINE_PRODUCTS, SHIFTED_FREQUENCY_PRODUCT,
        POSITIVE_RATIO_ROOT, NEGATIVE_QUADRATIC_ROOT, NESTED_RESPONSE, THREE_WAY_PRODUCT,
        ROOT_LOG_QUADRATIC, PRODUCT_WITH_INVERSE_CUBE, INTERACTING_PHASE, INDEPENDENT_NOISE
    }

    private record Design(Law law, long seed, double k, double m, int rotation) {
        private Matrix sample(int count, boolean outside, int split) {
            var random = new Random(seed + 307L * split);
            var noise = new Random(seed * 131L + 4079L * split);
            var x = new double[count][3];
            var y = new double[count];
            for (int i = 0; i < count; i++) {
                double a = signedCoordinate(random, outside);
                double b = signedCoordinate(random, outside);
                double c = outside ? (random.nextBoolean() ? random.nextDouble(.30, .55) : random.nextDouble(2.55, 3.20))
                        : random.nextDouble(.55, 2.55);
                x[i][rotation] = a;
                x[i][(rotation + 1) % 3] = b;
                x[i][(rotation + 2) % 3] = c;
                y[i] = switch (law) {
                    case AFFINE -> .37 + k * a - m * b + .52 * c;
                    case LOG_ROOT_PRODUCTS -> k * a * Math.log1p(Math.abs(b)) - m * c * Math.cbrt(Math.abs(a));
                    case DECAY_COSINE_PRODUCTS -> k * b * Math.exp(-Math.abs(a)) + m * a * Math.cos(c);
                    case SHIFTED_FREQUENCY_PRODUCT -> a * Math.sin(k * b + .47) - m * c;
                    case POSITIVE_RATIO_ROOT -> Math.sqrt(.24 + k * a * a / (c * c) + m * b * b);
                    case NEGATIVE_QUADRATIC_ROOT -> -Math.sqrt(.16 + k * a * a + m * b * b + c * c);
                    case NESTED_RESPONSE -> Math.tanh(a * b) + k * Math.sin(m * c);
                    case THREE_WAY_PRODUCT -> k * a * b * Math.cos(c) - m * c;
                    case ROOT_LOG_QUADRATIC -> k * b * Math.sqrt(Math.abs(a)) - m * a * Math.log1p(c) + .41 * c * c;
                    case PRODUCT_WITH_INVERSE_CUBE -> m * a * a / (c * c * c);
                    case INTERACTING_PHASE -> Math.cos(k * a * b + m * c);
                    case INDEPENDENT_NOISE -> noise.nextDouble(-1, 1);
                };
            }
            return new Matrix(x, y);
        }
    }

    private record Fitted(Design design, boolean extended, String fingerprint) {}

    private static double signedCoordinate(Random random, boolean outside) {
        if (!outside) return random.nextDouble(-2.5, 2.5);
        return (random.nextBoolean() ? -1 : 1) * random.nextDouble(2.5, 3.2);
    }

    @Test
    @EnabledIfSystemProperty(named = "scientificCoupledTransfer", matches = ".+")
    void evaluatesUnseenLawsAndExtrapolationAfterFreezingBothPortfolios() throws IOException {
        var before = EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3)
                .withOuterFunctions().withDynamicSignalDiagnostics();
        var options = List.of(before, ScientificBeamBenchmarkTest.publishedCoupledPortfolio());
        var fitted = new ArrayList<Fitted>();
        for (Law law : Law.values()) {
            for (int repeat = 0; repeat < 4; repeat++) {
                long seed = 850_021L + 997L * law.ordinal() + repeat;
                var random = new Random(seed);
                var design = new Design(law, seed, random.nextDouble(1.25, 1.85),
                        random.nextDouble(.65, 1.15), repeat % 3);
                Matrix train = design.sample(448, false, 1);
                for (int arm = 0; arm < options.size(); arm++) {
                    var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options.get(arm));
                    fitted.add(new Fitted(design, arm == 1, ScientificBeamBenchmarkTest.fingerprint(result)));
                }
            }
        }
        assertEquals(2 * 4 * Law.values().length, fitted.size());
        Path output = Path.of(System.getProperty("scientificCoupledTransfer"));
        Files.createDirectories(output);
        try (var rows = Files.newBufferedWriter(output.resolve("transfer.tsv"), StandardCharsets.UTF_8)) {
            line(rows, "law", "seed", "extended", "selection", "family", "max_relative_id", "max_relative_ood", "pass");
            for (var arm : fitted) {
                Matrix training = arm.design().sample(448, false, 1);
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(training.x(), training.y(),
                        arm.extended() ? options.get(1) : options.get(0));
                assertEquals(arm.fingerprint(), ScientificBeamBenchmarkTest.fingerprint(result));
                score(rows, arm, result);
            }
        }
    }

    private static void score(BufferedWriter rows, Fitted arm, EquationSearchResult result) throws IOException {
        var id = arm.design().sample(256, false, 2);
        var ood = arm.design().sample(256, true, 3);
        var standard = result.best().orElseThrow().model();
        var relative = result.relativeErrorSelection().orElseThrow().model();
        write(rows, arm, "standard", standard, id, ood);
        write(rows, arm, "relative", relative, id, ood);
        var winner = standard;
        double bestError = Math.max(worst(standard, id), worst(standard, ood));
        for (var candidate : result.ranked()) {
            var model = candidate.model();
            double error = Math.max(ScientificPoolDiagnostics.worst(model, id, bestError),
                    ScientificPoolDiagnostics.worst(model, ood, bestError));
            if (error < bestError) {
                winner = model;
                bestError = error;
            }
        }
        write(rows, arm, "pool", winner, id, ood);
    }

    private static double worst(EquationModel model, Matrix sample) {
        return ScientificPoolDiagnostics.worst(model, sample, Double.POSITIVE_INFINITY);
    }

    private static void write(BufferedWriter rows, Fitted arm, String selector, EquationModel model, Matrix id, Matrix ood)
            throws IOException {
        double interior = worst(model, id);
        double exterior = worst(model, ood);
        line(rows, arm.design().law(), arm.design().seed(), arm.extended() ? 1 : 0, selector, model.family(),
                interior, exterior, Math.max(interior, exterior) <= .1 ? 1 : 0);
    }
}
