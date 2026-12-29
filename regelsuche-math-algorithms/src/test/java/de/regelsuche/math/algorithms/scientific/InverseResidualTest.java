package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class InverseResidualTest {
    private static double[][] samples(long seed) {
        var random = new Random(seed);
        double[][] x = new double[60][3];
        for (double[] row : x) {
            row[0] = 125 + 700 * random.nextDouble();
            row[1] = -800 * random.nextDouble();
            row[2] = 20 + 300 * random.nextDouble();
        }
        return x;
    }

    private static double[] labels(double[][] x, ScientificFormula f) {
        return Arrays.stream(x).mapToDouble(f).toArray();
    }

    private static void recovers(ScientificFormula base, ScientificFormula exact) {
        var x = samples(17);
        var recovered = InverseResidual.propose(base, x, labels(x, exact),
                EquationSearchDeadline.unlimited()).orElseThrow();
        for (var row : samples(39)) {
            double truth = exact.applyAsDouble(row);
            assertEquals(truth, recovered.applyAsDouble(row), 8 * Math.ulp(truth));
        }
    }

    @Test void recoversDirectProductWithAnOmittedInput() {
        var g = input(0).sqrt();
        var base = g.add(input(1));
        recovers(base, base.subtract(literal(3).multiply(input(2).multiply(g))));
    }

    @Test void invertResolvedCorrection() {
        var base = input(1).sin().add(input(2).log());
        var exact = base.subtract(literal(1).divide(input(0).pow(literal(2)).multiply(input(2).log())));
        recovers(base, exact);
        recovers(input(0).log(), input(0).log().add(literal(3).divide(input(2).pow(literal(3)))));
    }

    @Test void recoversShiftedDenominatorAndMixedNumeratorUsingExistingSubtree() {
        var root = input(0).sqrt();
        var base = root.sin().subtract(input(1));
        var numerator = root.multiply(literal(2).add(literal(-3).divide(input(1))));
        var denominator = input(2).multiply(input(1)).add(input(0));
        recovers(base, base.add(numerator.divide(denominator)));
    }

    @Test void rejectNoiseNearRoundingZeroAndInconsistentConfirmationRows() {
        var x = samples(7);
        var base = input(1).sin().add(input(2).log());
        var model = base.subtract(literal(1).divide(input(0).pow(literal(2)).multiply(input(2).log())));
        var exact = labels(x, model);
        var noisy = exact.clone();
        var weak = labels(x, base);
        for (int i = 0; i < noisy.length; i++) {
            noisy[i] += .01 * Math.cos(i * 5);
            weak[i] = Math.nextUp(weak[i]);
        }
        assertTrue(InverseResidual.propose(base, x, noisy, EquationSearchDeadline.unlimited()).isEmpty());
        assertTrue(InverseResidual.propose(base, x, weak, EquationSearchDeadline.unlimited()).isEmpty());
        assertTrue(InverseResidual.propose(base, x, labels(x, base), EquationSearchDeadline.unlimited()).isEmpty());
        exact[59] += .005;
        assertTrue(InverseResidual.propose(base, x, exact, EquationSearchDeadline.unlimited()).isEmpty());
    }

    @Test void singularityInConfirmationConstantMissingInputAndTimeoutCannotBeAccepted() {
        var x = samples(11);
        var base = input(0).sqrt().add(input(2));
        var model = base.subtract(literal(1).divide(input(1)));
        assertTrue(InverseResidual.propose(base, x, labels(x, model), EquationSearchDeadline.afterMillis(0)).isEmpty());
        var y = labels(x, model);
        x[4][1] = 0;
        assertTrue(InverseResidual.propose(base, x, y, EquationSearchDeadline.unlimited()).isEmpty());
        for (var row : x) row[1] = 5;
        assertTrue(InverseResidual.propose(base, x, labels(x, model), EquationSearchDeadline.unlimited()).isEmpty());
    }
}
