package de.regelsuche.math.algorithms.scientific;

import java.util.List;

/** Conditional numerical inverse on a user-specified continuous monotone branch.
 * Unbracketed roots, discontinuities failing the forward check and nonfinite rows give gaps. */
final class ScriptInverse {
    private ScriptInverse() {}

    static double[] solve(double[][] x, double[] targets, ScientificFormula f, List<String> args,
                          EquationSearchDeadline limit) {
        int column = Integer.parseInt(args.get(2));
        if (column >= x[0].length) throw new IllegalArgumentException("Unknown column " + column);
        double lo = Double.parseDouble(args.get(3)), hi = Double.parseDouble(args.get(4));
        var result = new double[targets.length];
        for (int i = 0; i < targets.length; i++) {
            if (limit.stopRequested()) throw new IllegalStateException("Budget exhausted");
            result[i] = root(f, x[i].clone(), column, targets[i], lo, hi);
        }
        return result;
    }

    static double root(ScientificFormula f, double[] row, int column, double target, double lo, double hi) {
        row[column] = lo;
        double a = f.applyAsDouble(row);
        row[column] = hi;
        double b = f.applyAsDouble(row);
        if (!Double.isFinite(a) || !Double.isFinite(b) || !Double.isFinite(target)
                || a == b || target < Math.min(a,b) || target > Math.max(a,b)) return Double.NaN;
        if (target == a) return lo;
        if (target == b) return hi;
        for (int i = 0; i < 128; i++) {
            double mid = lo * 0.5 + hi * 0.5;
            if (mid == lo || mid == hi) break;
            row[column] = mid;
            double v = f.applyAsDouble(row);
            if (!Double.isFinite(v) || v < Math.min(a,b) || v > Math.max(a,b)) return Double.NaN;
            if (v == target) return mid;
            if ((v < target) == (a < b)) { lo = mid; a = v; }
            else { hi = mid; b = v; }
        }
        double tolerance = 1e-10 * Math.max(1, Math.abs(target));
        if (Math.abs(a - target) <= tolerance) return lo;
        return Math.abs(b - target) <= tolerance ? hi : Double.NaN;
    }
}
