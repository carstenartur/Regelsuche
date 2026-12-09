package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Prints every paired result from the frozen protocol, including noise and failed recoveries. */
@EnabledIfSystemProperty(named = "recombined.study", matches = "true")
class RecombinedResponseStudyTest {
    private record Data(double[][] x, double[] y) {}

    @Test
    void runFrozenComparison() {
        System.out.println("family\tseed\tarm\tselected\tevaluationNmse\tmilliseconds\trecovered");
        for (int family = 1; family <= 4; family++) {
            for (int seed : new int[]{173, 419, 881}) {
                var random = new Random(seed);
                var train = data(family, random, 120, 1);
                var evaluation = data(family, random, 160, 2);
                for (boolean extended : new boolean[]{false, true}) {
                    var options = EquationSearchOptions.broadSearch();
                    if (extended) options = options.withRecombinedResponses();
                    long start = System.nanoTime();
                    var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options);
                    double ms = (System.nanoTime() - start) / 1e6;
                    var model = result.best().map(r -> r.model());
                    double nmse = model.map(m -> score(m, evaluation)).orElse(Double.POSITIVE_INFINITY);
                    System.out.printf(Locale.ROOT, "%d\t%d\t%s\t%s\t%.10g\t%.2f\t%b%n", family, seed,
                            extended ? "recombined" : "broad", model.map(EquationModel::family).orElse("none"),
                            nmse, ms, nmse <= 1e-8);
                }
            }
        }
    }

    private static Data data(int family, Random random, int count, double range) {
        double[][] rows = new double[count][2];
        double[] targets = new double[count];
        for (int i = 0; i < count; i++) {
            double a = range * (2 * random.nextDouble() - 1);
            double b = range * (2 * random.nextDouble() - 1);
            rows[i][0] = a;
            rows[i][1] = b;
            targets[i] = switch (family) {
                case 1 -> 0.3 + 1.7 * Math.cos(2.4 * a) * Math.sin(1.3 * b);
                case 2 -> -0.6 + 0.9 * Math.exp(-0.74 * a) * Math.tanh(1.85 * b);
                case 3 -> 1.2 - 0.8 * Math.sin(1.65 * a) + 1.4 * Math.tanh(2.2 * b);
                case 4 -> 2 * random.nextDouble() - 1;
                default -> throw new IllegalArgumentException("unknown family");
            };
        }
        return new Data(rows, targets);
    }

    private static double score(EquationModel model, Data data) {
        double mean = Arrays.stream(data.y()).average().orElseThrow();
        double error = 0;
        double variance = 0;
        for (int i = 0; i < data.y().length; i++) {
            double residual = model.predict(data.x()[i]) - data.y()[i];
            error += residual * residual;
            double centered = data.y()[i] - mean;
            variance += centered * centered;
        }
        return error / variance;
    }
}
