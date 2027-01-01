package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Huber regression of an intercept and coefficients of fixed, possibly nonlinear basis terms. */
public final class RobustEquationFit {
    private static final int MAX_STEPS = 30;
    private static final double HUBER = 1.345;
    private static final double NORMAL_MAD = 0.6744897501960817;

    private RobustEquationFit() {}

    /** EXACT denotes residuals at rounding precision, not an algebraic identity. */
    public enum Source { FFT, MAD, EXACT }

    /** The weights are in input order and were used in the last solve. Sigma is in target units. */
    public record Result(EquationModel model, double sigma, Source source, int iterations, double[] weights) {
        public Result {
            weights = weights.clone();
        }
        @Override public double[] weights() { return weights.clone(); }
    }

    /**
     * Fits one coefficient per term plus an implicit intercept. Use a time column for a regularly
     * sampled series, or -1 to use the median absolute deviation alone. Rows are never discarded.
     * Returns empty for insufficient observations, undefined terms or an unidentifiable design.
     */
    public static Optional<Result> fit(double[][] x, double[] y, int timeColumn, List<ScientificFormula> terms) {
        var design = design(x, y, timeColumn, terms);
        if (design == null) return Optional.empty();
        var weights = new double[y.length];
        Arrays.fill(weights, 1);
        var coefficients = design.solve(weights);
        if (coefficients == null) return Optional.empty();
        var scale = new Scale(0, Source.EXACT);
        int steps = 0;
        for (; steps < MAX_STEPS; steps++) {
            double[] residuals = design.residuals(coefficients);
            if (!finite(residuals)) return Optional.empty();
            var next = estimate(design.time(), residuals);
            if (next.source() == Source.EXACT) break;
            double[] updated = huberWeights(residuals, next.sigma());
            if (steps > 0 && distance(weights, updated) < 1e-7) break;
            var solution = design.solve(updated);
            if (solution == null) return Optional.empty();
            coefficients = solution;
            weights = updated;
            scale = next;
        }
        double sigma = scale.sigma() * design.unit();
        if (!Double.isFinite(sigma)) return Optional.empty();
        var model = design.model(coefficients, "robust_" + scale.source().name().toLowerCase(java.util.Locale.ROOT));
        return model.isEmpty() ? Optional.empty()
                : Optional.of(new Result(model.get(), sigma, scale.source(), steps, weights));
    }

    /** Ordinary least squares on the same basis and numerical scale for paired comparisons. */
    public static Optional<EquationModel> leastSquares(double[][] x, double[] y, List<ScientificFormula> terms) {
        var design = design(x, y, -1, terms);
        if (design == null) return Optional.empty();
        double[] weights = new double[y.length];
        Arrays.fill(weights, 1);
        return design.model(design.solve(weights), "least_squares");
    }

    private record Scale(double sigma, Source source) {}

    private static Scale estimate(double[] time, double[] residuals) {
        double largest = 0;
        for (double r : residuals) largest = Math.max(largest, Math.abs(r));
        // Responses were scaled to unit magnitude before solving.
        double floor = 64 * Math.ulp(1.0);
        if (largest <= floor) return new Scale(0, Source.EXACT);
        double center = median(residuals.clone());
        var deviations = new double[residuals.length];
        for (int i = 0; i < residuals.length; i++) deviations[i] = Math.abs(residuals[i] - center);
        double mad = Math.max(floor, median(deviations) / NORMAL_MAD);
        if (time != null) {
            var estimate = SpectralNoise.estimateOnLattice(time, residuals);
            if (estimate.isPresent() && estimate.get().broadband()) {
                double sigma = estimate.get().sigma();
                // A strong disagreement is a warning for lines, leakage or model misspecification.
                if (sigma >= .5 * mad && sigma <= 2 * mad) return new Scale(Math.max(floor, sigma), Source.FFT);
            }
        }
        return new Scale(mad, Source.MAD);
    }

    private static double median(double[] data) {
        Arrays.sort(data);
        return .5 * data[(data.length - 1) / 2] + .5 * data[data.length / 2];
    }

