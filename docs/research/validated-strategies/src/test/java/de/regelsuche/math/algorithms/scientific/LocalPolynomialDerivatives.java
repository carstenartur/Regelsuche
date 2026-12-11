package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/** Local polynomial derivatives of one finite scalar graph, using supplied fitting rows only. */
public final class LocalPolynomialDerivatives {
    public enum Status { ESTIMATED, DISABLED, INVALID_DATA, ROW_LIMIT, WORK_LIMIT, NUMERICAL_FAILURE, CANCELLED }

    /** Each local fit has at most windowSize rows and polynomialDegree + 1 columns. */
    public record Limits(int windowSize, int polynomialDegree, int maxRows, long maxDesignCells) {
        public Limits {
            if (polynomialDegree < 2 || polynomialDegree > 6 || windowSize < polynomialDegree + 1 || windowSize > 63
                    || maxRows < 2 || maxRows > 1024 || maxDesignCells < 0 || maxDesignCells > 10_000_000) {
                throw new IllegalArgumentException("invalid derivative estimation limits");
            }
        }
        public static Limits defaults() { return new Limits(9, 4, 1024, 100_000); }
    }

    /** Exact ledger units; linear algebra is reported as solves with the bounded design size. */
    public record Diagnostics(int validatedRows, long sortingComparisons, int localFits,
                              long responseSamples, long designCells, int windowSize, int polynomialDegree) {}

    public record Estimates(double[][] measurements, double[] targets) {
        public Estimates {
            measurements = copy(measurements);
            targets = targets.clone();
        }
        @Override public double[][] measurements() { return copy(measurements); }
        @Override public double[] targets() { return targets.clone(); }
    }

    public record Result(Optional<Estimates> estimates, Status status, Diagnostics diagnostics, String detail) {
        public Result {
            Objects.requireNonNull(estimates, "estimates");
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(diagnostics, "diagnostics");
            Objects.requireNonNull(detail, "detail");
            if (estimates.isPresent() != (status == Status.ESTIMATED)) throw new IllegalArgumentException("inconsistent derivative result");
        }
    }

    private LocalPolynomialDerivatives() {}

    public static Result estimate(double[][] measurements, double[] targets, int order, Limits limits) {
        Objects.requireNonNull(limits, "limits");
        if (order < 1 || order > 2) throw new IllegalArgumentException("only first and second derivatives are supported");
        var work = new Work(limits);
        if (limits.maxDesignCells() == 0) return work.failure(Status.DISABLED, "zero design budget");
        try {
            var graph = prepareGraph(measurements, targets, work);
            var derivative = estimateGraph(graph, order, work);
            return new Result(Optional.of(new Estimates(graph.x, derivative)), Status.ESTIMATED, work.diagnostics(), "");
        } catch (Rejected rejected) {
            return work.failure(rejected.status, rejected.getMessage());
        }
    }

    private record Graph(double[][] x, double[] y) {}
    private record LocalDesign(double[][] columns, double[] response, double responseScale, double radius) {}

    private static Graph prepareGraph(double[][] measurements, double[] targets, Work work) {
        validateShape(measurements, targets, work.limits);
        var indices = validatedIndices(measurements, targets, work);
        Arrays.sort(indices, (first, second) -> {
            work.sortingComparisons++;
            return Double.compare(measurements[first][0], measurements[second][0]);
        });
        var x = new double[indices.length][1];
        var y = new double[indices.length];
        for (int i = 0; i < indices.length; i++) {
            x[i][0] = measurements[indices[i]][0];
            y[i] = targets[indices[i]];
            if (i > 0 && !(x[i][0] > x[i - 1][0])) {
                throw reject(Status.INVALID_DATA, "duplicate abscissae cannot identify one scalar graph");
            }
        }
        if (!Double.isFinite(x[x.length - 1][0] - x[0][0])) {
            throw reject(Status.INVALID_DATA, "abscissa span is not representable");
        }
        return new Graph(x, y);
    }

    private static void validateShape(double[][] measurements, double[] targets, Limits limits) {
        if (measurements == null || targets == null || measurements.length != targets.length
                || targets.length < limits.polynomialDegree() + 1) {
            throw reject(Status.INVALID_DATA, "insufficient scalar observations");
        }
        if (targets.length > limits.maxRows()) throw reject(Status.ROW_LIMIT, "row limit exceeded");
    }

    private static Integer[] validatedIndices(double[][] measurements, double[] targets, Work work) {
        var indices = new Integer[targets.length];
        for (int i = 0; i < targets.length; i++) {
            checkCancelled();
            if (measurements[i] == null || measurements[i].length != 1 || !Double.isFinite(measurements[i][0])
                    || !Double.isFinite(targets[i])) throw reject(Status.INVALID_DATA, "a finite univariate graph is required");
            work.validatedRows++;
            indices[i] = i;
        }
        return indices;
    }

