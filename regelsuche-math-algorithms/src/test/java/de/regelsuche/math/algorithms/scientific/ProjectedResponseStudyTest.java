package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed mechanism panels; target functions never enter a discovery context. */
@EnabledIfSystemProperty(named = "projection.study", matches = ".+")
class ProjectedResponseStudyTest {
    private static final EquationCandidateBudget BUDGET = EquationCandidateBudget.standard();
    record Data(double[][] x, double[] y) {}

    @Test void compareFrozenPanel() {
        boolean confirmation = System.getProperty("projection.study").equals("confirmation");
        int[] families = confirmation ? new int[]{10, 11, 12, 13, 6, 7, 8}
                : System.getProperty("projection.study").equals("boundaries") ? new int[]{14, 15, 16}
                : new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9};
        int[] seeds = confirmation ? new int[]{19001, 19009} : new int[]{12011, 12037};
        int noiseCases = confirmation ? 2 : 1;
        for (int family : families) for (int index = 0; index < seeds.length; index++) for (int noise = 0; noise < noiseCases; noise++) {
            compareCase(confirmation, family, seeds[index], index, noise);
        }
    }

    private static void compareCase(boolean confirmation, int family, int seed, int index, int noise) {
        var observations = data(family, seed, 144, 1, noise == 1);
        var interpolation = data(family, seed ^ 0x71a4d39L, 256, 1, false);
        var extrapolation = data(family, seed ^ 0x72a4d39L, 256, 1.4, false);
        for (int turn = 0; turn < 2; turn++) {
            boolean projected = (turn + index) % 2 == 1;
            var provider = new ProjectedResponseCandidates();
            long start = System.nanoTime();
            var result = ScientificEquationSearch.discoverWithOptions(observations.x, observations.y,
                    EquationSearchOptions.standard(), projected ? List.of(provider) : List.of(), BUDGET);
            double milliseconds = (System.nanoTime() - start) / 1e6;
            var best = result.best().map(RankedEquation::model);
            double inside = best.map(model -> nmse(model, interpolation)).orElse(Double.POSITIVE_INFINITY);
            double outside = best.map(model -> nmse(model, extrapolation)).orElse(Double.POSITIVE_INFINITY);
            double oracle = result.ranked().stream().map(RankedEquation::model)
                    .mapToDouble(model -> Math.max(nmse(model, interpolation), nmse(model, extrapolation)))
                    .min().orElse(Double.POSITIVE_INFINITY);
            var stages = result.diagnostics().stages().stream().filter(stage -> stage.generator().equals("provider_projected_response")).toList();
            long attempts = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
            long fits = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
            long nodes = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
            assertTrue(attempts <= BUDGET.maxCandidates());
            assertTrue(nodes <= BUDGET.maxEvaluations());
            var preparation = provider.diagnostics();
            System.out.printf(Locale.ROOT, "PROJECTION_STUDY\t%s\t%d\t%d\t%d\t%s\t%.12g\t%.12g\t%.12g\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%.3f\t%s%n",
                    confirmation ? "confirmation" : "development", family, seed, noise, projected ? "projection" : "baseline",
                    inside, outside, oracle, attempts, fits, nodes, preparation.sampledRows(), preparation.localFits(),
                    preparation.distancePairs(), preparation.screened(), preparation.nodeEvaluations(), preparation.status(),
                    result.diagnostics().termination(), milliseconds, best.map(EquationModel::expression).orElse("none"));
            System.out.printf(Locale.ROOT, "PROJECTION_MODEL_METRICS\t%s\t%d\t%d\t%d\t%s\t%d\t%d\t%s%n",
                    System.getProperty("projection.study"), family, seed, noise, projected ? "projection" : "baseline",
                    best.map(EquationModel::complexity).orElse(0), best.map(EquationModel::fittedParameterCount).orElse(-1),
                    best.map(EquationModel::expression).orElse("none"));
        }
    }

    static double nmse(EquationModel model, Data data) {
        double mean = Arrays.stream(data.y).average().orElseThrow();
        double error = 0, variance = 0;
        for (int i = 0; i < data.y.length; i++) {
            double prediction = model.predict(data.x[i]);
            if (!Double.isFinite(prediction) || !Double.isFinite(data.y[i])) return Double.POSITIVE_INFINITY;
            error += Math.pow(prediction - data.y[i], 2);
            variance += Math.pow(data.y[i] - mean, 2);
        }
        return variance > 0 ? error / variance : error == 0 ? 0 : Double.POSITIVE_INFINITY;
    }

    static Data data(int family, long seed, int count, double span, boolean noisy) {
        int dimensions = switch (family) { case 1, 4, 11, 15 -> 4; case 2, 8, 12 -> 5; default -> 3; };
        var random = new Random(seed);
        var x = new double[count][dimensions];
        var y = new double[count];
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < dimensions; j++) x[i][j] = span * (2 * random.nextDouble() - 1);
            y[i] = response(family, x[i], random);
            transformCoordinates(family, x[i]);
        }
        if (noisy) {
            double mean = Arrays.stream(y).average().orElseThrow();
            double variance = Arrays.stream(y).map(v -> Math.pow(v - mean, 2)).average().orElseThrow();
            for (int i = 0; i < count; i++) y[i] += .01 * Math.sqrt(variance) * random.nextGaussian();
        }
        return new Data(x, y);
    }

    private static double response(int family, double[] point, Random random) {
        int dimensions = point.length;
        double a = point[0], b = point[1], c = point[2];
        double d = dimensions > 3 ? point[3] : 0, e = dimensions > 4 ? point[4] : 0;
        return switch (family) {
            case 0 -> .4 + 1.3 * Math.sin(1.7 * a - .8 * b + .6 * c + .2);
            case 1 -> -.2 + .9 * Math.cos(1.1 * a + .7 * b - .4 * c + .5 * d);
            case 2 -> .3 + 1.4 * Math.tanh(.8 * a - .6 * b + .4 * c + .9 * d - .3 * e);
            case 3 -> .2 + 1.1 * Math.exp(Math.sin(1.2 * a - .5 * b + .7 * c));
            case 4 -> -.3 + 1.7 * Math.sqrt(3 + .8 * a - .5 * b + .4 * c + .3 * d);
            case 5 -> .5 + 1.2 * Math.log(3 + .9 * a - .7 * b + .5 * c);
            case 6 -> .3 + 1.2 * a - .4 * b + .9 * c;
            case 7 -> random.nextGaussian();
            case 8 -> .4 + 1.3 * Math.sin(1.7 * a - .8 * b + .6 * c + .2);
            case 9 -> Math.log(1.01 + a);
            case 10 -> .1 + 1.6 * Math.sqrt(2 + Math.tanh(1.1 * a - .7 * b + .4 * c));
            case 11 -> -.4 + 1.2 * Math.exp(Math.cos(.9 * a - .6 * b + .8 * c + .3 * d));
            case 12 -> .3 + .8 * Math.log(2 + Math.cos(.5 * a - .4 * b + .7 * c + .6 * d - .3 * e));
            case 13 -> -.1 + 1.3 * Math.sin(Math.sqrt(4 + .6 * a - .5 * b + .8 * c));
            case 14 -> .4 + 1.3 * Math.sin(.7 * a - .4 * b + .3 * c + .2);
            case 15 -> .4 + 1.3 * Math.sin(1.7 * a - .8 * b + .6 * c + .2);
            case 16 -> .2 + .9 * Math.cos(1.2 * a - .8 * b);
            default -> throw new IllegalArgumentException("unknown study family");
        };
    }

    private static void transformCoordinates(int family, double[] point) {
        double a = point[0], b = point[1], c = point[2];
        if (family == 14) { point[0] = 1e6 + 100 * a; point[1] = 1e-4 * b; point[2] = 20 + .01 * c; }
        if (family == 15) point[3] = a;
        if (family == 16) point[2] = 7;
    }
}
