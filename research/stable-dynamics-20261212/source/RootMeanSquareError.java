package de.regelsuche.math.algorithms.numeric;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/** Root-mean-square prediction error without first squaring unscaled residuals. */
public final class RootMeanSquareError {
    private RootMeanSquareError() {}

    /**
     * Scores a nonempty common suffix in the original response units. Nonfinite
     * values in the scored suffix produce positive infinity; an excluded prefix
     * does not participate. Arrays are neither copied nor modified.
     *
     * The largest residual supplies the common scale. This preserves a small
     * residual even when another perfectly predicted observation is enormous.
     * If subtraction itself overflows, all residuals are formed at half scale
     * before normalization, and the final RMS restores that factor. Scores in
     * the upper half of the floating-point range use an exact squared-sum check
     * and high-precision square root to avoid a spurious final overflow.
     */
    public static double compute(double[] observed, double[] predicted, int fromIndex) {
        Objects.requireNonNull(observed, "observed");
        Objects.requireNonNull(predicted, "predicted");
        if (observed.length != predicted.length || fromIndex < 0 || fromIndex >= observed.length) {
            throw new IllegalArgumentException("matching arrays and a nonempty scored suffix required");
        }
        double scale = 0;
        double halfScale = 0;
        for (int i = fromIndex; i < observed.length; i++) {
            if (!Double.isFinite(observed[i]) || !Double.isFinite(predicted[i])) {
                return Double.POSITIVE_INFINITY;
            }
            double residual = observed[i] - predicted[i];
            if (Double.isFinite(residual)) {
                scale = Math.max(scale, Math.abs(residual));
            } else {
                halfScale = Math.max(halfScale, Math.abs(.5 * observed[i] - .5 * predicted[i]));
            }
        }
        boolean halved = halfScale > 0;
        if (halved) scale = halfScale;
        if (scale == 0) return 0;
        double sum = 0;
        double correction = 0;
        for (int i = fromIndex; i < observed.length; i++) {
            double residual = halved ? .5 * observed[i] - .5 * predicted[i] : observed[i] - predicted[i];
            double normalized = residual / scale;
            double adjusted = normalized * normalized - correction;
            double next = sum + adjusted;
            correction = (next - sum) - adjusted;
            sum = next;
        }
        double rms = scale * Math.sqrt(sum / (observed.length - fromIndex));
        double result = halved ? Math.scalb(rms, 1) : rms;
        return result >= Math.scalb(Double.MAX_VALUE, -1)
                ? boundaryScore(observed, predicted, fromIndex) : result;
    }

    private static double boundaryScore(double[] observed, double[] predicted, int fromIndex) {
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = fromIndex; i < observed.length; i++) {
            // Construct from exact binary doubles, not their short decimal spellings.
            BigDecimal residual = new BigDecimal(observed[i]).subtract(new BigDecimal(predicted[i]));
            sum = sum.add(residual.multiply(residual));
        }
        BigDecimal count = BigDecimal.valueOf(observed.length - fromIndex);
        BigDecimal overflowMidpoint = new BigDecimal(Double.MAX_VALUE)
                .add(new BigDecimal(Math.scalb(Math.ulp(Double.MAX_VALUE), -1)));
        if (sum.compareTo(overflowMidpoint.multiply(overflowMidpoint).multiply(count)) >= 0) {
            return Double.POSITIVE_INFINITY;
        }
        var precision = new MathContext(80, RoundingMode.HALF_EVEN);
        double rounded = sum.divide(count, precision).sqrt(precision).doubleValue();
        // The exact squared comparison has proved that nearest-double rounding
        // is finite. Guard the final high-precision conversion at that boundary.
        return Double.isInfinite(rounded) ? Double.MAX_VALUE : rounded;
    }
}
