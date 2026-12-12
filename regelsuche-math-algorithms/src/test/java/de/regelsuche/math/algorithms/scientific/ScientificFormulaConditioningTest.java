package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class ScientificFormulaConditioningTest {
    private static final ScientificFormulaConditioning.Limits LIMITS = ScientificFormulaConditioning.Limits.defaults();

    @Test void distinguishesEquivalentExpressionsWithIndependentClosedFormCancellationVariance() {
        var stable = ScientificNativeProgram.input(0);
        double c = 1e12;
        var unstable = ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(c))
                .subtract(ScientificNativeProgram.literal(c));
        double[][] samples = {{1}, {2}, {4}, {8}};
        double expectedVariance = 0;
        for (double[] row : samples) {
            double x = row[0];
            assertEquals(Double.doubleToRawLongBits(stable.applyAsDouble(row)),
                    Double.doubleToRawLongBits(unstable.applyAsDouble(row)));
            // Expanded analytically: the final subtraction variance is
            // 2 + (x+c)^2/x^2 + 2*c^2/x^2, including five independent node noises.
            expectedVariance += 2 + (x + c) * (x + c) / (x * x) + 2 * c * c / (x * x);
        }
        var stableResult = ScientificFormulaConditioning.analyze(stable, samples, LIMITS);
        var unstableResult = ScientificFormulaConditioning.analyze(unstable, samples, LIMITS);
        assertEquals(0, score(stableResult));
        assertEquals(0.5 * Math.log10(expectedVariance / samples.length), score(unstableResult), 1e-13);
        assertTrue(score(unstableResult) > 11);
        assertEquals("root", unstableResult.nodePath());
        assertEquals(4, unstableResult.completedSamples());
        assertEquals(20, unstableResult.evaluatedNodeEvents());
    }

    @Test void recognizesTheBenefitOfTheNativeLog1pPrimitiveNearZero() {
        var stable = ScientificNativeProgram.input(0).log1p();
        var unstable = ScientificNativeProgram.literal(1).add(ScientificNativeProgram.input(0)).log();
        double[][] samples = {{Math.scalb(1, -40)}, {Math.scalb(1, -35)}, {Math.scalb(1, -30)}};
        for (double[] row : samples) {
            // The independently constructed functions are mathematically equivalent on x > -1.
            assertEquals(stable.applyAsDouble(row), unstable.applyAsDouble(row), 1e-24);
        }
        double stableScore = score(ScientificFormulaConditioning.analyze(stable, samples, LIMITS));
        double unstableScore = score(ScientificFormulaConditioning.analyze(unstable, samples, LIMITS));
        assertTrue(stableScore < 0.151);
        assertTrue(unstableScore - stableScore > 11);
        // At still smaller x the expanded computation rounds to zero: report UNKNOWN,
        // rather than divide by zero, silently regularize it, or rewrite the predictor.
        double[][] tiny = {{Math.scalb(1, -54)}};
        assertEquals(Math.scalb(1, -54), stable.applyAsDouble(tiny[0]));
        assertEquals(0, unstable.applyAsDouble(tiny[0]));
        assertUnknown(ScientificFormulaConditioning.analyze(unstable, tiny, LIMITS),
                ScientificFormulaConditioning.Reason.SINGULAR_VALUE, 0, 4);
    }

    @Test void retainsAConditionedIntermediateEvenWhenTheOuterFunctionAttenuatesItsNoise() {
        var program = ScientificNativeProgram.input(0).exp().log();
        double[][] samples = {{5}, {10}, {20}};
        var result = ScientificFormulaConditioning.analyze(program, samples, LIMITS);
        // At exp(x), the variance is 1+x^2. The outer log variance is only 2+1/x^2.
        assertEquals(0.5 * Math.log10(1 + (25 + 100 + 400) / 3.0), score(result), 1e-14);
        assertEquals("root/0", result.nodePath());
        for (double[] row : samples) assertEquals(row[0], program.applyAsDouble(row), 1e-14);
    }

    @Test void matchesAnalyticOneOperationVariances() {
        var x = ScientificNativeProgram.input(0);
        var y = ScientificNativeProgram.input(1);
        assertVariance(x.add(y), new double[] {2, 3}, 1.52);
        assertVariance(x.subtract(y), new double[] {2, 3}, 14);
        assertVariance(x.multiply(y), new double[] {2, 3}, 3);
        assertVariance(x.divide(y), new double[] {2, 3}, 3);
        assertVariance(x.abs(), new double[] {-2}, 2);
        assertVariance(x.negate(), new double[] {2}, 2);
        assertVariance(x.sqrt(), new double[] {4}, 1.25);
        assertVariance(x.cbrt(), new double[] {-8}, 1 + 1.0 / 9);
        assertVariance(x.exp(), new double[] {2}, 5);
        assertVariance(x.log(), new double[] {Math.E}, 2);
        assertVariance(x.log1p(), new double[] {1}, 1 + 1 / (4 * Math.log(2) * Math.log(2)));
        assertVariance(x.sin(), new double[] {Math.PI / 4}, 1 + Math.PI * Math.PI / 16);
        assertVariance(x.cos(), new double[] {Math.PI / 4}, 1 + Math.PI * Math.PI / 16);
        assertVariance(x.atan(), new double[] {1}, 1 + 4 / (Math.PI * Math.PI));
        assertVariance(x.tanh(), new double[] {1}, 1 + 4 / (Math.sinh(2) * Math.sinh(2)));
    }

    @Test void logDomainAccumulatorRemainsFiniteWhenTheVarianceCannotBeRepresented() {
        double x = 1e308;
        double cotangent = Math.cos(x) / Math.sin(x);
        double relativeDerivative = x * cotangent;
        assertTrue(Double.isInfinite(relativeDerivative * relativeDerivative));
        var result = ScientificFormulaConditioning.analyze(ScientificNativeProgram.input(0).sin(),
                new double[][] {{x}}, LIMITS);
        assertEquals(Math.log10(x) + Math.log10(Math.abs(cotangent)), score(result), 1e-12);
        assertTrue(score(result) > 300);
        // A vanishing derivative is allowed; overflowing squares inside atan/tanh are avoided.
        assertEquals(0, score(ScientificFormulaConditioning.analyze(ScientificNativeProgram.input(0).atan(),
                new double[][] {{Double.MAX_VALUE}}, LIMITS)), 1e-14);
        assertEquals(0, score(ScientificFormulaConditioning.analyze(ScientificNativeProgram.input(0).tanh(),
                new double[][] {{Double.MAX_VALUE}}, LIMITS)), 1e-14);
    }

    @Test void refusesGuardsSpecialProgramsAndUnsupportedOperatorsBeforePrediction() {
        var x = ScientificNativeProgram.input(0);
        for (var guarded : List.of(x.requireFinite(), ScientificNativeProgram.guardedDenominator(x, x.abs(), true))) {
            assertUnknown(ScientificFormulaConditioning.analyze(guarded, new double[][] {null}, LIMITS),
                    ScientificFormulaConditioning.Reason.GUARDED_PROGRAM, 0, 0);
        }
        for (var unsupported : List.of(x.sign(), x.pow(ScientificNativeProgram.literal(2)),
                ScientificNativeProgram.signedLogProduct(1, List.of(new ScientificNativeProgram.PowerFactor(x, 2, 0))))) {
            assertUnknown(ScientificFormulaConditioning.analyze(unsupported, new double[][] {null}, LIMITS),
                    ScientificFormulaConditioning.Reason.UNSUPPORTED_OPERATION, 0, 0);
        }
    }

    @Test void doesNotCallAnOpaquePredictorOrTrustItsDisplayText() {
        var invoked = new AtomicBoolean();
        var opaque = new EquationModel("opaque", "x0", 1, row -> { invoked.set(true); return row[0]; });
        assertUnknown(ScientificFormulaConditioning.analyze(opaque, new double[][] {{2}}, LIMITS),
                ScientificFormulaConditioning.Reason.OPAQUE_MODEL, 0, 0);
        var opaqueFormula = ScientificFormula.input(0).withDirectEvaluator(row -> { invoked.set(true); return row[0]; }, 0);
        assertUnknown(ScientificFormulaConditioning.analyze(new EquationModel("opaque", "x0", 1, opaqueFormula),
                new double[][] {{2}}, LIMITS), ScientificFormulaConditioning.Reason.OPAQUE_MODEL, 0, 0);
        assertFalse(invoked.get());
        var actual = ScientificFormula.input(0).multiply(ScientificFormula.input(1));
        assertEquals(0.5 * Math.log10(3), score(ScientificFormulaConditioning.analyze(
                new EquationModel("portable", "deliberately different display", 3, actual),
                new double[][] {{2, 3}}, LIMITS)), 1e-14);
    }

    @Test void returnsUnknownForSingularAndNonfiniteIntermediatesWithoutAPartialScore() {
        var x = ScientificNativeProgram.input(0);
        for (double zero : new double[] {0.0, -0.0}) {
            assertUnknown(ScientificFormulaConditioning.analyze(x, new double[][] {{2}, {zero}}, LIMITS),
                    ScientificFormulaConditioning.Reason.SINGULAR_VALUE, 1, 2);
        }
        assertUnknown(ScientificFormulaConditioning.analyze(x.subtract(x), new double[][] {{2}}, LIMITS),
                ScientificFormulaConditioning.Reason.SINGULAR_VALUE, 0, 3);
        assertUnknown(ScientificFormulaConditioning.analyze(x.exp(), new double[][] {{-1000}}, LIMITS),
                ScientificFormulaConditioning.Reason.SINGULAR_VALUE, 0, 2);
        assertUnknown(ScientificFormulaConditioning.analyze(x.exp(), new double[][] {{1000}}, LIMITS),
                ScientificFormulaConditioning.Reason.NONFINITE_VALUE, 0, 2);
        assertUnknown(ScientificFormulaConditioning.analyze(x.sqrt(), new double[][] {{-1}}, LIMITS),
                ScientificFormulaConditioning.Reason.NONFINITE_VALUE, 0, 2);
        // A finite outer result does not legitimize a nonfinite intermediate.
        assertUnknown(ScientificFormulaConditioning.analyze(ScientificNativeProgram.literal(1).divide(x.exp()),
                new double[][] {{1000}}, LIMITS), ScientificFormulaConditioning.Reason.NONFINITE_VALUE, 0, 4);
    }

    @Test void enforcesLimitsBeforeSamplingAndRejectsMissingReferencedColumns() {
        var x = ScientificNativeProgram.input(0);
        assertUnknown(ScientificFormulaConditioning.analyze(x.add(x), new double[][] {null},
                new ScientificFormulaConditioning.Limits(2, 1)), ScientificFormulaConditioning.Reason.NODE_LIMIT, 0, 0);
        assertUnknown(ScientificFormulaConditioning.analyze(x, new double[2][],
                new ScientificFormulaConditioning.Limits(1, 1)), ScientificFormulaConditioning.Reason.SAMPLE_LIMIT, 0, 0);
        assertUnknown(ScientificFormulaConditioning.analyze(x, new double[0][], LIMITS),
                ScientificFormulaConditioning.Reason.EMPTY_SAMPLES, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> new ScientificFormulaConditioning.Limits(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new ScientificFormulaConditioning.Limits(1, 1_025));
        assertThrows(IllegalArgumentException.class, () -> ScientificFormulaConditioning.analyze(
                ScientificNativeProgram.input(1), new double[][] {{1}}, LIMITS));
        assertEquals(0, score(ScientificFormulaConditioning.analyze(x, new double[][] {{2, Double.NaN}}, LIMITS)));
    }

    @Test void preservesSourcePredictionBitsInputsAndNativeOperationOrder() {
        var x = ScientificNativeProgram.input(0);
        var y = ScientificNativeProgram.input(1);
        var z = ScientificNativeProgram.input(2);
        var left = x.add(y).add(z);
        var right = x.add(y.add(z));
        double[] row = {1e16, -1e16, 1};
        double[] original = row.clone();
        long leftBefore = Double.doubleToRawLongBits(left.applyAsDouble(row));
        long rightBefore = Double.doubleToRawLongBits(right.applyAsDouble(row));
        assertNotEquals(leftBefore, rightBefore);
        ScientificFormulaConditioning.analyze(left, new double[][] {row}, LIMITS);
        ScientificFormulaConditioning.analyze(right, new double[][] {row}, LIMITS);
        assertEquals(leftBefore, Double.doubleToRawLongBits(left.applyAsDouble(row)));
        assertEquals(rightBefore, Double.doubleToRawLongBits(right.applyAsDouble(row)));
        assertArrayEquals(original, row);
        var tree = left.tree();
        ScientificFormulaConditioning.analyze(left, new double[][] {{3, 4, 5}}, LIMITS);
        assertEquals(tree, left.tree());
    }

    private static void assertVariance(ScientificNativeProgram program, double[] row, double expectedVariance) {
        assertEquals(0.5 * Math.log10(expectedVariance),
                score(ScientificFormulaConditioning.analyze(program, new double[][] {row}, LIMITS)), 1e-14);
    }

    private static double score(ScientificFormulaConditioning.Result result) {
        assertEquals(ScientificFormulaConditioning.Status.ESTIMATED, result.status(), result::toString);
        assertEquals(ScientificFormulaConditioning.Reason.TREE_NOISE_MODEL, result.reason());
        return result.score().orElseThrow();
    }

    private static void assertUnknown(ScientificFormulaConditioning.Result result, ScientificFormulaConditioning.Reason reason,
            int completed, long work) {
        assertEquals(ScientificFormulaConditioning.Status.UNKNOWN, result.status());
        assertEquals(reason, result.reason());
        assertTrue(result.score().isEmpty());
        assertEquals(completed, result.completedSamples());
        assertEquals(work, result.evaluatedNodeEvents());
    }
}
