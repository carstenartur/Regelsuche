package de.regelsuche.math.algorithms.scientific;

import java.util.function.LongSupplier;

/** Conservative decision on already evaluated fitting predictions. During export
 * a model may differ from the internal top formula. Protect that exported model. */
public final class IncumbentGuard {
    private IncumbentGuard() {}

    /** A challenger must improve the worst scaled residual by at least a factor of two.
     * Keep an already accurate incumbent and reject incomplete or non-finite challengers. */
    public static boolean replace(double[] observed, double[] incumbent, double[] challenger,
                                  LongSupplier clock, long deadline) {
        if (observed.length == 0 || incumbent.length != observed.length || challenger.length != observed.length)
            throw new IllegalArgumentException("inconsistent prediction vectors");
        double before = 0;
        double after = 0;
        for (int i = 0; i < observed.length; i++) {
            if ((i & 31) == 0 && (clock.getAsLong() >= deadline || Thread.currentThread().isInterrupted()))
                return false;
            if (!Double.isFinite(observed[i]) || !Double.isFinite(challenger[i])) return false;
            double scale = 1 + Math.abs(observed[i]);
            double old = Double.isFinite(incumbent[i]) ? Math.abs(incumbent[i] - observed[i])/scale
                    : Double.POSITIVE_INFINITY;
            before = Math.max(before, old);
            after = Math.max(after, Math.abs(challenger[i] - observed[i])/scale);
        }
        return before > 1e-8 && Double.isFinite(after) && after < before*0.5 && clock.getAsLong() < deadline;
    }
}
