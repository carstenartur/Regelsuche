package de.regelsuche.math.algorithms.scientific;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Optional guard for extending a previous search using only its remaining
 * budget. The caller retains its previous answer whenever no proposal returns.
 * The observations here are training data. Independent test rows stay outside.
 */
public final class GraphContinuation {
    private GraphContinuation() {}

    /**
     * Extend the supplied search with its configured graph plan, grammar and
     * remaining work and time. Charge earlier work, including any prediction
     * of the incumbent, before constructing the search. Reserve room for export.
     */
    public static GraphProposal propose(ScientificSearch search, double[][] x, double[] y,
                                        Optional<double[]> previous) {
        return propose(search, x, y, previous, search.budget().start());
    }

    static GraphProposal propose(ScientificSearch search, double[][] x, double[] y,
                                 Optional<double[]> previous, EquationSearchDeadline clock) {
        return propose(search, x, y, previous, clock, false);
    }

    /**
     * Short-window alternative. Protect training fits whose residual norm is
     * within 5% of the centered target norm, and keep half the remaining time
     * for finishing and export. Works with either depth or linked branches.
     * Always account for preprocessing and enforce a final external deadline.
     */
    public static GraphProposal proposeCompact(ScientificSearch search, double[][] x, double[] y,
                                               Optional<double[]> previous) {
        return propose(search, x, y, previous, search.budget().start(), true);
    }

    static GraphProposal propose(ScientificSearch search, double[][] x, double[] y,
                                 Optional<double[]> previous, EquationSearchDeadline clock, boolean compact) {
        return propose(search, x, y, previous, clock, compact, compact ? SIMPLE : STANDARD);
    }

    /**
     * Supply the count of nonintegral coefficients in the previous model.
     * With four or more, challenge a potentially overfitted approximation,
     * but still protect near-exact fits and changes of origin or units.
     * This is a training-only routing heuristic, not evidence of equivalence.
     */
    public static GraphProposal proposeCompact(ScientificSearch search, double[][] x, double[] y,
                                               Optional<double[]> previous, int fractionalCoefficients) {
        return propose(search, x, y, previous, search.budget().start(), true,
                warrantsPrecisionCheck(fractionalCoefficients) ? STANDARD : SIMPLE);
    }

    /**
     * Short-window continuation for high-precision training data. With four
     * or more nonintegral coefficients, protect a residual norm up to 1e-10
     * of the centered target norm. Simpler models retain the 5% threshold.
     * In both cases the pointwise checks, including offset and scale, allow
     * an absolute error of 1e-11 plus 1e-10 times the absolute target value.
     * Keep the previous answer unless a proposal passes independent validation.
     */
    public static GraphProposal proposePrecise(ScientificSearch search, double[][] x, double[] y,
                                               Optional<double[]> previous, int nonintegralCoefficients) {
        return propose(search, x, y, previous, search.budget().start(), true, precise(nonintegralCoefficients));
    }

    private record Tolerance(double norm, double absolute, double relative) {}
    private static final Tolerance STANDARD = new Tolerance(1e-4, 1e-8, 1e-6);
    private static final Tolerance SIMPLE = new Tolerance(0.05, 1e-8, 1e-6);
    private static final Tolerance PRECISE = new Tolerance(1e-10, 1e-11, 1e-10);
    private static final Tolerance SIMPLE_PRECISE = new Tolerance(0.05, 1e-11, 1e-10);

    /**
     * Optional prefilter for callers with very little time left. Count the
     * nonintegral coefficients before evaluating the previous model. Callers
     * can skip the entire precision pass for simpler models to save that cost.
     * A false result alone says nothing about the fit of the model.
     */
    public static boolean warrantsPrecisionCheck(int fractionalCoefficients) {
        if (fractionalCoefficients < 0) throw new IllegalArgumentException("negative coefficient count");
        return fractionalCoefficients >= 4;
    }

    /**
     * Conservative prefilter for a separate precision pass. Allow at least
     * ten milliseconds before predicting the old model. Charge its evaluation
     * and pass only the new remaining budget to {@link #proposePrecise}.
     * The margin is a heuristic, not a deadline guarantee.
     */
    public static boolean warrantsPrecisionCheck(Duration remainingCpu, int fractionalCoefficients) {
        if (remainingCpu.isNegative()) throw new IllegalArgumentException("negative CPU time");
        return warrantsPrecisionCheck(fractionalCoefficients) && remainingCpu.compareTo(Duration.ofMillis(10)) >= 0;
    }

