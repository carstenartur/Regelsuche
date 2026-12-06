package de.regelsuche.sdk.discovery;

import java.util.Arrays;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;

/** Independent least-squares controls, using the observation times in seconds throughout. */
final class ExternalOscillatorReference {
    private ExternalOscillatorReference() {}

    record Fit(double omega, double gamma, double[] coefficients, double squaredError) {
        double predict(double t) {
            return coefficients[0] + Math.exp(-gamma * t)
                    * (coefficients[1] * Math.cos(omega * t) + coefficients[2] * Math.sin(omega * t));
        }
    }

    static Fit damped(double[] t, double[] y) {
        // The observations determine the frequency range; the published period is not used.
        double span = t[t.length - 1] - t[0];
        double[] spacing = new double[t.length - 1];
        for (int i = 0; i < spacing.length; i++) spacing[i] = t[i + 1] - t[i];
        Arrays.sort(spacing);
        double upper = Math.PI / spacing[spacing.length / 2];
        double step = Math.PI / (2 * span);
        Fit best = fit(t, y, step, 0);
        for (double omega = 2 * step; omega < upper; omega += step) {
            Fit candidate = fit(t, y, omega, 0);
            if (candidate.squaredError() < best.squaredError()) best = candidate;
        }
        double decayStep = 1 / span;
        for (int round = 0; round < 30; round++) {
            Fit center = best;
            for (int d = -1; d <= 1; d++) {
                for (int w = -1; w <= 1; w++) {
                    double omega = center.omega() + w * step;
                    double gamma = center.gamma() + d * decayStep;
                    if (omega <= 0 || gamma < 0) continue;
                    Fit candidate = fit(t, y, omega, gamma);
                    if (candidate.squaredError() < best.squaredError()) best = candidate;
                }
            }
            if (best == center) {
                step *= .5;
                decayStep *= .5;
            }
        }
        return best;
    }

    private static Fit fit(double[] t, double[] y, double omega, double gamma) {
        var coefficients = leastSquares(t, y, 3, value -> {
            double envelope = Math.exp(-gamma * value);
            return new double[]{1, envelope * Math.cos(omega * value), envelope * Math.sin(omega * value)};
        });
        var fit = new Fit(omega, gamma, coefficients, 0);
        double error = 0;
        for (int i = 0; i < t.length; i++) {
            double residual = fit.predict(t[i]) - y[i];
            error += residual * residual;
        }
        return new Fit(omega, gamma, coefficients, error);
    }

    static double[] harmonicAmplitudes(double[] t, DoubleUnaryOperator predict, double omega) {
        double[] y = Arrays.stream(t).map(predict).toArray();
        double[] coefficients = leastSquares(t, y, 7, value -> {
            double[] row = new double[7];
            row[0] = 1;
            for (int h = 1; h <= 3; h++) {
                row[2 * h - 1] = Math.cos(h * omega * value);
                row[2 * h] = Math.sin(h * omega * value);
            }
            return row;
        });
        return new double[]{Math.hypot(coefficients[3], coefficients[4]), Math.hypot(coefficients[5], coefficients[6])};
    }

    private static double[] leastSquares(double[] t, double[] y, int size, DoubleFunction<double[]> basis) {
        var gram = new double[size][size + 1];
        for (int n = 0; n < t.length; n++) {
            double[] row = basis.apply(t[n]);
            for (int i = 0; i < size; i++) {
                for (int j = 0; j < size; j++) gram[i][j] += row[i] * row[j];
                gram[i][size] += row[i] * y[n];
            }
        }
        // Partial pivoting on these small, overdetermined, full-rank design matrices.
        for (int k = 0; k < size; k++) {
            int pivot = k;
            for (int i = k + 1; i < size; i++) {
                if (Math.abs(gram[i][k]) > Math.abs(gram[pivot][k])) pivot = i;
            }
            if (Math.abs(gram[pivot][k]) < 1e-12) throw new IllegalArgumentException("singular reference fit");
            var swap = gram[k];
            gram[k] = gram[pivot];
            gram[pivot] = swap;
            for (int i = k + 1; i < size; i++) {
                double multiplier = gram[i][k] / gram[k][k];
                for (int j = k; j <= size; j++) gram[i][j] -= multiplier * gram[k][j];
            }
        }
        var answer = new double[size];
        for (int i = size - 1; i >= 0; i--) {
            double residual = gram[i][size];
            for (int j = i + 1; j < size; j++) residual -= gram[i][j] * answer[j];
            answer[i] = residual / gram[i][i];
        }
        return answer;
    }
}
