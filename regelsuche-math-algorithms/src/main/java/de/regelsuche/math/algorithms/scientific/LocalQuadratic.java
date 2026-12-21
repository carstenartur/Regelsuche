package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Optional;

/**
 * Local second-order Taylor fit to scattered observations. The weighted design uses
 * coordinate bandwidths and optional ridge rows for nonconstant terms. A small
 * mixed derivative is a local separability hint, not a global independence proof.
 */
public final class LocalQuadratic {
    private final double value;
    private final double[] gradient;
    private final double[][] hessian;

    private LocalQuadratic(double[] coefficients, double[] width) {
        value = coefficients[0];
        gradient = new double[width.length];
        hessian = new double[width.length][width.length];
        int k = width.length + 1;
        for (int j = 0; j < width.length; j++) {
            gradient[j] = coefficients[j + 1] / width[j];
            for (int i = j; i < width.length; i++) {
                double coefficient = coefficients[k++] / width[i] / width[j];
                hessian[j][i] = hessian[i][j] = i == j ? 2 * coefficient : coefficient;
            }
        }
    }

    public double value() { return value; }
    public double gradient(int axis) { return gradient[axis]; }
    public double hessian(int i, int j) { return hessian[i][j]; }

    public static Optional<LocalQuadratic> fit(double[][] x, double[] y, double[] center,
                                                double[] width, double ridge) {
        EquationCandidateContext.checkObservations(x, y);
        int d = x[0].length;
        if (center.length != d || width.length != d || !Double.isFinite(ridge) || ridge < 0
                || !Arrays.stream(center).allMatch(Double::isFinite)
                || !Arrays.stream(width).allMatch(v -> Double.isFinite(v) && v > 0)) {
            throw new IllegalArgumentException("Invalid center, bandwidth or regularization");
        }
        int size = 1 + d + d * (d + 1) / 2;
        if (x.length < size) return Optional.empty();
        int n = x.length + (ridge > 0 ? size - 1 : 0);
        double[][] design = new double[size][n];
        double[] target = new double[n];
        for (int row = 0; row < x.length; row++) {
            double distance = 0;
            for (int j = 0; j < d; j++) {
                double z = (x[row][j] - center[j]) / width[j];
                design[j + 1][row] = z;
                distance += z * z;
            }
            if (!Double.isFinite(distance)) return Optional.empty();
            int k = d + 1;
            for (int j = 0; j < d; j++) {
                for (int i = j; i < d; i++) design[k++][row] = design[j + 1][row] * design[i + 1][row];
            }
            double weight = Math.exp(-0.25 * distance);
            design[0][row] = 1;
            for (var col : design) col[row] *= weight;
            target[row] = weight * y[row];
        }
        if (ridge > 0) {
            for (int j = 1; j < size; j++) design[j][x.length + j - 1] = Math.sqrt(ridge);
        }
        double[] fit = CenteredLeastSquares.solveUncenteredFullRank(design, target);
        if (fit == null || !Arrays.stream(fit).allMatch(Double::isFinite)) return Optional.empty();
        var result = new LocalQuadratic(fit, width);
        for (var row : result.hessian) if (!Arrays.stream(row).allMatch(Double::isFinite)) return Optional.empty();
        return Arrays.stream(result.gradient).allMatch(Double::isFinite) ? Optional.of(result) : Optional.empty();
    }
}
