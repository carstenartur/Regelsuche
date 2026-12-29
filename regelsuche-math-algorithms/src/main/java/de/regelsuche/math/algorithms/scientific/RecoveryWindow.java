package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.function.LongSupplier;

/** One single-threaded, non-transferable time window. Preserve the incumbent on timeout. */
public final class RecoveryWindow {
    private RecoveryWindow() {}
    public record Result(ScientificFormula choice, String source, long elapsed, long ready) {}

    /** Only fitting observations may be passed here. Null choice means retain the old ranking. */
    public static Result allocate(double[][] x, double[] y, List<ScientificFormula> archive,
                                  double[] incumbent, long allowance, LongSupplier clock) {
        return allocate(x,y,archive,incumbent,allowance,clock,null);
    }

    static Result allocate(double[][] x, double[] y, List<ScientificFormula> archive,
                           double[] incumbent, long allowance, LongSupplier clock,
                           BudgetedReconstruction.Path omitted) {
        if (allowance < 0 || incumbent.length != y.length) throw new IllegalArgumentException("window");
        long start = clock.getAsLong();
        if (allowance < 50_000) return new Result(null,"keep",0,0);
        long end = Math.addExact(start,allowance);
        double loss = 0, mean = 0, total = 0;
        for (int i = 0; i < y.length; i++) {
            double e = incumbent[i]-y[i];
            loss += e*e;
            double d = y[i]-mean;
            mean += d/(i+1);
            total += d*(y[i]-mean);
        }
        if (!Double.isFinite(loss)) loss = Double.POSITIVE_INFINITY;
        ScientificFormula saved = null;
        long ready = 0;
        String source = "keep";
        for (var f : archive) {
            if (clock.getAsLong() >= end || Thread.currentThread().isInterrupted()) break;
            double error = 0;
            for (int i = 0; i < x.length; i++) {
                double d = f.applyAsDouble(x[i])-y[i];
                error += d*d;
            }
            long now = clock.getAsLong();
            if (now < end && error < loss && error <= 1e-24*total) {
                saved = f;
                ready = now-start;
                source = "restore";
                loss = error;
            }
        }
        if (loss > 1e-24*total && clock.getAsLong() < end) {
            // Reserve a small part of the window for final confirmation.
            var result = BudgetedReconstruction.search(x,y,clock,end-Math.min(100_000,allowance/10),omitted);
            if (result.isPresent()) {
                var p = result.get();
                double error = 0;
                for (int i = 0; i < x.length; i++) {
                    double d = p.formula().applyAsDouble(x[i])-y[i];
                    error += d*d;
                }
                long now = clock.getAsLong();
                if (now < end && error < loss && (error < 1e-20*total || error < 0.9*loss)) {
                    saved = p.formula();
                    source = p.path().name();
                    ready = now-start;
                }
            }
        }
        return new Result(saved,source,clock.getAsLong()-start,ready);
    }
}
