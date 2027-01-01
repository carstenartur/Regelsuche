package de.regelsuche.math.algorithms.scientific;

/** Shared replay on the original observations, followed by a check over their whole input box. */
abstract class ExactReplay {
    final double[][] x;
    final double[] y, lo, hi;
    final EquationSearchDeadline deadline;
    private final double tolerance;

    ExactReplay(double[][] x, double[] y, EquationSearchDeadline deadline, double tolerance) {
        this.x = x;
        this.y = y;
        this.deadline = deadline;
        this.tolerance = tolerance;
        var range = bounds(x);
        lo = range.lo;
        hi = range.hi;
    }

    record Range(double[] lo, double[] hi) {}

    static Range bounds(double[][] x) {
        double[] lo = x[0].clone(), hi = lo.clone();
        for (var row : x) for (int j = 0; j < lo.length; j++) {
            lo[j] = Math.min(lo[j], row[j]);
            hi[j] = Math.max(hi[j], row[j]);
        }
        return new Range(lo, hi);
    }

    final boolean valid(ScientificFormula f) {
        if (deadline.stopRequested()) return false;
        for (int i = 0; i < y.length; i++) {
            double v = f.applyAsDouble(x[i]);
            if (!Double.isFinite(v) || Math.abs(v - y[i]) > tolerance * Math.abs(y[i]) + 1e-280) return false;
        }
        return FormulaDomain.finiteOn(f, lo, hi) && !deadline.stopRequested();
    }
}
