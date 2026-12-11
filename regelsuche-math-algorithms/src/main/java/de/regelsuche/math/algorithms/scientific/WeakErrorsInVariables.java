package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;

/** First-order errors-in-variables covariance and iterated generalized least squares for weak equations. */
public final class WeakErrorsInVariables {
    private WeakErrorsInVariables() {}

    /** A scalar measurement may affect both sides of any number of equations. Indices identify shared measurements. */
    public record Sensitivity(int observation, double targetDerivative, double[] featureDerivatives) {
        public Sensitivity {
            featureDerivatives = featureDerivatives.clone();
            if (observation < 0 || !Double.isFinite(targetDerivative) || featureDerivatives.length < 1
                    || featureDerivatives.length > 128 || !finite(featureDerivatives))
                throw new IllegalArgumentException("finite measurement sensitivity required");
        }
        @Override public double[] featureDerivatives() { return featureDerivatives.clone(); }
    }

    public record Row(double[] features, double target, List<Sensitivity> sensitivities) {
        public Row {
            features = features.clone();
            sensitivities = List.copyOf(sensitivities);
            if (features.length < 1 || features.length > 128 || !finite(features) || !Double.isFinite(target)
                    || sensitivities.size() > 131_072) throw new IllegalArgumentException("invalid weak equation");
            int previous = -1;
            for (var sensitivity : sensitivities) {
                if (sensitivity.observation <= previous || sensitivity.featureDerivatives.length != features.length)
                    throw new IllegalArgumentException("matching sensitivities in strictly increasing observation order required");
                previous = sensitivity.observation;
            }
        }
        @Override public double[] features() { return features.clone(); }
    }

    /** Independent scalar observation errors; cross-row correlations are induced by shared observation indices. */
    public record Problem(List<Row> rows, double[] observationVariances) {
        public Problem {
            rows = List.copyOf(rows);
            observationVariances = observationVariances.clone();
            if (rows.isEmpty() || rows.size() > 512 || observationVariances.length > 131_072
                    || Arrays.stream(observationVariances).anyMatch(v -> !Double.isFinite(v) || v < 0))
                throw new IllegalArgumentException("one to 512 equations and at most 131072 finite nonnegative variances required");
            long entries = 0;
            for (var row : rows) {
                if (row.features.length != rows.get(0).features.length) throw new IllegalArgumentException("matching equation widths required");
                for (var sensitivity : row.sensitivities) if (sensitivity.observation >= observationVariances.length)
                    throw new IllegalArgumentException("measurement index outside variance vector");
                entries += (long) row.sensitivities.size() * (row.features.length + 1);
            }
            if (entries > 8_000_000) throw new IllegalArgumentException("weak derivative storage limit exceeded");
        }
        @Override public double[] observationVariances() { return observationVariances.clone(); }
    }

    /** Relative covariance regularization is explicit; it is not an observation-noise estimate. */
    public record Options(int maximumIterations, int maximumRows, int maximumObservations,
                          long maximumDerivativeEntries, double covarianceFloor, double coefficientTolerance) {
        public Options {
            if (maximumIterations < 1 || maximumIterations > 100 || maximumRows < 1 || maximumRows > 512
                    || maximumObservations < 1 || maximumObservations > 131_072 || maximumDerivativeEntries < 1
                    || maximumDerivativeEntries > 8_000_000 || !Double.isFinite(covarianceFloor)
                    || covarianceFloor < 1e-14 || covarianceFloor > 1 || !Double.isFinite(coefficientTolerance)
                    || coefficientTolerance <= 0 || coefficientTolerance > 1)
                throw new IllegalArgumentException("invalid bounded covariance fit options");
        }
        public static Options defaults() { return new Options(12, 256, 32_768, 2_000_000, 1e-8, 1e-7); }
    }

    public enum Status { CONVERGED, ZERO_NOISE, ITERATION_LIMIT, UNIDENTIFIABLE, NUMERICAL_FAILURE, RESOURCE_LIMIT }

    public record Estimate(double[] coefficients, double residualRms) {
        public Estimate { coefficients = coefficients.clone(); }
        @Override public double[] coefficients() { return coefficients.clone(); }
    }

    public record Diagnostics(int rows, int parameters, int iterations, long derivativeEntries,
                              double diagonalRegularization, double maximumCorrelation, double relativeCoefficientChange) {}