    private static double[] huberWeights(double[] residuals, double sigma) {
        var weights = new double[residuals.length];
        double cutoff = HUBER * sigma;
        for (int i = 0; i < residuals.length; i++) {
            double error = Math.abs(residuals[i]);
            weights[i] = error <= cutoff ? 1 : cutoff / error;
        }
        return weights;
    }

    private static double distance(double[] a, double[] b) {
        double largest = 0;
        for (int i = 0; i < a.length; i++) largest = Math.max(largest, Math.abs(a[i] - b[i]));
        return largest;
    }

    private static boolean finite(double[] a) {
        for (double value : a) if (!Double.isFinite(value)) return false;
        return true;
    }

    private static Design design(double[][] x, double[] y, int timeColumn, List<ScientificFormula> terms) {
        if (x.length != y.length || timeColumn < -1 || terms.size() > 32) {
            throw new IllegalArgumentException("Expected paired observations, a valid axis and at most 32 terms");
        }
        if (y.length < Math.max(8, 2 * (terms.size() + 1))) return null;
        if (x[0] == null) return null;
        int width = x[0].length;
        if (timeColumn >= width) throw new IllegalArgumentException("Unknown time column");
        var time = timeColumn < 0 ? null : new double[y.length];
        double unit = 0;
        for (int i = 0; i < y.length; i++) {
            if (x[i] == null || x[i].length != width || !finite(x[i]) || !Double.isFinite(y[i])) return null;
            if (time != null) time[i] = x[i][timeColumn];
            unit = Math.max(unit, Math.abs(y[i]));
        }
        if (unit == 0) unit = 1;
        double[] target = y.clone();
        for (int i = 0; i < target.length; i++) target[i] /= unit;
        var columns = new double[terms.size() + 1][];
        columns[0] = new double[y.length];
        Arrays.fill(columns[0], 1);
        for (int j = 0; j < terms.size(); j++) {
            try {
                columns[j + 1] = CoordinateDictionary.values(terms.get(j), x);
            } catch (ArrayIndexOutOfBoundsException missingInput) {
                throw new IllegalArgumentException("Basis term references a missing measurement column", missingInput);
            }
            if (columns[j + 1] == null) return null;
        }
        return new Design(columns, target, time, unit, List.copyOf(terms));
    }

    private record Design(double[][] columns, double[] target, double[] time, double unit,
                          List<ScientificFormula> terms) {
        double[] solve(double[] weights) {
            double[][] matrix = new double[columns.length][target.length];
            double[] rhs = new double[target.length];
            for (int i = 0; i < target.length; i++) {
                double factor = Math.sqrt(weights[i]);
                rhs[i] = target[i] * factor;
                for (int j = 0; j < matrix.length; j++) matrix[j][i] = columns[j][i] * factor;
            }
            var coefficients = CenteredLeastSquares.solveUncenteredFullRank(matrix, rhs);
            return coefficients != null && finite(coefficients) ? coefficients : null;
        }

        double[] residuals(double[] coefficients) {
            double[] result = target.clone();
            for (int j = 0; j < coefficients.length; j++) {
                for (int i = 0; i < result.length; i++) result[i] -= coefficients[j] * columns[j][i];
            }
            return result;
        }

        Optional<EquationModel> model(double[] coefficients, String family) {
            if (coefficients == null) return Optional.empty();
            for (int j = 0; j < coefficients.length; j++) coefficients[j] *= unit;
            if (!finite(coefficients)) return Optional.empty();
            // The product can overflow after restoring target units, even if the normalized solution was finite.
            for (int i = 0; i < target.length; i++) {
                double value = coefficients[0];
                for (int j = 1; j < coefficients.length; j++) value += coefficients[j] * columns[j][i];
                if (!Double.isFinite(value)) return Optional.empty();
            }
            var formula = ScientificFormula.literal(coefficients[0]);
            for (int j = 0; j < terms.size(); j++) {
                formula = formula.add(ScientificFormula.literal(coefficients[j + 1]).multiply(terms.get(j)));
            }
            return Optional.of(new EquationModel(family, formula.expression(), formula.boundedOperationCount() + 1,
                    coefficients.length, formula));
        }
    }
}
