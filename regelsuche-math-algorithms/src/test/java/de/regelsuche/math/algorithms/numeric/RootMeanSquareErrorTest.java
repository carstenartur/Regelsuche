package de.regelsuche.math.algorithms.numeric;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RootMeanSquareErrorTest {
    @Test void scoresOrdinaryResidualsAndExcludesThePrefix() {
        double[] observed = {Double.NaN, 3, 4};
        double[] predicted = {Double.POSITIVE_INFINITY, 0, 0};
        assertEquals(Math.sqrt(12.5), RootMeanSquareError.compute(observed, predicted, 1), 1e-15);
        assertArrayEquals(new double[] {Double.NaN, 3, 4}, observed);
        assertArrayEquals(new double[] {Double.POSITIVE_INFINITY, 0, 0}, predicted);
    }

    @Test void largeAndTinyResidualsRetainTheirResponseUnits() {
        for (double unit : new double[] {1e-200, 1, 1e200}) {
            double result = RootMeanSquareError.compute(new double[] {3 * unit, 4 * unit}, new double[2], 0);
            assertEquals(Math.sqrt(12.5), result / unit, 2e-15);
        }
    }

    @Test void aPerfectlyPredictedHugeValueDoesNotEraseAnotherTinyResidual() {
        double result = RootMeanSquareError.compute(
                new double[] {1e308, 1e-200}, new double[] {1e308, 0}, 0);
        assertEquals(1 / Math.sqrt(2), result / 1e-200, 2e-16);
    }

    @Test void anOverflowingIndividualDifferenceCanStillHaveFiniteRms() {
        double[] observed = new double[8], predicted = new double[8];
        observed[0] = Double.MAX_VALUE;
        predicted[0] = -Double.MAX_VALUE;
        double result = RootMeanSquareError.compute(observed, predicted, 0);
        assertTrue(Double.isFinite(result));
        assertEquals(1 / Math.sqrt(2), result / Double.MAX_VALUE, 2e-16);
    }

    @Test void unrepresentableOrInvalidScoresRemainInfinite() {
        assertEquals(Double.POSITIVE_INFINITY, RootMeanSquareError.compute(
                new double[] {Double.MAX_VALUE}, new double[] {-Double.MAX_VALUE}, 0));
        for (double bad : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertEquals(Double.POSITIVE_INFINITY, RootMeanSquareError.compute(new double[] {bad}, new double[1], 0));
            assertEquals(Double.POSITIVE_INFINITY, RootMeanSquareError.compute(new double[1], new double[] {bad}, 0));
        }
    }

    @Test void restoringScaleDoesNotTurnAFiniteBoundaryScoreIntoInfinity() {
        // Independently computed with 120-digit decimal arithmetic from the exact doubles.
        double result = RootMeanSquareError.compute(new double[] {Double.MAX_VALUE, 0},
                new double[] {-0x1.a827999fcef30p1022, 0}, 0);
        assertEquals(Math.nextDown(Double.MAX_VALUE), result);
        assertEquals(Double.MAX_VALUE, RootMeanSquareError.compute(new double[] {Double.MAX_VALUE, 0},
                new double[] {-0x1.a827999fcef32p1022, 0}, 0));
        assertEquals(Double.POSITIVE_INFINITY, RootMeanSquareError.compute(new double[] {Double.MAX_VALUE, 0},
                new double[] {-0x1.a827999fcef34p1022, 0}, 0));
    }

    @Test void exactMatchesAndSubnormalResidualsAreHandled() {
        assertEquals(0, RootMeanSquareError.compute(new double[] {Double.MAX_VALUE, -0.0},
                new double[] {Double.MAX_VALUE, 0.0}, 0));
        assertEquals(Double.MIN_VALUE, RootMeanSquareError.compute(
                new double[] {Double.MIN_VALUE}, new double[1], 0));
    }

    @Test void invalidRangesAreRejected() {
        assertThrows(NullPointerException.class, () -> RootMeanSquareError.compute(null, new double[1], 0));
        assertThrows(IllegalArgumentException.class, () -> RootMeanSquareError.compute(new double[1], new double[2], 0));
        assertThrows(IllegalArgumentException.class, () -> RootMeanSquareError.compute(new double[1], new double[1], -1));
        assertThrows(IllegalArgumentException.class, () -> RootMeanSquareError.compute(new double[1], new double[1], 1));
        assertThrows(IllegalArgumentException.class, () -> RootMeanSquareError.compute(new double[0], new double[0], 0));
    }
}