    private static double[] estimateGraph(Graph graph, int order, Work work) {
        work.windowSize = Math.min(work.limits.windowSize(), graph.x.length);
        var derivative = new double[graph.x.length];
        for (int center = 0; center < graph.x.length; center++) {
            checkCancelled();
            derivative[center] = fitDerivative(localDesign(graph, center, work), order, work);
        }
        return derivative;
    }

    private static LocalDesign localDesign(Graph graph, int center, Work work) {
        int window = work.windowSize;
        int columns = work.limits.polynomialDegree() + 1;
        long cells = (long) window * columns;
        if (cells > work.limits.maxDesignCells() - work.designCells) throw reject(Status.WORK_LIMIT, "local-design budget exhausted");
        int start = Math.max(0, Math.min(center - window / 2, graph.x.length - window));
        double radius = Math.max(graph.x[center][0] - graph.x[start][0], graph.x[start + window - 1][0] - graph.x[center][0]);
        if (!(radius > 0) || !Double.isFinite(radius)) throw reject(Status.NUMERICAL_FAILURE, "unusable local abscissae");
        var design = new double[columns][window];
        var response = new double[window];
        double responseScale = 0;
        for (int j = 0; j < window; j++) {
            double t = (graph.x[start + j][0] - graph.x[center][0]) / radius;
            fillPowers(design, j, t, work);
            response[j] = graph.y[start + j];
            responseScale = Math.max(responseScale, Math.abs(response[j]));
            work.responseSamples++;
        }
        normalizeResponse(response, graph.y[center], responseScale);
        return new LocalDesign(design, response, responseScale, radius);
    }

    private static void fillPowers(double[][] design, int row, double coordinate, Work work) {
        double power = 1;
        for (var column : design) {
            column[row] = power;
            power *= coordinate;
            work.designCells++;
        }
    }

    /** A distant observation never supplies this window's scale. Reject lost local differences. */
    private static void normalizeResponse(double[] response, double origin, double scale) {
        if (scale == 0) return;
        for (int i = 0; i < response.length; i++) {
            double difference = response[i] - origin;
            double normalized = Double.isFinite(difference) ? difference / scale : response[i] / scale - origin / scale;
            if (response[i] != origin && normalized == 0) {
                throw reject(Status.NUMERICAL_FAILURE, "local response difference is not representable after scaling");
            }
            response[i] = normalized;
        }
    }

    private static double fitDerivative(LocalDesign design, int order, Work work) {
        var coefficients = CenteredLeastSquares.solveUncenteredFullRank(design.columns, design.response);
        work.localFits++;
        if (coefficients == null) throw reject(Status.NUMERICAL_FAILURE, "rank-deficient local polynomial design");
        return restoreDerivative(coefficients[order], design.responseScale, design.radius, order);
    }

    /** Combine binary exponents before restoring units, avoiding intermediate overflow/underflow. */
    private static double restoreDerivative(double coefficient, double responseScale, double radius, int order) {
        if (!Double.isFinite(coefficient)) throw reject(Status.NUMERICAL_FAILURE, "nonfinite local coefficient");
        if (coefficient == 0 || responseScale == 0) return 0;
        int coefficientExponent = Math.getExponent(coefficient);
        int responseExponent = Math.getExponent(responseScale);
        int radiusExponent = Math.getExponent(radius);
        double radiusMantissa = Math.scalb(radius, -radiusExponent);
        double mantissa = Math.scalb(coefficient, -coefficientExponent) * Math.scalb(responseScale, -responseExponent) / radiusMantissa;
        if (order == 2) mantissa /= radiusMantissa;
        int exponent = coefficientExponent + responseExponent - order * radiusExponent + (order == 2 ? 1 : 0);
        double estimate = Math.scalb(mantissa, exponent);
        if (!Double.isFinite(estimate) || estimate == 0) throw reject(Status.NUMERICAL_FAILURE, "derivative is not representable");
        return estimate;
    }

    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw reject(Status.CANCELLED, "interrupted");
    }

    private static Rejected reject(Status status, String detail) { return new Rejected(status, detail); }

    private static final class Rejected extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final Status status;
        private Rejected(Status status, String detail) { super(detail, null, false, false); this.status = status; }
    }

    private static double[][] copy(double[][] values) { return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new); }

    private static final class Work {
        private final Limits limits;
        private int validatedRows;
        private long sortingComparisons;
        private int localFits;
        private long responseSamples;
        private long designCells;
        private int windowSize;
        private Work(Limits limits) { this.limits = limits; }
        private Diagnostics diagnostics() {
            return new Diagnostics(validatedRows, sortingComparisons, localFits, responseSamples, designCells,
                    windowSize, limits.polynomialDegree());
        }
        private Result failure(Status status, String detail) { return new Result(Optional.empty(), status, diagnostics(), detail); }
    }
}