    private static Tolerance precise(int fractionalCoefficients) {
        return warrantsPrecisionCheck(fractionalCoefficients) ? PRECISE : SIMPLE_PRECISE;
    }

    private static GraphProposal propose(ScientificSearch search, double[][] x, double[] y,
                                         Optional<double[]> previous, EquationSearchDeadline clock,
                                         boolean compact, Tolerance tolerance) {
        Objects.requireNonNull(previous);
        EquationCandidateContext.checkObservations(x, y);
        if (previous.isPresent() && previous.get().length != y.length) {
            throw new IllegalArgumentException("expected one prediction per training row");
        }
        if (clock.remainingNanos() < (compact ? 2_000_000L : 6_000_000L)) return GraphProposal.empty(clock.stopRequested());
        if (previous.isPresent() && protects(y, previous.get(), tolerance)) {
            return GraphProposal.empty(clock.stopRequested());
        }
        long left = clock.remainingNanos();
        if (left < (compact ? 1_200_000L : 4_000_000L)) return GraphProposal.empty(clock.stopRequested());
        var phase = clock;
        if (clock.limited()) {
            long reserve = compact ? left / 2 : Math.min(5_000_000L, left / 3);
            if (compact) search = search.withGraphCapacity((int) Math.min(search.graph().capacity(),
                    Math.max(2048, left / 1150)));
            phase = new EquationSearchDeadline(left - reserve, () -> -clock.remainingNanos(), clock);
        }
        var result = GraphSearch.propose(search, x, y, phase);
        return clock.stopRequested() ? GraphProposal.empty(true) : result;
    }

    /**
     * Protect a close fit, or a match up to a global offset or scale.
     * This is an eligibility test. It never certifies symbolic equivalence.
     */
    public static boolean protects(double[] y, double[] previous) {
        return protects(y, previous, STANDARD);
    }

    static boolean protectsPrecise(double[] y, double[] previous, int fractionalCoefficients) {
        return protects(y, previous, precise(fractionalCoefficients));
    }

    static boolean protects(double[] y, double[] previous, double relativeError) {
        return protects(y, previous, new Tolerance(relativeError, STANDARD.absolute(), STANDARD.relative()));
    }

    private static boolean protects(double[] y, double[] previous, Tolerance limits) {
        if (y.length == 0 || y.length != previous.length) {
            throw new IllegalArgumentException("expected nonempty paired predictions");
        }
        double scale = 0;
        int pivot = 0;
        boolean finite = true;
        for (int i = 0; i < y.length; i++) {
            if (!Double.isFinite(y[i])) throw new IllegalArgumentException("nonfinite target");
            finite &= Double.isFinite(previous[i]);
            scale = Math.max(scale, Math.abs(y[i]));
            if (Math.abs(previous[i]) > Math.abs(previous[pivot])) pivot = i;
        }
        if (!finite) return false;
        if (scale == 0) return true;
        double mean = 0, offset = 0;
        for (int i = 0; i < y.length; i++) {
            mean += y[i] / scale;
            offset += (y[i] - previous[i]) / y.length;
        }
        mean /= y.length;
        double ratio = previous[pivot] == 0 ? Double.NaN : y[pivot] / previous[pivot];
        double residual = 0, variance = 0;
        boolean exact = true, shifted = true, scaled = true;
        for (int i = 0; i < y.length; i++) {
            double t = y[i] / scale;
            double error = t - previous[i] / scale;
            residual += error * error;
            variance += (t - mean) * (t - mean);
            double tolerance = limits.absolute() + limits.relative() * Math.abs(y[i]);
            exact &= Math.abs(previous[i] - y[i]) <= tolerance;
            shifted &= Math.abs(previous[i] + offset - y[i]) <= tolerance;
            scaled &= Math.abs(previous[i] * ratio - y[i]) <= tolerance;
        }
        return exact || shifted || scaled || residual <= limits.norm() * limits.norm() * variance;
    }
}
