package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;

/** Compact weak moments for the graph equation y'=g(x), without pointwise observed derivatives. */
public final class ScalarWeakBalance {
    private ScalarWeakBalance() {}

    /** Independent equal-variance observation noise gain; feature uncertainty is not included. */
    public record Row(double[] averagedFeatures, double derivativeMoment, double observationNoiseGain) {
        public Row {
            averagedFeatures = averagedFeatures.clone();
            if (averagedFeatures.length < 1 || averagedFeatures.length > 128
                    || !finite(averagedFeatures) || !Double.isFinite(derivativeMoment)
                    || !Double.isFinite(observationNoiseGain) || observationNoiseGain < 0) {
                throw new IllegalArgumentException("invalid first-order weak row");
            }
        }
        @Override public double[] averagedFeatures() { return averagedFeatures.clone(); }
    }

    /**
     * Uses phi(u)=16*u^2*(1-u)^2, with zero endpoint values. The observed graph and
     * sampled phi are piecewise linear; -integral(y*phi') is evaluated exactly for
     * those interpolants. Features use trapezoidal integration of phi*g. The
     * resulting moment is an average balance, not a local derivative estimate.
     */
    public static Row fitRow(double[] x, double[] y, double[][] features) {
        int n = x.length;
        int terms = validate(x, y, features);
        double span = x[n - 1] - x[0];
        requireFinite(span);
        double[] phi = new double[n], target = new double[n], weights = new double[n];
        for (int i = 1; i < n - 1; i++) {
            double u = (x[i] - x[0]) / span;
            double product = u * (1 - u);
            phi[i] = 16 * product * product;
            if (!(phi[i] > 0)) throw new ArithmeticException("unrepresentable compact test function");
        }
        var area = new Sum();
        for (int i = 0; i < n - 1; i++) {
            double interval = x[i + 1] - x[i];
            double meanPhi = .5 * (phi[i] + phi[i + 1]);
            target[i] -= meanPhi;
            target[i + 1] += meanPhi;
            weights[i] += .5 * interval * phi[i];
            weights[i + 1] += .5 * interval * phi[i + 1];
            area.add(interval * meanPhi);
        }
        if (!(area.value > 0) || !Double.isFinite(area.value)) {
            throw new ArithmeticException("unrepresentable first-order weak area");
        }
        var moment = new Sum();
        var normalizedArea = new Sum();
        double gain = 0;
        for (int i = 0; i < n; i++) {
            double original = target[i];
            target[i] /= area.value;
            weights[i] /= area.value;
            if (original != 0 && Math.abs(target[i]) < Double.MIN_NORMAL) {
                throw new ArithmeticException("weak observation weight underflow");
            }
            requireFinite(target[i]);
            moment.add(target[i] * (y[i] - y[0]));
            normalizedArea.add(weights[i]);
            gain = Math.hypot(gain, target[i]);
        }
        double[] averaged = new double[terms];
        for (int c = 0; c < terms; c++) {
            double scale = 0;
            for (double[] feature : features) scale = Math.max(scale, Math.abs(feature[c]));
            if (scale == 0) continue;
            var sum = new Sum();
            for (int i = 0; i < n; i++) sum.add(weights[i] * (features[i][c] / scale));
            averaged[c] = scale * Math.max(-1, Math.min(1, sum.value / normalizedArea.value));
        }
        requireFinite(moment.value);
        requireFinite(gain);
        return new Row(averaged, moment.value, gain);
    }

    private static int validate(double[] x, double[] y, double[][] features) {
        int n = x.length;
        if (n < 3 || n > 1024 || y.length != n || features.length != n
                || features[0].length < 1 || features[0].length > 128) {
            throw new IllegalArgumentException("three to 1024 matching observations and one to 128 features required");
        }
        int terms = features[0].length;
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(x[i]) || i > 0 && !(x[i] > x[i - 1]) || !Double.isFinite(y[i])
                    || features[i].length != terms || !finite(features[i])) {
                throw new IllegalArgumentException("finite matching data and strictly increasing coordinates required");
            }
        }
        return terms;
    }

    private static void requireFinite(double value) {
        if (!Double.isFinite(value)) throw new ArithmeticException("nonfinite first-order weak balance");
    }

    private static boolean finite(double[] values) { return Arrays.stream(values).allMatch(Double::isFinite); }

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
