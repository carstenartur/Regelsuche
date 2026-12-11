package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Bounded compact polynomial and windowed Fourier test functions for weak acceleration balances. */
public final class WeakTestFunctions {
    private WeakTestFunctions() {}

    public enum Family { POLYNOMIAL, COSINE, SINE }

    /** Spectral frequencies count cycles across a window; the compact envelope has zero endpoint value and slope. */
    public record Function(Family family, int frequency) {
        public Function {
            Objects.requireNonNull(family);
            if (family == Family.POLYNOMIAL ? frequency != 0 : frequency < 1 || frequency > 16)
                throw new IllegalArgumentException("polynomial frequency zero or spectral frequency one to 16 required");
        }
        public static Function polynomial() { return new Function(Family.POLYNOMIAL, 0); }
    }

    /** Coefficients of the position moment and signed trapezoidal feature moment. */
    public record Weights(double[] target, double[] feature, double positionNoiseGain) {
        public Weights {
            target = target.clone();
            feature = feature.clone();
            if (target.length != feature.length || target.length < 3 || !finite(target) || !finite(feature)
                    || !Double.isFinite(positionNoiseGain) || positionNoiseGain < 0)
                throw new IllegalArgumentException("invalid weak weights");
        }
        @Override public double[] target() { return target.clone(); }
        @Override public double[] feature() { return feature.clone(); }
    }

    /** Fixed fitting-independent family. This is not a multitaper or data-adaptive frequency estimator. */
    public static List<Function> spectralFamily(int maximumFrequency) {
        if (maximumFrequency < 0 || maximumFrequency > 16) throw new IllegalArgumentException("frequency limit zero to 16 required");
        var result = new ArrayList<Function>();
        result.add(Function.polynomial());
        for (int k = 1; k <= maximumFrequency; k++) {
            result.add(new Function(Family.COSINE, k));
            result.add(new Function(Family.SINE, k));
        }
        return List.copyOf(result);
    }

    /**
     * Discrete integration by parts on a nonuniform mesh. Signed functions are normalized by
     * their discrete absolute area, so a nearly zero signed integral cannot amplify the row.
     */
    public static Weights weights(double[] times, Function function) {
        Objects.requireNonNull(function);
        if (times.length < 3 || times.length > 1024 || times.length < 2 * function.frequency + 3)
            throw new IllegalArgumentException("three to 1024 samples resolving the requested frequency required");
        for (int i = 0; i < times.length; i++) if (!Double.isFinite(times[i]) || i > 0 && times[i] <= times[i - 1])
            throw new IllegalArgumentException("finite increasing times required");
        double span = times[times.length - 1] - times[0];
        if (!Double.isFinite(span)) throw new ArithmeticException("nonfinite window span");
        double[] phi = new double[times.length], target = new double[times.length], feature = new double[times.length];
        for (int k = 1; k < times.length - 1; k++) {
            double u = (times[k] - times[0]) / span;
            double envelope = 16 * u * u * (1 - u) * (1 - u);
            double phase = 2 * Math.PI * function.frequency * u;
            phi[k] = envelope * switch (function.family) {
                case POLYNOMIAL -> 1;
                case COSINE -> Math.cos(phase);
                case SINE -> Math.sin(phase);
            };
        }
        double area = 0;
        for (int k = 0; k < times.length - 1; k++) {
            double dt = times[k + 1] - times[k];
            double slope = (phi[k + 1] - phi[k]) / dt;
            target[k] += slope;
            target[k + 1] -= slope;
            feature[k] += .5 * dt * phi[k];
            feature[k + 1] += .5 * dt * phi[k + 1];
            area += .5 * dt * (Math.abs(phi[k]) + Math.abs(phi[k + 1]));
        }
        if (!(area > 0) || !Double.isFinite(area)) throw new ArithmeticException("unrepresentable weak window area");
        double gain = 0;
        for (int k = 0; k < times.length; k++) {
            double original = target[k];
            target[k] /= area;
            feature[k] /= area;
            if (original != 0 && Math.abs(target[k]) < Double.MIN_NORMAL)
                throw new ArithmeticException("weak target weight underflow");
            gain = Math.hypot(gain, target[k]);
        }
        if (!finite(target) || !finite(feature) || !Double.isFinite(gain))
            throw new ArithmeticException("nonfinite weak weights");
        return new Weights(target, feature, gain);
    }

    public static WeakPositionBalance.Row row(double[] times, double[] positions, double[][] features, Function function) {
        if (positions.length != times.length || features.length != times.length || features.length == 0
                || features[0].length < 1 || features[0].length > 128 || !finite(positions))
            throw new IllegalArgumentException("matching finite positions and features required");
        var weights = weights(times, function);
        int terms = features[0].length;
        double[] averaged = new double[terms];
        double target = 0, span = times[times.length - 1] - times[0];
        for (int k = 0; k < times.length; k++) {
            if (features[k].length != terms || !finite(features[k])) throw new IllegalArgumentException("finite rectangular features required");
            double u = (times[k] - times[0]) / span;
            double residual = Math.fma(-u, positions[positions.length - 1] - positions[0], positions[k] - positions[0]);
            target += weights.target[k] * residual;
            for (int c = 0; c < terms; c++) averaged[c] += weights.feature[k] * features[k][c];
        }
        if (!Double.isFinite(target) || !finite(averaged)) throw new ArithmeticException("nonfinite weak row");
        return new WeakPositionBalance.Row(averaged, target, weights.positionNoiseGain);
    }

    private static boolean finite(double[] values) { return Arrays.stream(values).allMatch(Double::isFinite); }
}
