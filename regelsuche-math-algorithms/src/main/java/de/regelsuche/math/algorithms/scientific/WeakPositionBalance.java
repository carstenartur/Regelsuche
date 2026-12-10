package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;

/** Compact weak acceleration balances using observed positions and force features. */
public final class WeakPositionBalance {
    private WeakPositionBalance() {}

    /**
     * A linear acceleration equation. The noise gain assumes independent, equal-variance
     * position noise; it does not include uncertainty in the force features.
     */
    public record Row(double[] averagedFeatures, double accelerationMoment, double positionNoiseGain) {
        public Row {
            averagedFeatures = averagedFeatures.clone();
            if (averagedFeatures.length == 0 || averagedFeatures.length > 128
                    || !Arrays.stream(averagedFeatures).allMatch(Double::isFinite)
                    || !Double.isFinite(accelerationMoment) || !Double.isFinite(positionNoiseGain)
                    || positionNoiseGain < 0) throw new IllegalArgumentException("invalid weak balance row");
        }
        @Override public double[] averagedFeatures() { return averagedFeatures.clone(); }
    }

    /**
     * Integrates against phi(u)=16*u^2*(1-u)^2 on a complete window. The left side
     * integrates the piecewise linear positions by parts; force features use the
     * trapezoidal rule. Neither observed velocities nor numerical second derivatives
     * are required. At least three finite, strictly increasing sample times are needed.
     */
    public static Row fitRow(double[] times, double[] positions, double[][] features) {
        int n = times.length;
        int terms = validate(times, positions, features);
        double span = times[n - 1] - times[0];
        requireFinite(span);
        double[] phi = new double[n], weights = new double[n], quadrature = new double[n];
        for (int i = 1; i < n - 1; i++) {
            double u = (times[i] - times[0]) / span;
            double product = u * (1 - u);
            phi[i] = 16 * product * product;
            if (!(phi[i] > 0)) throw new ArithmeticException("unrepresentable interior test-function value");
        }
        for (int i = 0; i < n - 1; i++) {
            double interval = times[i + 1] - times[i];
            double slope = (phi[i + 1] - phi[i]) / interval;
            requireFinite(slope);
            weights[i] += slope;
            weights[i + 1] -= slope;
            quadrature[i] += .5 * interval * phi[i];
            quadrature[i + 1] += .5 * interval * phi[i + 1];
        }
        var areaSum = new Sum();
        for (double value : quadrature) areaSum.add(value);
        double area = areaSum.value;
        if (!(area > 0) || !Double.isFinite(area)) throw new ArithmeticException("unrepresentable weak window area");

        // Removing the endpoint affine trend improves translation/drift conditioning.
        // It has zero continuous and discrete weak acceleration moment.
        double displacement = positions[n - 1] - positions[0];
        requireFinite(displacement);
        var target = new Sum();
        var normalizedArea = new Sum();
        double gain = 0;
        for (int i = 0; i < n; i++) {
            double originalWeight = weights[i];
            weights[i] /= area;
            if (originalWeight != 0 && Math.abs(weights[i]) < Double.MIN_NORMAL)
                throw new ArithmeticException("weak position weight underflow");
            quadrature[i] /= area;
            requireFinite(weights[i]);
            double u = (times[i] - times[0]) / span;
            double residual = Math.fma(-u, displacement, positions[i] - positions[0]);
            target.add(weights[i] * residual);
            gain = Math.hypot(gain, weights[i]);
            normalizedArea.add(quadrature[i]);
        }
        double[] averaged = new double[terms];
        for (int c = 0; c < terms; c++) {
            double scale = 0;
            for (double[] feature : features) scale = Math.max(scale, Math.abs(feature[c]));
            if (scale == 0) continue;
            var sum = new Sum();
            for (int i = 0; i < n; i++) sum.add(quadrature[i] * (features[i][c] / scale));
            // A convex mean lies inside the observed range, even near Double.MAX_VALUE.
            averaged[c] = scale * Math.max(-1, Math.min(1, sum.value / normalizedArea.value));
        }
        requireFinite(target.value);
        requireFinite(gain);
        return new Row(averaged, target.value, gain);
    }

    private static int validate(double[] times, double[] positions, double[][] features) {
        int n = times.length;
        if (n < 3 || n > 1024 || positions.length != n || features.length != n
                || features[0].length == 0 || features[0].length > 128)
            throw new IllegalArgumentException("three to 1024 matching observations and one to 128 features required");
        int terms = features[0].length;
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(times[i]) || i > 0 && !(times[i] > times[i - 1])
                    || !Double.isFinite(positions[i]) || features[i].length != terms
                    || !Arrays.stream(features[i]).allMatch(Double::isFinite))
                throw new IllegalArgumentException("finite matching data and increasing sample times required");
        }
        return terms;
    }

    private static void requireFinite(double value) {
        if (!Double.isFinite(value)) throw new ArithmeticException("nonfinite weak position balance");
    }

    private static final class Sum {
        private double value;
        private double correction;
        void add(double increment) {
            double adjusted = increment - correction;
            double next = value + adjusted;
            correction = (next - value) - adjusted;
            value = next;
        }
    }
}
