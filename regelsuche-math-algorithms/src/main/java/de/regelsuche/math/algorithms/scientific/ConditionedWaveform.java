package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.function.DoubleUnaryOperator;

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
        double omega = minimize(minimumOmega, maximumOmega, gridIntervals, Double.NaN,
                frequency -> squaredError(frequency, times, scaled, fitOffset));
        return fitValidated(omega, times, values, fitOffset);
    }

    /**
     * Profiles phase, amplitude and offset at each frequency. The penalty is measured in
     * caller-supplied prior standard deviations; the data term uses the larger of observation
     * resolution and the free fit's residual standard error. Frequencies are angular.
     */
    public static Optional<ConditionedWaveform> fitWithPrior(double[] times, double[] values, boolean fitOffset,
            double minimumOmega, double maximumOmega, int gridIntervals, double priorOmega, double priorDeviation,
            double observationResolution) {
        if (!Double.isFinite(priorOmega) || priorOmega < minimumOmega || priorOmega > maximumOmega
                || !Double.isFinite(priorDeviation) || priorDeviation <= 0
                || !Double.isFinite(observationResolution) || observationResolution <= 0) {
            throw new IllegalArgumentException("expected an in-band prior and positive finite uncertainties");
        }
        var free = fitFrequencyBand(times, values, fitOffset, minimumOmega, maximumOmega, gridIntervals);
        if (free.isEmpty() || times.length <= (fitOffset ? 4 : 3)) {
            return fitValidated(priorOmega, times, values, fitOffset);
        }
        double scale = Arrays.stream(values).map(Math::abs).max().orElseThrow();
        double[] scaled = Arrays.stream(values).map(value -> value / scale).toArray();
        DoubleUnaryOperator residual = omega -> squaredError(omega, times, scaled, fitOffset);
        double freeOmega = free.get().tone().angularFrequency();
        int degrees = times.length - (fitOffset ? 4 : 3);
        double noise = Math.max(observationResolution / scale, Math.max(Math.ulp(1.0),
                Math.sqrt(residual.applyAsDouble(freeOmega) / degrees)));
        DoubleUnaryOperator loss = omega -> {
            double penalty = (omega - priorOmega) / priorDeviation;
            double normalizedError = Math.sqrt(residual.applyAsDouble(omega)) / noise;
            return Math.hypot(normalizedError, penalty);
        };
        double seed = loss.applyAsDouble(freeOmega) < loss.applyAsDouble(priorOmega) ? freeOmega : priorOmega;
        double omega = minimize(minimumOmega, maximumOmega, gridIntervals, seed, loss);
        return fitValidated(omega, times, values, fitOffset);
    }

    private static double minimize(double minimumOmega, double maximumOmega, int gridIntervals,
            double seed, DoubleUnaryOperator loss) {
        double step = (maximumOmega - minimumOmega) / gridIntervals;
        double bestOmega = seed;
        double bestError = Double.isFinite(seed) ? loss.applyAsDouble(seed) : Double.POSITIVE_INFINITY;
        if (!Double.isFinite(bestError)) bestError = Double.POSITIVE_INFINITY;
        for (long grid = 0; grid <= gridIntervals; grid++) {
            double omega = grid == gridIntervals ? maximumOmega : minimumOmega + grid * step;
            double error = loss.applyAsDouble(omega);
            if (error < bestError) {
                bestOmega = omega;
                bestError = error;
            }
        }
        if (!Double.isFinite(bestError)) return Double.NaN;
        double low = Math.max(minimumOmega, bestOmega - step);
        double high = Math.min(maximumOmega, bestOmega + step);
        for (int i = 0; i < 40; i++) {
            double left = low + (high - low) / 3;
            double right = high - (high - low) / 3;
            if (loss.applyAsDouble(left) <= loss.applyAsDouble(right)) high = right;
            else low = left;
        }
        double refined = low + (high - low) / 2;
        return loss.applyAsDouble(refined) < bestError ? refined : bestOmega;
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
