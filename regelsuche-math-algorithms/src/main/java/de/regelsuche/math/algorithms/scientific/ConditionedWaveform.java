package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/** One run's offset and stationary cosine tone, calibrated at a fixed angular frequency. */
public record ConditionedWaveform(double offset, SignalComponent.Tone tone) {
    public ConditionedWaveform {
        Objects.requireNonNull(tone, "tone");
        if (!Double.isFinite(offset)) throw new IllegalArgumentException("offset must be finite");
    }

    public double predict(double time) {
        return offset + tone.valueAt(time);
    }

    /**
     * Fits a single chronological prefix. Returns empty for an unresolved frequency, an
     * undersampled or rank-deficient phase design, or an unrepresentable fit.
     */
    public static Optional<ConditionedWaveform> fit(double angularFrequency, double[] times, double[] values,
            boolean fitOffset) {
        validate(times, values);
        return fitValidated(angularFrequency, times, values, fitOffset);
    }

    private static void validate(double[] times, double[] values) {
        if (times.length != values.length) throw new IllegalArgumentException("one response per time required");
        for (int i = 0; i < times.length; i++) {
            if (!Double.isFinite(times[i]) || !Double.isFinite(values[i]) || (i > 0 && times[i] <= times[i - 1])) {
                throw new IllegalArgumentException("expected increasing finite times and finite responses");
            }
        }
    }

    private static Optional<ConditionedWaveform> fitValidated(double angularFrequency, double[] times,
            double[] values, boolean fitOffset) {
        if (!(angularFrequency > 0) || !Double.isFinite(angularFrequency) || times.length < (fitOffset ? 3 : 2)) {
            return Optional.empty();
        }

        double[][] columns = new double[2][times.length];
        for (int i = 0; i < times.length; i++) {
            double phase = angularFrequency * (times[i] - times[0]);
            if (!Double.isFinite(phase)) return Optional.empty();
            columns[0][i] = Math.cos(phase);
            columns[1][i] = Math.sin(phase);
        }
        double cosineMean = fitOffset ? Arrays.stream(columns[0]).average().orElseThrow() : 0;
        double sineMean = fitOffset ? Arrays.stream(columns[1]).average().orElseThrow() : 0;
        double cc = 0;
        double ss = 0;
        double cs = 0;
        for (int i = 0; i < times.length; i++) {
            double c = columns[0][i] - cosineMean;
            double s = columns[1][i] - sineMean;
            cc += c * c;
            ss += s * s;
            cs += c * s;
        }
        // Even distinct timestamps can sample the same phase once per turn. Bound the
        // smallest squared singular value relative to the original unit-scale columns.
        if (cc * ss - cs * cs <= 1e-12 * times.length * (cc + ss)) return Optional.empty();
        double scale = Arrays.stream(values).map(Math::abs).max().orElseThrow();
        double[] normalized = values.clone();
        if (scale > 0) {
            for (int i = 0; i < normalized.length; i++) normalized[i] /= scale;
        }
        double mean = fitOffset ? Arrays.stream(normalized).average().orElseThrow() : 0;
        double[] slopes = CenteredLeastSquares.solve(columns, normalized, fitOffset);
        double offset = fitOffset ? (mean - slopes[0] * cosineMean - slopes[1] * sineMean) * scale : 0;
        double amplitude = Math.hypot(slopes[0], slopes[1]) * scale;
        if (!Double.isFinite(offset) || !Double.isFinite(amplitude)) return Optional.empty();
        var tone = new SignalComponent.Tone(angularFrequency, amplitude, Math.atan2(-slopes[1], slopes[0]), times[0]);
        return Optional.of(new ConditionedWaveform(offset, tone));
    }

    /**
     * Fits the frequency from the same run. Both endpoints of the specified angular-frequency
     * band are included. Local refinement is restricted to the neighbors of the best grid point.
     * A finer grid can resolve additional narrow minima at a higher computational cost.
     */
    public static Optional<ConditionedWaveform> fitFrequencyBand(double[] times, double[] values, boolean fitOffset,
            double minimumOmega, double maximumOmega, int gridIntervals) {
        if (!(minimumOmega > 0 && maximumOmega > minimumOmega) || !Double.isFinite(maximumOmega) || gridIntervals < 1) {
            throw new IllegalArgumentException("expected a positive finite frequency band and grid interval count");
        }
        validate(times, values);
        if (times.length < (fitOffset ? 4 : 3)) return Optional.empty();
        var range = Arrays.stream(values).summaryStatistics();
        if (range.getMin() == range.getMax()) return Optional.empty();

        // Scaling before scoring also keeps comparisons defined for very small or large observations.
        double scale = Math.max(Math.abs(range.getMin()), Math.abs(range.getMax()));
        double[] scaled = Arrays.stream(values).map(v -> v / scale).toArray();
        double step = (maximumOmega - minimumOmega) / gridIntervals;
        double bestOmega = Double.NaN;
        double bestError = Double.POSITIVE_INFINITY;
        for (long grid = 0; grid <= gridIntervals; grid++) {
            double omega = grid == gridIntervals ? maximumOmega : minimumOmega + grid * step;
            double error = squaredError(omega, times, scaled, fitOffset);
            if (error < bestError) {
                bestOmega = omega;
                bestError = error;
            }
        }
        if (!Double.isFinite(bestOmega)) return Optional.empty();
        double low = Math.max(minimumOmega, bestOmega - step);
        double high = Math.min(maximumOmega, bestOmega + step);
        for (int i = 0; i < 40; i++) {
            double left = low + (high - low) / 3;
            double right = high - (high - low) / 3;
            if (squaredError(left, times, scaled, fitOffset) <= squaredError(right, times, scaled, fitOffset)) high = right;
            else low = left;
        }
        double refined = low + (high - low) / 2;
        if (squaredError(refined, times, scaled, fitOffset) < bestError) bestOmega = refined;
        return fitValidated(bestOmega, times, values, fitOffset);
    }

    private static double squaredError(double omega, double[] times, double[] values, boolean fitOffset) {
        var model = fitValidated(omega, times, values, fitOffset);
        if (model.isEmpty()) return Double.POSITIVE_INFINITY;
        double squared = 0;
        for (int i = 0; i < times.length; i++) {
            double residual = model.get().predict(times[i]) - values[i];
            squared += residual * residual;
        }
        return squared;
    }
}
