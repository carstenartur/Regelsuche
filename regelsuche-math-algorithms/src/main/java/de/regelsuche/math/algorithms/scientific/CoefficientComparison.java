package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.Optional;

/**
 * Held-out comparison of a proposed coefficient restriction and the fit which generated it.
 * Both models have predictions on both validation sets. A flag is true if the restricted
 * fit's mean increase in squared error lies within one estimated standard error of the paired
 * differences on that set. This descriptive check can also pass for a better restricted fit.
 */
public record CoefficientComparison(RankedEquation unrestricted, RankedEquation restricted,
                                    boolean withinInteriorStandardError, boolean withinEdgeStandardError) {
    public CoefficientComparison {
        Objects.requireNonNull(unrestricted, "unrestricted");
        Objects.requireNonNull(restricted, "restricted");
    }

    /** Whether the restricted fit meets the paired error criterion on both validation sets. */
    public boolean withinOneStandardError() {
        return withinInteriorStandardError && withinEdgeStandardError;
    }

    /**
     * Chooses a measurement from the caller's feasible coordinates for this particular model pair.
     * The nonnegative absolute error is a bound on the discrepancy in target units. It can include
     * instrument uncertainty and the prediction tolerance allowed for the application. It is not a
     * standard deviation. Coordinates must have the same columns and units as the discovery input.
     * The caller controls feasibility, including whether repeated measurements are allowed.
     *
     * @return the first feasible point maximizing half the prediction gap minus the bound, or empty
     *         if the predictions are indistinguishable at every candidate
     */
    public Optional<CoefficientMeasurement> designMeasurement(double[][] feasibleInputs, double absoluteError) {
        CoefficientMeasurement.checkError(absoluteError);
        return CoefficientMeasurement.choose(this, feasibleInputs, ignored -> absoluteError);
    }

    /**
     * Uses an individual absolute error bound for each feasible coordinate, in the same order.
     * A point is eligible when both forecasts are finite, their gap exceeds the rounding guard
     * and the two closed error intervals are disjoint. Equal margins retain input order.
     */
    public Optional<CoefficientMeasurement> designMeasurement(double[][] feasibleInputs, double[] absoluteErrors) {
        Objects.requireNonNull(feasibleInputs, "feasibleInputs");
        Objects.requireNonNull(absoluteErrors, "absoluteErrors");
        if (feasibleInputs.length != absoluteErrors.length) {
            throw new IllegalArgumentException("one absolute error bound is required per feasible point");
        }
        return CoefficientMeasurement.choose(this, feasibleInputs, index -> absoluteErrors[index]);
    }
}
