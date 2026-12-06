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
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Family-held-out experiment specified in docs/research/held-out-expression-discovery/protocol.md. */
class ScientificHeldOutExpressionStudyTest {
    private enum Law {
        QUOTIENT_PHASE, DIFFERENCE_BELL, MULTIPLICATIVE_AMPLITUDE, DAMPED_SUM,
        ROOT_OF_RATIO_SUM, TILTED_OSCILLATION, EXACT_POWER, NEAR_RATIONAL_POWER, INDEPENDENT_NOISE
    }

    private record Design(Law family, long seed, int[] order, double k, double m) {
        static Design of(Law family, int repeat) {
            long seed = 907_061L + 4_199L * family.ordinal() + repeat;
            Random generator = new Random(seed);
            int[] order = {0, 1, 2};
            for (int j = order.length - 1; j > 0; j--) {
                int other = generator.nextInt(j + 1);
                int saved = order[j];
                order[j] = order[other];
                order[other] = saved;
            }
            return new Design(family, seed, order, generator.nextDouble(.8, 1.7), generator.nextDouble(.7, 1.4));
        }

        Matrix data(int split) {
            var random = new Random(seed + 599L * split);
            var noise = new Random(seed + 4_021L * split);
            int count = split == 1 ? 384 : 256;
            double[][] x = new double[count][3];
            double[] y = new double[count];
            for (int i = 0; i < count; i++) {
                int outside = split == 3 ? i % 3 : -1;
                double a = coordinate(random, outside == 0);
                double b = coordinate(random, outside == 1);
                boolean power = family == Law.EXACT_POWER || family == Law.NEAR_RATIONAL_POWER;
                double c = power ? Math.exp(outside == 2 ? signed(random, 6, 12) : random.nextDouble(-6, 6))
                        : positiveCoordinate(random, outside == 2);
                x[i][order[0]] = a;
                x[i][order[1]] = b;
                x[i][order[2]] = c;
                y[i] = switch (family) {
                    case QUOTIENT_PHASE -> 1.3 + m * Math.sin(k * (a + b) / c + .31);
                    case DIFFERENCE_BELL -> .23 + m * Math.exp(-k * (a - b) * (a - b));
                    case MULTIPLICATIVE_AMPLITUDE -> .41 + m * c * Math.cos(k * a * b);
                    case DAMPED_SUM -> Math.exp(-.31 * c) * Math.sin(k * (a + b));
                    case ROOT_OF_RATIO_SUM -> m * Math.sqrt(1 + (a / c + b) * (a / c + b));
                    case TILTED_OSCILLATION -> .63 * a + m * Math.cos(k * b / c);
                    case EXACT_POWER -> Math.sqrt(c);
                    case NEAR_RATIONAL_POWER -> Math.pow(c, .5000007);
                    case INDEPENDENT_NOISE -> noise.nextDouble(-1, 1);
                };
            }
            return new Matrix(x, y);
        }

        private static double coordinate(Random random, boolean outside) {
            return outside ? signed(random, 2, 3.2) : random.nextDouble(-2, 2);
        }

        private static double signed(Random random, double min, double max) {
            return (random.nextBoolean() ? 1 : -1) * random.nextDouble(min, max);
        }

        private static double positiveCoordinate(Random random, boolean outside) {
            if (!outside) return random.nextDouble(.6, 2.4);
            return random.nextBoolean() ? random.nextDouble(.35, .55) : random.nextDouble(2.5, 3.4);
        }
    }

    private record Fit(Design design, String profile, EquationSearchOptions options, String digest, long nanos) {}
    private record Score(EquationModel model, double id, double ood) {
        double worst() {
            return Math.max(id, ood);
        }
    }

    /** Equivalent to the shipped broad search at cb5b263, including condition and joint frequencies. */
    private static EquationSearchOptions baseline() {
        return EquationSearchOptions.standard().withForwardSearch(10, 1e-12, 3).withOuterFunctions()
                .withDynamicSignalDiagnostics().withCoupledTerms().withImplicitPowerRelations()
                .withFactoredResponses().withSimpleExponentHypotheses().withJointFrequencies()
                .withConditionFrequencyLaws();
    }

    @Test
    @EnabledIfSystemProperty(named = "heldOutExpressionOutput", matches = ".+")
    void measuresFrozenModelsOnNewExpressionFamilies() throws IOException {
        var fits = new ArrayList<Fit>();
        for (Law family : Law.values()) {
            for (int repeat = 0; repeat < 4; repeat++) {
                Design design = Design.of(family, repeat);
                Matrix training = design.data(1);
                fits.add(freeze(design, "baseline", training, baseline()));
                fits.add(freeze(design, "broad", training, EquationSearchOptions.broadSearch()));
            }
        }
        Path output = Path.of(System.getProperty("heldOutExpressionOutput"));
        Files.createDirectories(output);
        try (var rows = Files.newBufferedWriter(output.resolve("transfer.tsv"), StandardCharsets.UTF_8)) {
            line(rows, "law", "seed", "profile", "selection", "candidate_count", "fit_nanoseconds", "family",
                    "expression", "max_relative_id", "max_relative_ood", "pass_ten_percent", "pass_one_in_ten_million");
            for (Fit fit : fits) {
                Matrix training = fit.design().data(1);
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(training.x(), training.y(), fit.options());
                assertEquals(fit.digest(), ScientificBeamBenchmarkTest.fingerprint(result));
                score(rows, fit, result, fit.design().data(2), fit.design().data(3));
            }
        }
    }

    private static Fit freeze(Design design, String name, Matrix train, EquationSearchOptions options) {
        long start = System.nanoTime();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
        long elapsed = System.nanoTime() - start;
        return new Fit(design, name, options, ScientificBeamBenchmarkTest.fingerprint(result), elapsed);
    }

    private static Score evaluate(EquationModel model, Matrix id, Matrix ood, double bound) {
        double interior = ScientificPoolDiagnostics.worst(model, id, bound);
        double exterior = interior > bound ? Double.POSITIVE_INFINITY : ScientificPoolDiagnostics.worst(model, ood, bound);
        return new Score(model, interior, exterior);
    }

    private static void score(BufferedWriter rows, Fit fit, EquationSearchResult result, Matrix id, Matrix ood)
            throws IOException {
        int count = result.ranked().size();
        Score standard = evaluate(result.best().orElseThrow().model(), id, ood, Double.POSITIVE_INFINITY);
        Score relative = evaluate(result.relativeErrorSelection().orElseThrow().model(), id, ood, Double.POSITIVE_INFINITY);
        write(rows, fit, "standard", count, standard);
        write(rows, fit, "relative", count, relative);
        Score best = standard;
        for (var candidate : result.ranked()) {
            Score entry = evaluate(candidate.model(), id, ood, best.worst());
            if (entry.worst() < best.worst()) best = entry;
        }
        write(rows, fit, "pool", count, best);
    }

    private static void write(BufferedWriter rows, Fit fit, String selection, int count, Score result) throws IOException {
        line(rows, fit.design().family(), fit.design().seed(), fit.profile(), selection, count, fit.nanos(),
                result.model().family(), result.model().expression(), result.id(), result.ood(),
                result.worst() <= .1 ? 1 : 0, result.worst() <= 1e-7 ? 1 : 0);
    }
}
