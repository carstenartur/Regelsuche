package de.regelsuche.math.algorithms.scientific;

/** A nonzero reduced rational relation with a small signed numerator and positive denominator. */
record SmallRatio(int numerator, int denominator) {
    private static final int LIMIT = 12;

    /** Returns the closest admissible fraction within the relative tolerance, or null. */
    static SmallRatio near(double ratio, double tolerance) {
        if (!Double.isFinite(ratio) || ratio == 0) return null;
        SmallRatio best = null;
        double bestError = Double.POSITIVE_INFINITY;
        for (int denominator = 1; denominator <= LIMIT; denominator++) {
            double rounded = Math.rint(ratio * denominator);
            if (rounded == 0 || Math.abs(rounded) > LIMIT) continue;
            double error = Math.abs(rounded / denominator - ratio) / Math.abs(ratio);
            if (error <= tolerance && error < bestError) {
                // Smaller denominators occur first, so ties retain the reduced fraction.
                best = new SmallRatio((int) rounded, denominator);
                bestError = error;
            }
        }
        return best;
    }

    double value() {
        return (double) numerator / denominator;
    }

    String expression() {
        return denominator == 1 ? Integer.toString(numerator) : "(" + numerator + "/" + denominator + ")";
    }
}