    /** An iterate at an iteration limit is retained with that status; absence means no finite identifiable estimate. */
    public record Result(Optional<Estimate> estimate, Status status, Diagnostics diagnostics, Options limits) {}

    public record Covariance(double[][] matrix, double maximumCorrelation) {
        public Covariance { matrix = copy(matrix); }
        @Override public double[][] matrix() { return copy(matrix); }
    }

    /** C(beta) = J(beta) diag(variance) J(beta)^T, J = d(target)/dx - sum beta_c d(feature_c)/dx. */
    public static Covariance covariance(Problem problem, double[] coefficients) {
        checkCancelled();
        if (coefficients.length != problem.rows.get(0).features.length || !finite(coefficients))
            throw new IllegalArgumentException("finite matching coefficients required");
        int n = problem.rows.size();
        double[][] jacobian = residualSensitivities(problem, coefficients);
        double[][] matrix = new double[n][n];
        for (int r = 0; r < n; r++) {
            checkCancelled();
            for (int s = 0; s <= r; s++) {
                double value = sharedCovariance(problem.rows.get(r).sensitivities, problem.rows.get(s).sensitivities,
                        jacobian[r], jacobian[s]);
                matrix[r][s] = value;
                matrix[s][r] = value;
            }
        }
        return new Covariance(matrix, maximumCorrelation(matrix));
    }

    private static double[][] residualSensitivities(Problem problem, double[] coefficients) {
        double[][] jacobian = new double[problem.rows.size()][];
        for (int r = 0; r < jacobian.length; r++) {
            var sensitivities = problem.rows.get(r).sensitivities;
            jacobian[r] = new double[sensitivities.size()];
            for (int k = 0; k < sensitivities.size(); k++) {
                var s = sensitivities.get(k);
                double derivative = s.targetDerivative;
                for (int c = 0; c < coefficients.length; c++) derivative -= coefficients[c] * s.featureDerivatives[c];
                jacobian[r][k] = derivative * Math.sqrt(problem.observationVariances[s.observation]);
            }
            if (!finite(jacobian[r])) throw new ArithmeticException("nonfinite residual sensitivity");
        }
        return jacobian;
    }

    private static double sharedCovariance(List<Sensitivity> left, List<Sensitivity> right, double[] a, double[] b) {
        double sum = 0;
        int i = 0, j = 0;
        while (i < left.size() && j < right.size()) {
            int li = left.get(i).observation, rj = right.get(j).observation;
            if (li == rj) sum += a[i++] * b[j++];
            else if (li < rj) i++;
            else j++;
        }
        if (!Double.isFinite(sum)) throw new ArithmeticException("nonfinite covariance");
        return sum;
    }

    private static double maximumCorrelation(double[][] matrix) {
        double correlation = 0;
        for (int i = 0; i < matrix.length; i++) for (int j = 0; j < i; j++) if (matrix[i][i] > 0 && matrix[j][j] > 0)
            correlation = Math.max(correlation, Math.min(1, Math.abs(matrix[i][j]) / Math.sqrt(matrix[i][i]) / Math.sqrt(matrix[j][j])));
        return correlation;
    }

    /** Feasible GLS, not a nonlinear maximum-likelihood solver. It uses triangular whitening followed by the shared QR. */
    public static Result fit(Problem problem, Options options) {
        Objects.requireNonNull(problem);
        Objects.requireNonNull(options);
        checkCancelled();
        long entries = problem.rows.stream().mapToLong(r -> (long) r.sensitivities.size() * (r.features.length + 1)).sum();
        var state = new FitState(problem, options, entries);
        if (problem.rows.size() > options.maximumRows || problem.observationVariances.length > options.maximumObservations
                || entries > options.maximumDerivativeEntries) return state.result(Status.RESOURCE_LIMIT);
        try {
            state.coefficients = solve(problem, null);
            if (state.coefficients == null) return state.result(Status.UNIDENTIFIABLE);
            if (Arrays.stream(problem.observationVariances).allMatch(v -> v == 0)) return state.result(Status.ZERO_NOISE);
            for (int iteration = 0; iteration < options.maximumIterations; iteration++) {
                checkCancelled();
                var covariance = covariance(problem, state.coefficients);
                var factor = factor(covariance.matrix, options.covarianceFloor);
                state.regularization = factor.scale * options.covarianceFloor;
                state.correlation = covariance.maximumCorrelation;
                double[] next = solve(problem, factor.lower);
                if (next == null) return state.result(Status.UNIDENTIFIABLE);
                double change = 0;
                for (int c = 0; c < next.length; c++)
                    change = Math.max(change, Math.abs(next[c] - state.coefficients[c]) / Math.max(1, Math.abs(state.coefficients[c])));
                state.parameterChange = change;
                state.coefficients = next;
                state.iterations++;
                if (change <= options.coefficientTolerance) return state.result(Status.CONVERGED);
            }
            return state.result(Status.ITERATION_LIMIT);
        } catch (ArithmeticException numerical) {
            state.coefficients = null;
            return state.result(Status.NUMERICAL_FAILURE);
        }
    }

