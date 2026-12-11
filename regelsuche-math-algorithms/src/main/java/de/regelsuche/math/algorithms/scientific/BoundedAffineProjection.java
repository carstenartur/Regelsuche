package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;

/**
 * Minimum scaled departure from a reference subject to one affine equality and box bounds.
 * The scaled reference objective is motivated by Paul et al. (2026),
 * <a href="https://arxiv.org/abs/2612.12898v1">Inverse-designed acoustic scattering
 * through time-varying oscillator dynamics</a>, Appendix A, equation (14)
 * (bibliography key {@code paul2026inverse}). The general box projection, bounded
 * numerical solver and work contract are Regelsuche's implementation choices.
 */
public final class BoundedAffineProjection {
    private BoundedAffineProjection() {}

    /** Compatibility input; new callers can use the optimizer-independent {@link Request}. */
    public record Problem(double[] coefficients, double target, double[] reference, double[] scales,
                          MultipleShooting.Bounds bounds) {
        public Problem {
            var checked = new Request(coefficients, target, reference, scales, bounds.toBoxBounds());
            coefficients = checked.coefficients();
            reference = checked.reference();
            scales = checked.scales();
        }
        @Override public double[] coefficients() { return coefficients.clone(); }
        @Override public double[] reference() { return reference.clone(); }
        @Override public double[] scales() { return scales.clone(); }
    }

    /** Minimize sum(((control-reference)/scale)^2), subject to coefficients.control = target. */
    public record Request(double[] coefficients, double target, double[] reference, double[] scales,
                          BoxBounds bounds) {
        public Request {
            coefficients = coefficients.clone();
            reference = reference.clone();
            scales = scales.clone();
            Objects.requireNonNull(bounds);
            int n = coefficients.length;
            double[] lo = bounds.lower(), hi = bounds.upper();
            if (n < 1 || n > 64 || reference.length != n || scales.length != n || lo.length != n
                    || !Double.isFinite(target)) throw new IllegalArgumentException("matching finite control dimensions required");
            for (int i = 0; i < n; i++) {
                if (!Double.isFinite(coefficients[i]) || !Double.isFinite(reference[i])
                        || !(scales[i] > 0) || !Double.isFinite(scales[i])
                        || reference[i] < lo[i] || reference[i] > hi[i])
                    throw new IllegalArgumentException("finite coefficients, positive scales and a reference within bounds required");
            }
        }
        @Override public double[] coefficients() { return coefficients.clone(); }
        @Override public double[] reference() { return reference.clone(); }
        @Override public double[] scales() { return scales.clone(); }
    }

    /** The evaluation budget includes the reference, expanding dual brackets and bisection trials. */
    public record Options(int maximumEvaluations, double absoluteTolerance, double relativeTolerance) {
        public Options {
            if (maximumEvaluations < 1 || maximumEvaluations > 4096
                    || !(absoluteTolerance >= 0) || !Double.isFinite(absoluteTolerance)
                    || !(relativeTolerance > 0) || relativeTolerance > .01 || !Double.isFinite(relativeTolerance))
                throw new IllegalArgumentException("bounded positive projection options required");
        }
        public static Options defaults() { return new Options(256, 1e-11, 1e-11); }
    }

    public enum Status { FEASIBLE, INFEASIBLE, RESOURCE_LIMIT, NUMERICAL_FAILURE }

    /** The residual is checked again in the original equation and original control units. */
    public record Control(double[] values, double absoluteResidual, double residualTolerance, double scaledDeparture) {
        public Control { values = values.clone(); }
        @Override public double[] values() { return values.clone(); }
    }

    public record Result(Optional<Control> control, Status status, int evaluations) {}

    /** Monotone dual search; no forward model is evaluated and no inverse of a state coordinate is required. */
    public static Result project(Problem problem, Options options) {
        Objects.requireNonNull(problem);
        return project(new Request(problem.coefficients, problem.target, problem.reference,
                problem.scales, problem.bounds.toBoxBounds()), options);
    }

    public static Result project(Request problem, Options options) {
        return project(problem, options, null);
    }

    /** Charges each attempted projection evaluation to the caller's existing operation ledger. */
    public static Result project(Request problem, Options options, CertificateWork work) {
        Objects.requireNonNull(problem);
        Objects.requireNonNull(options);
        cancelled();
        if (work != null) work.charge(0);
        var solver = new Solver(problem, options, work);
        try {
            return solver.solve();
        } catch (ArithmeticException numerical) {
            return solver.result(Status.NUMERICAL_FAILURE, null);
        }
    }

    private static final class Solver {
        private final Request problem;
        private final Options options;
        private final CertificateWork work;
        private final double[] lower;
        private final double[] upper;
        private final double[] direction;
        private final double[] normalizedLower;
        private final double[] normalizedUpper;
        private double target;
        private int evaluations;

        Solver(Request problem, Options options, CertificateWork work) {
            this.problem = problem;
            this.options = options;
            this.work = work;
            lower = problem.bounds.lower();
            upper = problem.bounds.upper();
            int n = problem.coefficients.length;
            direction = new double[n];
            normalizedLower = new double[n];
            normalizedUpper = new double[n];
        }

