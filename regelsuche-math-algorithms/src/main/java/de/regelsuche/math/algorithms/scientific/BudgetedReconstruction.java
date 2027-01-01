package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Optional allocation of a measured island window. No target identifiers or external samples. */
public final class BudgetedReconstruction {
    public enum Path { WEAK_OSCILLATOR, POWERS, PAIR, RECURSIVE }
    public record Proposal(ScientificFormula formula, Path path, double error, long readyNanos) {}
    private record Column(ScientificFormula f, double[] z, double mean, double variance, double covariance) {
        double priority() { return Math.abs(covariance) / Math.sqrt(variance); }
    }

    private final double[][] x;
    private final double[] y;
    private final LongSupplier clock;
    private final long start;
    private final long until;
    private double mean;
    private double variance;
    private int count;
    private Proposal best;
    private Path omitted;

    /** Keep evolutionary search for short single-axis samples with little support for regression. */
    public static boolean retainIslands(int rows, int dimensions) {
        if (rows < 1 || dimensions < 1) throw new IllegalArgumentException("dimensions");
        return dimensions == 1 && rows < 24;
    }

    /** Repeated measurements provide no new locations for identifying a univariate law. */
    public static boolean retainIslands(double[][] x) {
        if (retainIslands(x.length,x[0].length)) return true;
        if (x[0].length != 1) return false;
        var support = new java.util.HashSet<Double>();
        for (double[] row : x) {
            support.add(row[0] == 0 ? 0.0 : row[0]);
            if (support.size() >= 24) return false;
        }
        return true;
    }

    private BudgetedReconstruction(double[][] x, double[] y, LongSupplier clock, long start, long until) {
        this.x = x;
        this.y = y;
        this.start = start;
        this.until = until;
        this.clock = clock;
    }

    /** Clock and absolute deadline must use the same monotonic time base. */
    public static Optional<Proposal> search(double[][] x, double[] y, LongSupplier clock, long until) {
        return search(x,y,clock,until,null);
    }

    static Optional<Proposal> search(double[][] x, double[] y, LongSupplier clock, long until, Path omitted) {
        long start = clock.getAsLong();
        if (start >= until || x.length < 10) return Optional.empty();
        EquationCandidateContext.checkObservations(x, y);
        var task = new BudgetedReconstruction(x, y, clock, start, until);
        task.omitted = omitted;
        task.run();
        return Optional.ofNullable(task.best);
    }

    private boolean done() {
        return clock.getAsLong() >= until || Thread.currentThread().isInterrupted()
                || best != null && best.error() < 1e-12;
    }

    // Every fifth row is reserved for confirmation. A later unsuccessful attempt cannot erase a result.
    private void offer(ScientificFormula f, Path path) {
        if (path == omitted || f == null || done()) return;
        double fit = 0, validation = 0;
        for (int i = 0; i < y.length; i++) {
            double e = f.applyAsDouble(x[i]) - y[i];
            if (i % 5 == 4) validation += e * e;
            else fit += e * e;
        }
        double error = Math.sqrt((fit + validation) / variance);
        if (!(error <= 0.023 && validation / (y.length - count) <= 0.0016 * variance / count)) return;
        long now = clock.getAsLong();
        if (now >= until) return;
        if (best == null || error < best.error() * 0.9 ||
                error <= best.error() * 1.02 && f.boundedOperationCount() < best.formula().boundedOperationCount())
            best = new Proposal(f, path, error, now - start);
    }

    private Column column(ScientificFormula f) {
        double[] z = new double[y.length];
        double sum = 0, cov = 0, var = 0;
        for (int i = 0; i < z.length; i++) if (i % 5 != 4) {
            double v = f.applyAsDouble(x[i]);
            if (!Double.isFinite(v)) return null;
            sum += v;
            z[i] = v;
        }
        double m = sum / count;
        for (int i = 0; i < z.length; i++) if (i % 5 != 4) {
            double d = z[i] - m;
            var += d * d;
            cov += d * (y[i] - mean);
        }
        return var > 0 && Double.isFinite(var + cov) ? new Column(f,z,m,var,cov) : null;
    }

    private static double snap(double a) {
        if (Math.abs(a - Math.rint(a)) < 0.075) return Math.rint(a);
        for (int n = 2; n <= 32; n++) {
            double r = Math.rint(a*n) / n;
            if (Math.abs(a-r) < 1e-4) return r;
        }
        return a;
    }

    private void fit(Column u, Column v, Path path) {
        if (u == null || done()) return;
        double a = u.covariance / u.variance, b = 0;
        if (v != null) {
            double uv = 0;
            for (int i = 0; i < y.length; i++) if (i % 5 != 4)
                uv += (u.z[i] - u.mean) * (v.z[i] - v.mean);
            double det = u.variance * v.variance - uv * uv;
            if (!(det > 1e-10 * u.variance * v.variance)) return;
            a = (u.covariance * v.variance - v.covariance * uv) / det;
            b = (v.covariance * u.variance - u.covariance * uv) / det;
        }
        if (!(a * u.covariance + (v == null ? 0 : b * v.covariance) > 0.999 * variance)) return;
        double c = mean - a*u.mean - (v == null ? 0 : b*v.mean);
        for (int pass = 0; pass < 2 && !done(); pass++) {
            double left = pass == 0 ? snap(a) : a;
            double right = pass == 0 ? snap(b) : b;
            double offset = pass == 0 ? snap(c) : c;
            var f = SeparableFit.scale(u.f, left);
            if (f == null || left == 0) continue;
            if (v != null) {
                var g = SeparableFit.scale(v.f, right);
                if (g == null || right == 0) continue;
                f = f.add(g);
            }
            offer(SeparableFit.shift(f, offset), path);
        }
    }