    private record Factor(double[][] lower, double scale) {}

    private static Factor factor(double[][] covariance, double floor) {
        int n = covariance.length;
        double scale = 0;
        for (int i = 0; i < n; i++) scale = Math.max(scale, covariance[i][i]);
        if (scale == 0) scale = 1;
        double[][] lower = new double[n][n];
        for (int i = 0; i < n; i++) {
            checkCancelled();
            for (int j = 0; j <= i; j++) {
                double value = covariance[i][j] / scale + (i == j ? floor : 0);
                for (int k = 0; k < j; k++) value -= lower[i][k] * lower[j][k];
                if (i == j) {
                    if (!(value > 0) || !Double.isFinite(value)) throw new ArithmeticException("covariance factorization failed");
                    lower[i][j] = Math.sqrt(value);
                } else lower[i][j] = value / lower[j][j];
            }
        }
        return new Factor(lower, scale);
    }

    private static double[] solve(Problem problem, double[][] lower) {
        int n = problem.rows.size(), terms = problem.rows.get(0).features.length;
        if (n < terms) return null;
        double[][] columns = new double[terms][n];
        double[] target = new double[n];
        for (int r = 0; r < n; r++) {
            var row = problem.rows.get(r);
            target[r] = row.target;
            for (int c = 0; c < terms; c++) columns[c][r] = row.features[c];
        }
        if (lower != null) {
            whiten(lower, target);
            for (var column : columns) whiten(lower, column);
        }
        if (!finite(target) || Arrays.stream(columns).anyMatch(c -> !finite(c))) throw new ArithmeticException("nonfinite whitened system");
        var result = CenteredLeastSquares.solveUncenteredFullRank(columns, target);
        if (result != null && !finite(result)) throw new ArithmeticException("nonfinite coefficients");
        return result;
    }

    private static void whiten(double[][] lower, double[] values) {
        for (int i = 0; i < values.length; i++) {
            double remainder = values[i];
            for (int j = 0; j < i; j++) remainder -= lower[i][j] * values[j];
            values[i] = remainder / lower[i][i];
        }
    }

    private static final class FitState {
        private final Problem problem;
        private final Options options;
        private final long entries;
        private double[] coefficients;
        private int iterations;
        private double regularization;
        private double correlation;
        private double parameterChange;

        FitState(Problem problem, Options options, long entries) { this.problem = problem; this.options = options; this.entries = entries; }

        Result result(Status status) {
            Optional<Estimate> estimate = Optional.empty();
            if (coefficients != null) {
                double norm = 0;
                for (var row : problem.rows) {
                    double residual = row.target;
                    for (int c = 0; c < coefficients.length; c++) residual -= coefficients[c] * row.features[c];
                    norm = Math.hypot(norm, residual);
                }
                if (Double.isFinite(norm)) estimate = Optional.of(new Estimate(coefficients, norm / Math.sqrt(problem.rows.size())));
                else status = Status.NUMERICAL_FAILURE;
            }
            return new Result(estimate, status, new Diagnostics(problem.rows.size(), problem.rows.get(0).features.length,
                    iterations, entries, regularization, correlation, parameterChange), options);
        }
    }

    private static boolean finite(double[] values) { return Arrays.stream(values).allMatch(Double::isFinite); }
    private static double[][] copy(double[][] values) { return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new); }
    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("weak covariance fit interrupted");
    }
}