        Result solve() {
            if (work != null) work.charge(1);
            evaluations++;
            Control reference = checked(problem.reference);
            if (reference != null) return result(Status.FEASIBLE, reference);
            double factor = 0;
            double referenceValue = 0;
            double minimum = 0, maximum = 0, minimumMagnitude = 0, maximumMagnitude = 0;
            for (int i = 0; i < direction.length; i++) {
                direction[i] = finite(problem.coefficients[i] * problem.scales[i]);
                if (problem.coefficients[i] != 0 && direction[i] == 0)
                    throw new ArithmeticException("scaled coefficient underflow");
                factor = Math.max(factor, Math.abs(direction[i]));
                referenceValue = finite(Math.fma(problem.coefficients[i], problem.reference[i], referenceValue));
                normalizedLower[i] = finite((lower[i] - problem.reference[i]) / problem.scales[i]);
                normalizedUpper[i] = finite((upper[i] - problem.reference[i]) / problem.scales[i]);
                double first = finite(problem.coefficients[i] * lower[i]);
                double second = finite(problem.coefficients[i] * upper[i]);
                double small = Math.min(first, second), large = Math.max(first, second);
                minimum = finite(minimum + small);
                maximum = finite(maximum + large);
                minimumMagnitude = finite(minimumMagnitude + Math.abs(small));
                maximumMagnitude = finite(maximumMagnitude + Math.abs(large));
            }
            if (factor == 0) return result(Status.INFEASIBLE, null);
            double minimumMargin = finite(options.absoluteTolerance
                    + options.relativeTolerance * finite(Math.abs(problem.target) + minimumMagnitude));
            double maximumMargin = finite(options.absoluteTolerance
                    + options.relativeTolerance * finite(Math.abs(problem.target) + maximumMagnitude));
            if (problem.target < minimum - minimumMargin || problem.target > maximum + maximumMargin)
                return result(Status.INFEASIBLE, null);
            target = finite((problem.target - referenceValue) / factor);
            for (int i = 0; i < direction.length; i++) {
                double original = direction[i];
                direction[i] /= factor;
                if (original != 0 && direction[i] == 0)
                    throw new ArithmeticException("normalized coefficient underflow");
            }
            double sign = Math.copySign(1, target);
            double inside = 0, outside = sign;
            boolean bracketed = false;
            while (evaluations < options.maximumEvaluations) {
                cancelled();
                var trial = trial(outside);
                if (trial.control != null) return result(Status.FEASIBLE, trial.control);
                if (sign * (trial.value - target) >= 0) { bracketed = true; break; }
                inside = outside;
                if (Math.abs(outside) == Double.MAX_VALUE) return result(Status.NUMERICAL_FAILURE, null);
                outside = sign * Math.min(Double.MAX_VALUE, Math.abs(outside) * 2);
            }
            while (bracketed && evaluations < options.maximumEvaluations) {
                cancelled();
                double middle = inside * .5 + outside * .5;
                if (middle == inside || middle == outside) return result(Status.NUMERICAL_FAILURE, null);
                var trial = trial(middle);
                if (trial.control != null) return result(Status.FEASIBLE, trial.control);
                if (sign * (trial.value - target) >= 0) outside = middle;
                else inside = middle;
            }
            return result(Status.RESOURCE_LIMIT, null);
        }

        private Trial trial(double multiplier) {
            if (work != null) work.charge(1);
            evaluations++;
            double[] values = new double[direction.length];
            double value = 0;
            for (int i = 0; i < values.length; i++) {
                double normalized = Math.clamp(multiplier * direction[i], normalizedLower[i], normalizedUpper[i]);
                value = finite(Math.fma(direction[i], normalized, value));
                values[i] = Math.clamp(finite(Math.fma(problem.scales[i], normalized, problem.reference[i])), lower[i], upper[i]);
            }
            return new Trial(value, checked(values));
        }

        private Control checked(double[] values) {
            double value = 0, magnitude = Math.abs(problem.target), departure = 0;
            for (int i = 0; i < values.length; i++) {
                double term = finite(problem.coefficients[i] * values[i]);
                value = finite(Math.fma(problem.coefficients[i], values[i], value));
                magnitude = finite(magnitude + Math.abs(term));
                departure = Math.hypot(departure, (values[i] - problem.reference[i]) / problem.scales[i]);
            }
            double residual = Math.abs(finite(value - problem.target));
            double tolerance = finite(options.absoluteTolerance + options.relativeTolerance * magnitude);
            return residual <= tolerance && Double.isFinite(departure)
                    ? new Control(values, residual, tolerance, departure) : null;
        }

        private Result result(Status status, Control control) {
            return new Result(Optional.ofNullable(control), status, evaluations);
        }
    }

    private record Trial(double value, Control control) {}

    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new ArithmeticException("nonfinite projection arithmetic");
        return value;
    }

    private static void cancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("affine projection interrupted");
    }
}
