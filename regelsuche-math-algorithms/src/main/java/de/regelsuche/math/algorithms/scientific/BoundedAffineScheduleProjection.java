package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.Objects;
import java.util.Optional;

/**
 * Joint projection of a control schedule onto boxes, one affine equation per knot and slew limits.
 * The objective is half the sum of squared, scaled departures from the supplied reference.
 * Dykstra's corrections couple all knots; this is not greedy clipping of an independently fitted
 * schedule. See Boyle and Dykstra (1986), doi:10.1007/978-1-4613-9940-7_3, and Birgin and
 * Raydan (2005), doi:10.1137/03060062X, on unreliable iterate-change stopping criteria.
 * Whole-chain projections use ordinary PAVA (Yeganova and Wilbur, 2009, Section 2,
 * doi:10.1007/s10957-008-9477-0). A bounded small active-face proposal reuses the core QR
 * kernel. Numerical primal feasibility and a duality gap are checked before returning a schedule.
 */
public final class BoundedAffineScheduleProjection {
    private BoundedAffineScheduleProjection() {}

    /** Rates are physical control units per time unit; zero requires a constant control. */
    public record Request(double[] times, double[][] coefficients, double[] targets,
                          double[] reference, double[] scales, BoxBounds bounds, double[] maximumRates) {
        public Request {
            Objects.requireNonNull(bounds);
            times = times.clone();
            coefficients = copy(coefficients);
            targets = targets.clone();
            reference = reference.clone();
            scales = scales.clone();
            maximumRates = maximumRates.clone();
            int rows = times.length, columns = reference.length;
            if (rows < 2 || rows > 4096 || columns < 1 || columns > 64 || targets.length != rows
                    || coefficients.length != rows || scales.length != columns
                    || maximumRates.length != columns || bounds.lower().length != columns)
                throw new IllegalArgumentException("matching bounded schedule dimensions required");
            double[] lower = bounds.lower(), upper = bounds.upper();
            for (int j = 0; j < columns; j++) {
                if (!Double.isFinite(reference[j]) || reference[j] < lower[j] || reference[j] > upper[j]
                        || !(scales[j] > 0) || !Double.isFinite(scales[j])
                        || !(maximumRates[j] >= 0) || !Double.isFinite(maximumRates[j]))
                    throw new IllegalArgumentException("finite reference, positive scales and nonnegative rates required");
            }
            for (int i = 0; i < rows; i++) {
                if (!Double.isFinite(times[i]) || i > 0 && (!(times[i] > times[i - 1])
                        || !Double.isFinite(times[i] - times[i - 1])) || !Double.isFinite(targets[i])
                        || coefficients[i].length != columns)
                    throw new IllegalArgumentException("finite increasing times and matching affine rows required");
                for (double coefficient : coefficients[i]) if (!Double.isFinite(coefficient))
                    throw new IllegalArgumentException("finite affine coefficients required");
            }
        }
        @Override public double[] times() { return times.clone(); }
        @Override public double[][] coefficients() { return copy(coefficients); }
        @Override public double[] targets() { return targets.clone(); }
        @Override public double[] reference() { return reference.clone(); }
        @Override public double[] scales() { return scales.clone(); }
        @Override public double[] maximumRates() { return maximumRates.clone(); }
    }

    /**
     * Declared work includes preparation, constraint projections/checks, PAVA insertions/merges,
     * Gram inner products and reserved QR column-pair updates (inner length at most 256).
     * These units have different costs and are neither scalar FLOP counts nor a runtime ratio.
     * maximumSweeps bounds outer Dykstra cycles. Once, after 64 cycles, an eligible small problem
     * may propose at most 128 active faces within the same evaluation and memory limits.
     */
    public record Options(int maximumSweeps, int maximumEvaluations, double absoluteTolerance,
                          double relativeTolerance, double dualityTolerance) {
        public Options {
            if (maximumSweeps < 1 || maximumSweeps > 200_000 || maximumEvaluations < 1
                    || maximumEvaluations > 4_000_000 || !(absoluteTolerance >= 0)
                    || !Double.isFinite(absoluteTolerance) || !(relativeTolerance > 0)
                    || relativeTolerance > .01 || !(dualityTolerance > 0) || dualityTolerance > .01)
                throw new IllegalArgumentException("finite bounded schedule projection options required");
        }
        public static Options defaults() { return new Options(20_000, 262_144, 1e-10, 1e-10, 1e-10); }
    }

    /**
     * Equation residuals are in original equation units. Rate excess is the positive part of
     * abs(control change) - maximumRate * time step, in control-increment units.
     * The duality gap is numerical, not an interval certificate.
     */
    public record Schedule(double[][] controls, double maximumEquationResidual, double maximumRateExcess,
                           double scaledSquaredDeparture, double numericalDualityGap) {
        public Schedule {
            controls = copy(controls);
            if (!nonnegative(maximumEquationResidual) || !nonnegative(maximumRateExcess)
                    || !nonnegative(scaledSquaredDeparture) || !nonnegative(numericalDualityGap))
                throw new IllegalArgumentException("finite schedule diagnostics required");
        }
        @Override public double[][] controls() { return copy(controls); }
    }

    /** Nonconvergence is RESOURCE_LIMIT. INFEASIBLE requires a witnessed impossible local row. */
    public record Result(Optional<Schedule> schedule, BoundedAffineProjection.Status status,
                         int sweeps, int evaluations, String reason) {
        public Result {
            Objects.requireNonNull(schedule);
            Objects.requireNonNull(status);
            Objects.requireNonNull(reason);
            if (sweeps < 0 || evaluations < 0
                    || schedule.isPresent() != (status == BoundedAffineProjection.Status.FEASIBLE))
                throw new IllegalArgumentException("inconsistent schedule projection result");
        }
    }

    public static Result project(Request request, Options options) { return project(request, options, null); }

    /** A shared ledger preserves the caller's cancellation, deadline, memory and work limits. */
    public static Result project(Request request, Options options, CertificateWork work) {
        return new AffineScheduleSolver(Objects.requireNonNull(request), Objects.requireNonNull(options), work).solve();
    }

    static double[][] copy(double[][] values) {
        double[][] result = new double[values.length][];
        for (int i = 0; i < values.length; i++) result[i] = values[i].clone();
        return result;
    }

    private static boolean nonnegative(double value) { return value >= 0 && Double.isFinite(value); }
}
