package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;

/** Immutable finite coordinate bounds, independent of any optimizer or dynamical model. */
public record BoxBounds(double[] lower, double[] upper) {
    public BoxBounds {
        lower = lower.clone();
        upper = upper.clone();
        if (lower.length != upper.length || lower.length > 128)
            throw new IllegalArgumentException("matching bounded coordinates required");
        for (int i = 0; i < lower.length; i++)
            if (!Double.isFinite(lower[i]) || !Double.isFinite(upper[i]) || lower[i] > upper[i])
                throw new IllegalArgumentException("ordered finite coordinate bounds required");
    }
    @Override public double[] lower() { return lower.clone(); }
    @Override public double[] upper() { return upper.clone(); }
    public static BoxBounds uniform(int dimension, double lower, double upper) {
        if (dimension < 0 || dimension > 128) throw new IllegalArgumentException("bounded dimension required");
        double[] lo = new double[dimension], hi = new double[dimension];
        Arrays.fill(lo, lower);
        Arrays.fill(hi, upper);
        return new BoxBounds(lo, hi);
    }
}
