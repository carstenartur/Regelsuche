package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * Split the existing island or reconstruction window before either procedure starts.
 * This is a separate, optional fitting stage after the common discovery prefix.
 * Use a monotone nanosecond clock for the calling thread throughout one invocation.
 * Validation data and task identities do not belong in this API.
 */
public final class PortfolioWindow {
    public enum Path { KEEP, ISLAND, RECONSTRUCTION, COMPOSITION }

    /** A timed-out path cannot supply a proposal. Elapsed time includes any cooperative overrun. */
    public record Result(Optional<ScientificFormula> proposal, Path path, long reservedNanos,
                         long compositionNanos, long elapsedNanos, boolean expired) {
        public Result {
            Objects.requireNonNull(proposal);
            Objects.requireNonNull(path);
            if (reservedNanos < 0 || compositionNanos < 0 || elapsedNanos < compositionNanos
                    || proposal.isEmpty() != (path == Path.KEEP) || expired && proposal.isPresent()) {
                throw new IllegalArgumentException("inconsistent portfolio result");
            }
        }
    }

    private static final long MIN_WINDOW = 8_000_000L;
    private static final long MAX_SHARE = 8_000_000L;
    private final ScientificSearch search;

    public PortfolioWindow(CompositionPlan composition) {
        search = ScientificSearch.builder().composition(Objects.requireNonNull(composition)).build();
    }

    /** Maximum cost of the early attempt. The original search receives unused time back. */
    public long reservationNanos(long allowance) {
        if (allowance < 0) throw new IllegalArgumentException("negative allowance");
        return allowance < MIN_WINDOW || search.composition().trials() == 0 ? 0
                : Math.min(MAX_SHARE, allowance / 4);
    }

    /**
     * Dispatch before replacing an existing window. On false, leave the original
     * pipeline intact. For short univariate islands require separate locations for
     * validation, at least two points per validation fold and space for the full
     * composition share plus finalisation. This decision needs no response values.
     */
    public static boolean canReallocate(double[][] x, long allowance) {
        if (allowance < 0) throw new IllegalArgumentException("negative allowance");
        if (allowance < MIN_WINDOW || x.length < 10) return false;
        if (!BudgetedReconstruction.retainIslands(x)) return true;
        if (allowance < 4 * MAX_SHARE || x.length < 16 || x.length >= 24) return false;
        for (int i = 1; i < x.length; i++) {
            for (int j = 0; j < i; j++) {
                if (x[i][0] == x[j][0]) return false;
            }
        }
        return true;
    }

    /**
     * After a positive {@link #canReallocate} decision, use the portfolio's support rule to select the original procedure.
     * The incumbent vector and expression must describe the same predictor on x.
     * The optional formula archive is consumed by the reconstruction procedure.
     * On KEEP the caller retains its previously available candidate set.
     */
    public Result allocate(double[][] x, double[] y, double[] incumbent, String expression,
                           List<ScientificFormula> archive, long allowance, LongSupplier clock) {
        long start = clock.getAsLong();
        long reserved = reservationNanos(allowance);
        Objects.requireNonNull(archive);
        Objects.requireNonNull(expression);
        EquationCandidateContext.checkObservations(x, y);
        if (incumbent.length != y.length) throw new IllegalArgumentException("incumbent length");
        boolean islands = BudgetedReconstruction.retainIslands(x);
        if (!canReallocate(x, allowance)) reserved = 0;
        var total = new EquationSearchDeadline(Math.max(0, allowance - (clock.getAsLong() - start)), clock, null);
        long end = Math.addExact(start, allowance);
        long early = 0;
        if (reserved > 0 && y.length >= 10 && !total.stopRequested()) {
            long left = Math.max(0, reserved - (clock.getAsLong() - start));
            var deadline = new EquationSearchDeadline(left, clock, total);
            var proposed = compose(x, y, incumbent, deadline);
            early = clock.getAsLong() - start;
            if (proposed != null && early < reserved && !Thread.currentThread().isInterrupted()) {
                return result(proposed, Path.COMPOSITION, start, end, reserved, early, clock);
            }
        }
        // Cooperative inner fits can return after their deadline. Leave a quarter of
        // the island window for finalisation and to protect downstream procedures.
        long margin = islands ? Math.min(16_000_000L, allowance / 4)
                : Math.min(500_000L, allowance / 16);
        long remaining = end - clock.getAsLong() - margin;
        ScientificFormula proposal = null;
        if (remaining > 0 && !total.stopRequested()) {
            if (islands) {
                var bounded = new EquationSearchDeadline(remaining, clock, total);
                var raw = IslandSearch.searchWindow(x, y, incumbent, expression, bounded);
                if (raw != null && clock.getAsLong() < end) {
                    var finished = IslandSearch.finish(x, y, raw.formula().expression(), raw, total);
                    if (finished != null) proposal = finished.formula();
                }
            } else {
                proposal = RecoveryWindow.allocate(x, y, archive, incumbent, remaining, clock).choice();
            }
        }
        return result(proposal, islands ? Path.ISLAND : Path.RECONSTRUCTION, start, end, reserved, early, clock);
    }

    private static Result result(ScientificFormula f, Path path, long start, long end, long reserved,
                                 long early, LongSupplier clock) {
        long now = clock.getAsLong();
        boolean expired = now >= end || Thread.currentThread().isInterrupted();
        if (expired) f = null;
        return new Result(Optional.ofNullable(f), f == null ? Path.KEEP : path, reserved, early,
                now - start, expired);
    }

    /** Lock one candidate using only the fitting subset, then check all observations once. */
    private ScientificFormula compose(double[][] x, double[] y, double[] incumbent, EquationSearchDeadline deadline) {
        int[] fit = ValidationDesign.split(x)[0];
        int n = fit.length;
        double[][] fitX = new double[n][];
        double[] fitY = new double[n];
        boolean exact = true;
        for (int j = 0; j < n; j++) {
            int i = fit[j];
            fitX[j] = x[i];
            fitY[j] = y[i];
            double error = Math.abs(incumbent[i] - y[i]);
            if (!Double.isFinite(error) || error > 1e-11 * Math.abs(y[i]) + 32 * Math.ulp(y[i])) exact = false;
        }
        if (exact || deadline.stopRequested()) return null;
        var candidates = CompositionSearch.fit(search, fitX, fitY, deadline);
        if (candidates.isEmpty() || deadline.stopRequested()) return null;
        var f = candidates.getFirst().formula().orElseThrow();
        return CompositionSearch.matches(f, x, y, 1e-11) && !deadline.stopRequested() ? f : null;
    }
}
