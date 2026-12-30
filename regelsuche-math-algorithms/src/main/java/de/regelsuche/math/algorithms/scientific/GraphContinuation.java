package de.regelsuche.math.algorithms.scientific;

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
        return propose(search, x, y, previous, clock, compact, 0);
    }

    /**
     * Supply the count of nonintegral coefficients in the previous model.
     * With four or more, challenge a potentially overfitted approximation,
     * but still protect near-exact fits and changes of origin or units.
     * This is a training-only routing heuristic, not evidence of equivalence.
     */
    public static GraphProposal proposeCompact(ScientificSearch search, double[][] x, double[] y,
                                               Optional<double[]> previous, int fractionalCoefficients) {
        return propose(search, x, y, previous, search.budget().start(), true, fractionalCoefficients);
    }

    private static GraphProposal propose(ScientificSearch search, double[][] x, double[] y,
                                         Optional<double[]> previous, EquationSearchDeadline clock,
                                         boolean compact, int fractionalCoefficients) {
        if (fractionalCoefficients < 0) throw new IllegalArgumentException("negative coefficient count");
        Objects.requireNonNull(previous);
        EquationCandidateContext.checkObservations(x, y);
        if (previous.isPresent() && previous.get().length != y.length) {
            throw new IllegalArgumentException("expected one prediction per training row");
        }
        if (clock.remainingNanos() < (compact ? 2_000_000L : 6_000_000L)) return GraphProposal.empty(clock.stopRequested());
        if (previous.isPresent() && protects(y, previous.get(), compact && fractionalCoefficients < 4 ? 0.05 : 1e-4)) return GraphProposal.empty(clock.stopRequested());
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
        return protects(y, previous, 1e-4);
    }

    static boolean protects(double[] y, double[] previous, double relativeError) {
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
            double tolerance = 1e-8 + 1e-6 * Math.abs(y[i]);
            exact &= Math.abs(previous[i] - y[i]) <= tolerance;
            shifted &= Math.abs(previous[i] + offset - y[i]) <= tolerance;
            scaled &= Math.abs(previous[i] * ratio - y[i]) <= tolerance;
        }
        return exact || shifted || scaled || residual <= relativeError * relativeError * variance;
    }
}
