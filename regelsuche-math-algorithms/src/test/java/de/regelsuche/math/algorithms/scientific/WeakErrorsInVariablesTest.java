package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WeakErrorsInVariablesTest {
    @Test void propagatesTargetAndFeatureNoiseWithSharedObservationCorrelations() {
        var first = new WeakErrorsInVariables.Row(new double[] {2}, 6, List.of(
                new WeakErrorsInVariables.Sensitivity(0, 1, new double[] {2}),
                new WeakErrorsInVariables.Sensitivity(1, -1, new double[] {0})));
        var second = new WeakErrorsInVariables.Row(new double[] {1}, 3, List.of(
                new WeakErrorsInVariables.Sensitivity(0, 2, new double[] {-1})));
        var problem = new WeakErrorsInVariables.Problem(List.of(first, second), new double[] {.25, 1});
        var zero = WeakErrorsInVariables.covariance(problem, new double[] {0});
        var fitted = WeakErrorsInVariables.covariance(problem, new double[] {3});
        assertEquals(1.25, zero.matrix()[0][0], 1e-14);
        assertEquals(.5, zero.matrix()[0][1], 1e-14);
        assertEquals(7.25, fitted.matrix()[0][0], 1e-14);
        assertEquals(-6.25, fitted.matrix()[0][1], 1e-14);
        assertEquals(6.25, fitted.matrix()[1][1], 1e-14);
        assertTrue(fitted.maximumCorrelation() > .9);
        fitted.matrix()[0][0] = 100;
        assertEquals(7.25, fitted.matrix()[0][0]);
        var result = WeakErrorsInVariables.fit(problem, WeakErrorsInVariables.Options.defaults());
        assertArrayEquals(new double[] {3}, result.estimate().orElseThrow().coefficients(), 1e-12);
    }

    @Test void handlesZeroNoiseSingularCovarianceAndUnidentifiableDesignSeparately() {
        var rows = List.of(row(1, 2, 0), row(2, 4, 0));
        var noiseless = WeakErrorsInVariables.fit(new WeakErrorsInVariables.Problem(rows, new double[] {0}),
                WeakErrorsInVariables.Options.defaults());
        assertEquals(WeakErrorsInVariables.Status.ZERO_NOISE, noiseless.status());
        assertArrayEquals(new double[] {2}, noiseless.estimate().orElseThrow().coefficients(), 1e-12);
        var singular = WeakErrorsInVariables.fit(new WeakErrorsInVariables.Problem(rows, new double[] {1}),
                WeakErrorsInVariables.Options.defaults());
        assertTrue(singular.estimate().isPresent());
        assertTrue(singular.diagnostics().diagonalRegularization() > 0);
        assertEquals(1, singular.diagnostics().maximumCorrelation(), 1e-14);
        var missing = new WeakErrorsInVariables.Problem(List.of(row(0, 2, 0), row(0, 4, 0)), new double[] {1});
        assertEquals(WeakErrorsInVariables.Status.UNIDENTIFIABLE,
                WeakErrorsInVariables.fit(missing, WeakErrorsInVariables.Options.defaults()).status());
    }

    @Test void reportsLimitsAndUsesVarianceToDownweightAnUnreliableEquation() {
        var problem = new WeakErrorsInVariables.Problem(List.of(row(1, 2, 0), row(1, 20, 1)),
                new double[] {1e-6, 100});
        var result = WeakErrorsInVariables.fit(problem, WeakErrorsInVariables.Options.defaults());
        assertEquals(2, result.estimate().orElseThrow().coefficients()[0], 1e-5);
        var tiny = new WeakErrorsInVariables.Options(2, 1, 4, 100, 1e-8, 1e-8);
        assertEquals(WeakErrorsInVariables.Status.RESOURCE_LIMIT, WeakErrorsInVariables.fit(problem, tiny).status());
    }

    @Test void fullCovarianceChangesTheEstimateComparedWithDiagonalWeighting() {
        var first = row(1, 2, 0);
        var second = new WeakErrorsInVariables.Row(new double[] {1}, 8, List.of(
                new WeakErrorsInVariables.Sensitivity(0, .5, new double[] {0}),
                new WeakErrorsInVariables.Sensitivity(1, Math.sqrt(3.75), new double[] {0})));
        var result = WeakErrorsInVariables.fit(new WeakErrorsInVariables.Problem(List.of(first, second), new double[] {1, 1}),
                WeakErrorsInVariables.Options.defaults());
        // Analytic GLS for C={{1,.5},{.5,4}} gives 2.75; diagonal weighting gives 3.2.
        assertEquals(2.75, result.estimate().orElseThrow().coefficients()[0], 1e-7);
    }

    @Test void recomputesFeatureNoiseAtTheChangingCoefficientInsteadOfFreezingAnOlsWeight() {
        var first = new WeakErrorsInVariables.Row(new double[] {1}, 2, List.of(
                new WeakErrorsInVariables.Sensitivity(0, 1, new double[] {.05})));
        var second = new WeakErrorsInVariables.Row(new double[] {1}, 20, List.of(
                new WeakErrorsInVariables.Sensitivity(1, 1, new double[] {.3})));
        var result = WeakErrorsInVariables.fit(new WeakErrorsInVariables.Problem(List.of(first, second), new double[] {.001, 100}),
                WeakErrorsInVariables.Options.defaults());
        assertEquals(2, result.estimate().orElseThrow().coefficients()[0], .002);
        assertTrue(result.diagnostics().iterations() >= 3);
        assertTrue(result.diagnostics().relativeCoefficientChange() <= result.limits().coefficientTolerance());
    }

    @Test void finiteInputWithUnrepresentableCovarianceReportsNumericalFailure() {
        var huge = new WeakErrorsInVariables.Row(new double[] {1}, 2, List.of(
                new WeakErrorsInVariables.Sensitivity(0, 1e200, new double[] {0})));
        var result = WeakErrorsInVariables.fit(new WeakErrorsInVariables.Problem(List.of(huge), new double[] {1}),
                WeakErrorsInVariables.Options.defaults());
        assertEquals(WeakErrorsInVariables.Status.NUMERICAL_FAILURE, result.status());
        assertTrue(result.estimate().isEmpty());
    }

    private static WeakErrorsInVariables.Row row(double feature, double target, int observation) {
        return new WeakErrorsInVariables.Row(new double[] {feature}, target,
                List.of(new WeakErrorsInVariables.Sensitivity(observation, 1, new double[] {0})));
    }
}
