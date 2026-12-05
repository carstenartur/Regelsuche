package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;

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
}