    // Integrate y'' + w^2 y = constant against a compact test function with zero
    // mean. Apply the second difference to its weights, not to the noisy observations.
    private void weakOscillator() {
        int n = y.length;
        if (n < 24 || x[0].length != 1) return;
        double h = x[1][0] - x[0][0];
        if (!(h > 0)) return;
        for (int i = 2; i < n; i++)
            if (Math.abs(x[i][0] - x[0][0] - i*h) > 1e-7*h*n) return;
        int radius = Math.max(4, n/9);
        double xy = 0, xx = 0;
        for (int mid = radius + 1; mid + radius + 1 < n; mid += 2) {
            double a = 0, b = 0;
            for (int j = -radius; j <= radius; j++) {
                double t = (double) j/radius;
                double w = weight(t);
                a += w * y[mid+j];
                b += (weight(t+1.0/radius) - 2*w + weight(t-1.0/radius)) * y[mid+j];
            }
            xy += a*b;
            xx += a*a;
        }
        if (!(xx > 0)) return;
        double omega = Math.acos(Math.max(-1, Math.min(1,1+xy/(2*xx))))/h;
        int center = (int)Math.round(omega);
        for (int delta : new int[]{0,-1,1,-2,2}) {
            if (done()) return;
            int k = center + delta;
            if (k < 1 || k > 128 || k*h >= Math.PI) continue;
            var arg = literal(k).multiply(input(0));
            fit(column(arg.sin()),column(arg.cos()),Path.WEAK_OSCILLATOR);
        }
    }

    private static double weight(double t) {
        double v = Math.max(0,1-t*t);
        return t*v*v*v;
    }

    private void extend(List<Column> bank, ScientificFormula f, Path path) {
        if (done()) return;
        Column col = column(f);
        if (col == null) return;
        fit(col,null,path);
        bank.add(col);
    }

    private void run() {
        for (int i = 0; i < y.length; i++) if (i % 5 != 4) {
            double d = y[i]-mean;
            mean += d / ++count;
            variance += d*(y[i]-mean);
        }
        if (!(variance > 0 && Double.isFinite(variance)) || done()) return;
        if (omitted != Path.WEAK_OSCILLATOR) weakOscillator();
        List<Column> bank = new ArrayList<>();
        long first = start + (until-start)/4;
        for (int j = 0; j < Math.min(x[0].length,8) && !done(); j++) {
            var u = input(j);
            for (var f : List.of(u,u.sin(),u.cos(),u.sqrt(),u.exp(),u.tanh(),u.atan(),u.log(),
                    u.add(literal(1)).log(),literal(1).divide(u.add(literal(1))),u.abs()))
                extend(bank,f,Path.PAIR);
            for (int k = 2; k <= 16 && !done() && clock.getAsLong()<first; k++) {
                extend(bank,u.pow(literal(k)),Path.POWERS);
                extend(bank,literal(k).pow(u),Path.POWERS);
            }
        }
        if (omitted == Path.RECURSIVE) { expand(bank,1); return; }
        // Raw coordinates survive screening even when high powers of a single axis
        // dominate the marginal correlations.
        for (int j = 0; j < Math.min(x[0].length,8) && !done(); j++)
            for (int k = j+1; k < Math.min(x[0].length,8) && !done(); k++) {
                var a = input(j);
                var b = input(k);
                extend(bank,a.add(b).sin(),Path.RECURSIVE);
                extend(bank,a.add(b).cos(),Path.RECURSIVE);
                extend(bank,a.multiply(b).exp(),Path.RECURSIVE);
                extend(bank,a.multiply(b).sin(),Path.RECURSIVE);
                extend(bank,a.multiply(b).cos(),Path.RECURSIVE);
            }
        expand(bank, 2);
    }

    // Keep competing subtrees and compose the best correlated terms with one another.
    private void expand(List<Column> bank, int depth) {
        if (depth == 0 || done()) return;
        bank.sort(Comparator.comparingDouble(Column::priority).reversed());
        int width = Math.min(bank.size(),depth == 2 ? 32 : 16);
        List<Column> next = new ArrayList<>(bank.subList(0,width));
        for (int i = 0; i < width && !done(); i++) {
            Column a = bank.get(i);
            for (int j = i+1; j < width && !done(); j++) fit(a,bank.get(j),Path.PAIR);
        }
        if (omitted == Path.RECURSIVE) return;
        for (int i = 0; i < Math.min(12,width) && !done(); i++) {
            var a = bank.get(i).f;
            for (int j = 0; j < width && !done(); j++) if (i != j) {
                var b = bank.get(j).f;
                if (i < j) {
                    extend(next,a.multiply(b),Path.RECURSIVE);
                    extend(next,a.add(b).sin(),Path.RECURSIVE);
                    extend(next,a.multiply(b).exp(),Path.RECURSIVE);
                }
                extend(next,a.divide(literal(1).add(b)),Path.RECURSIVE);
            }
        }
        expand(next,depth-1);
    }
}
