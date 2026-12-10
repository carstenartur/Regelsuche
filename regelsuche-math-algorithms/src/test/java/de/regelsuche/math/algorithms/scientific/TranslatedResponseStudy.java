package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.function.ToDoubleFunction;

/** Reproducible, separately generated extrapolation controls for the optional response generator. */
public final class TranslatedResponseStudy {
    private TranslatedResponseStudy() {}

    static EquationSearchOptions baseline() {
        return EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws().withShortDecimalCoefficients()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients().withSharedSubexpressions();
    }

    public static void main(String[] args) {
        System.out.println("family\tseed\tprofile\tseconds\tselected_error\tpool_error\tstrict\tnumeric\tpool_strict\texpression");
        for (String family : new String[]{"positive_root", "negative_root", "positive_exp", "negative_exp", "affine", "noise"}) {
            for (long seed : new long[]{721, 1207, 2601}) {
                var function = function(family, seed);
                double[][] train = TranslatedResponseSearchTest.inputs(160, 1, seed);
                double[][] external = TranslatedResponseSearchTest.inputs(192, 1.5, seed + 104729);
                double[] targets = Arrays.stream(train).mapToDouble(function).toArray();
                double[] heldout = Arrays.stream(external).mapToDouble(function).toArray();
                var base = baseline();
                for (String profile : new String[]{"shared", "translated"}) {
                    var options = profile.equals("shared") ? base : base.withTranslatedResponses();
                    long start = System.nanoTime();
                    var result = ScientificEquationSearch.discoverWithOptions(train, targets, options);
                    double seconds = (System.nanoTime() - start) / 1e9;
                    var chosen = result.parsimonious().or(result::best).orElseThrow().model();
                    double selected = error(chosen, external, heldout);
                    double pool = result.ranked().stream().mapToDouble(r -> error(r.model(), external, heldout))
                            .min().orElse(Double.POSITIVE_INFINITY);
                    System.out.printf(Locale.ROOT, "%s\t%d\t%s\t%.9f\t%.17g\t%.17g\t%s\t%s\t%s\t%s%n",
                            family, seed, profile, seconds, selected, pool, selected <= 1e-6,
                            selected <= 0.1, pool <= 1e-6, chosen.expression());
                    System.out.flush();
                }
            }
        }
    }

    private static ToDoubleFunction<double[]> function(String family, long seed) {
        var random = new Random(seed);
        double offset = 0.7 + 2 * random.nextDouble();
        double a = 0.6 + 1.5 * random.nextDouble();
        double b = -0.6 - 1.5 * random.nextDouble();
        double c = 0.3 + random.nextDouble();
        int sign = family.startsWith("negative") ? -1 : 1;
        if (family.endsWith("root")) return row -> offset + sign * Math.sqrt(12 + a * row[0] + b * row[1] + c * row[2]);
        if (family.endsWith("exp")) return row -> offset + sign * Math.exp(0.4 + a * row[0] / 3 + b * row[1] / 3
                + c * row[2] / 3 - 0.2 * row[3]);
        if (family.equals("affine")) return row -> 6 + a * row[0] + b * row[1] + c * row[2];
        var noise = new Random(seed + 65537);
        return row -> noise.nextGaussian();
    }

    static double error(EquationModel model, double[][] x, double[] y) {
        double error = 0;
        for (int i = 0; i < y.length; i++) {
            double prediction = model.predict(x[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            error = Math.max(error, Math.abs(prediction - y[i]) / Math.max(1, Math.abs(y[i])));
        }
        return error;
    }
}
