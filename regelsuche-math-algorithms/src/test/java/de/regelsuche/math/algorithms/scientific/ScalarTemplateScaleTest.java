package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ScalarTemplateScaleTest {
    @Test void constantsRetainEveryFiniteNonzeroCoefficientInTheExpressionAndPredictor() {
        for (double value : new double[] {Double.MIN_VALUE, -Double.MIN_VALUE, 1e-250, -1e-250,
                1e-12, Math.nextDown(1.0), 1.0 + 0x1p-31, Double.MAX_VALUE, -Double.MAX_VALUE}) {
            var samples = List.of(new ScalarTemplateRegression.Sample(3, 0, value),
                    new ScalarTemplateRegression.Sample(17, 1, value));
            var fit = fitted(samples, 2, "constant");
            assertEquals(value, Double.parseDouble(fit.expression()), () -> "emitted coefficient " + value);
            assertEquals(value, fit.evaluator().applyAsDouble(7), () -> "numerical coefficient " + value);
            assertEquals(value, Double.parseDouble(ScalarTemplateRegression.format(value)));
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {1e-250, 1, 1e250})
    void affinePredictionsAndOriginalSupportPositionsSurviveTargetUnitChanges(double unit) {
        var samples = samples(unit, new double[] {0, 1, 2, 3}, new double[] {3, 5, 7, 9});
        var fit = fitted(samples, samples.size(), "affine");
        assertEquals(samples, fit.supportingSamples());
        assertEquals(13, fit.evaluator().applyAsDouble(5) / unit, 1e-13);
        assertEquals(fit.evaluator().applyAsDouble(5), fit.bindColumn(1).applyAsDouble(new double[] {-9, 5}));
    }

    @ParameterizedTest
    @ValueSource(doubles = {1e-250, 1, 1e250})
    void relativeSupportKeepsTheSameInliersAndRejectsAnOutlier(double unit) {
        var samples = samples(unit, new double[] {1, 2, 3, 4}, new double[] {2, 20, 6, 8});
        var fit = fitted(samples, 3, "scale");
        assertEquals(List.of(samples.get(0), samples.get(2), samples.get(3)), fit.supportingSamples());
        assertEquals(10, fit.evaluator().applyAsDouble(5) / unit, 1e-13);
        assertTrue(ScalarTemplateRegression.fit(samples, 4).stream()
                .noneMatch(candidate -> candidate.templateName().equals("constant")));
    }

    @ParameterizedTest
    @ValueSource(doubles = {1e-250, 1, 1e250})
    void smallRelativeResidualsRemainSupportAtEveryTargetScale(double unit) {
        var samples = samples(unit, new double[] {1, 2, 3, 4},
                new double[] {2, 4 * (1 + 1e-10), 6 * (1 - 1e-10), 8});
        var fit = fitted(samples, samples.size(), "scale");
        assertEquals(samples, fit.supportingSamples());
        assertEquals(10, fit.evaluator().applyAsDouble(5) / unit, 1e-13);
    }

    @ParameterizedTest
    @ValueSource(ints = {-800, 0, 800})
    void polynomialsPublishEveryNonzeroTermAtSmallAndLargeScales(int exponent) {
        double unit = Math.scalb(1.0, exponent);
        var samples = samples(unit, new double[] {-1, 0, 1, 2, 3}, new double[] {2, 3, 6, 11, 18});
        var fit = fitted(samples, samples.size(), "polynomial-degree-2");
        assertEquals(27, fit.evaluator().applyAsDouble(4) / unit);
        assertEquals(samples, fit.supportingSamples());
        if (exponent != 0) {
            assertEquals(Double.toString(unit) + " * x^2 + " + Double.toString(2 * unit)
                    + " * x + " + Double.toString(3 * unit), fit.expression());
        }
    }

    @Test void polynomialResidualDescribesThePublishedExpandedEvaluationOrder() {
        var samples = new ArrayList<ScalarTemplateRegression.Sample>();
        for (int i = -1; i <= 2; i++) {
            samples.add(new ScalarTemplateRegression.Sample(i + 1, i, Math.pow(i - 1000.0, 3)));
        }
        double x = 1000.00001;
        double horner = ((x - 3000) * x + 3000000) * x - 1000000000;
        double expanded = Math.pow(x, 3) - 3000 * Math.pow(x, 2) + 3000000 * x - 1000000000;
        assertTrue(expanded != horner);
        samples.add(new ScalarTemplateRegression.Sample(29, x, horner));
        var fit = fitted(samples, samples.size(), "polynomial-degree-3");
        assertEquals("x^3 - 3000 * x^2 + 3000000 * x - 1000000000", fit.expression());
        assertEquals(expanded, fit.evaluator().applyAsDouble(x));
        assertEquals(Math.abs(expanded - horner), fit.maxResidual());
    }

    @ParameterizedTest
    @ValueSource(ints = {-800, 0, 800})
    void reciprocalSupportRetainsTinyAmplitudesAndFinitePointsNearTheTruePole(int exponent) {
        double unit = Math.scalb(1.0, exponent);
        double nearPole = -1 + 0x1p-40;
        var samples = samples(unit, new double[] {1, 2, 5, 11, nearPole},
                new double[] {3, 2, 1, .5, 6 * 0x1p40});
        var fit = fitted(samples, samples.size(), "rational-reciprocal-shift");
        assertEquals(samples, fit.supportingSamples());
        assertEquals(6 * 0x1p40, fit.evaluator().applyAsDouble(nearPole) / unit);
        assertFalse(Double.isFinite(fit.evaluator().applyAsDouble(-1)));
        assertEquals(-6, fit.evaluator().applyAsDouble(-2) / unit);
    }

    @Test void geometricSequencesRetainTheirSmallPositiveAmplitude() {
        double unit = 0x1p-800;
        var samples = samples(unit, new double[] {0, 1, 2, 3}, new double[] {2, 6, 18, 54});
        var fit = fitted(samples, samples.size(), "geometric-sequence");
        assertEquals(162, fit.evaluator().applyAsDouble(4) / unit);
        assertEquals(samples, fit.supportingSamples());
    }

    @Test void aSmallNonzeroInputCanAnchorAScaleTemplate() {
        var samples = samples(1, new double[] {1e-12, 2e-12, 3e-12}, new double[] {2e-12, 4e-12, 6e-12});
        var fit = fitted(samples, samples.size(), "scale");
        assertEquals(8, fit.evaluator().applyAsDouble(4));
    }

    @Test void zeroResponsesRemainExactlyZero() {
        var samples = samples(1, new double[] {-1, 0, 1}, new double[] {0, 0, 0});
        var fit = fitted(samples, samples.size(), "constant");
        assertEquals("0", fit.expression());
        assertEquals(0, fit.evaluator().applyAsDouble(7));
        assertEquals(samples, fit.supportingSamples());
    }

    private static List<ScalarTemplateRegression.Sample> samples(double unit, double[] x, double[] y) {
        var result = new ArrayList<ScalarTemplateRegression.Sample>();
        for (int i = 0; i < x.length; i++) {
            result.add(new ScalarTemplateRegression.Sample(10 + 3 * i, x[i], y[i] * unit));
        }
        return result;
    }

    private static ScalarTemplateRegression.Fit fitted(List<ScalarTemplateRegression.Sample> samples,
            int minimumSupport, String family) {
        return ScalarTemplateRegression.fit(samples, minimumSupport).stream()
                .filter(fit -> fit.templateName().equals(family)).findFirst()
                .orElseThrow(() -> new AssertionError("Missing template " + family));
    }
}
