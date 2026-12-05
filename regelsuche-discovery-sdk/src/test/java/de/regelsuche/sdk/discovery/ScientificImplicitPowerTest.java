package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.Arrays;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificImplicitPowerTest {
    private static final EquationSearchOptions OPTIONS = EquationSearchOptions.standard().withImplicitPowerRelations();

    @Test
    void threeLearnedSquareTermsRecoverBothBranchesBeyondTheTrainingRange() {
        double[][] train = observations(340, 17341, 1.25);
        double[][] test = observations(180, 70289, 2.2);
        for (int sign : new int[]{-1, 1}) {
            double[] targets = Arrays.stream(train).mapToDouble(row -> sign * magnitude(row)).toArray();
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(train, targets, OPTIONS);
            var model = result.relativeErrorSelection().orElseThrow().model();
            assertEquals("sqrt_laurent", model.family());
            for (double[] row : test) assertEquals(sign * magnitude(row), model.predict(row), 1e-9);
            assertFalse(Double.isFinite(model.predict(new double[]{1, 0, 1})));
            assertFalse(Double.isFinite(model.predict(new double[]{0, 4, 1})));
        }
    }

    @Test
    void veryLargeAndSmallTargetUnitsPreserveTheRealBranchAndRelativePrediction() {
        double[][] x = observations(200, 93057, 1);
        double[] point = {1.6, 1.2, 1.35};
        for (double unit : new double[]{1e300, 1e-300}) {
            double[] y = Arrays.stream(x).mapToDouble(row -> -unit * magnitude(row)).toArray();
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, OPTIONS);
            var selected = result.relativeErrorSelection().orElseThrow().model();
            assertEquals(-magnitude(point), selected.predict(point) / unit, 1e-9);
        }
    }

    @Test
    void aChangingTargetSignRequiresMoreThanOneSquareRootBranch() {
        var train = observations(180, 1903, 2);
        var targets = Arrays.stream(train).mapToDouble(row -> row[0] * row[2]).toArray();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(train, targets, OPTIONS);
        assertTrue(result.ranked().stream().noneMatch(r -> r.model().family().equals("sqrt_laurent")));
    }

    private static double[][] observations(int count, long seed, double width) {
        var random = new SplittableRandom(seed);
        double[][] x = new double[count][3];
        for (double[] row : x) {
            row[0] = random.nextDouble(-width, width);
            row[1] = random.nextDouble(.7, 1.5);
            row[2] = random.nextDouble(1.25, 2);
        }
        return x;
    }

    private static double magnitude(double[] row) {
        double u = row[0] / row[1];
        double v = row[1] / row[2];
        return Math.sqrt(5 + 1.8 * u * u + .35 * row[2] * row[2] - .7 * v * v);
    }
}
