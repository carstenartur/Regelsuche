package de.regelsuche.math.algorithms.scientific;

import java.util.function.ToDoubleFunction;

/** Post-hoc diagnostic only. A reference evaluator must never be supplied to the search.
 * Cyclic shifts stay inside the marginal sample support but may violate joint constraints. */
public final class OmittedInputAudit {
    private OmittedInputAudit() {}

    public enum Signal { FIXED, UNRESOLVED, BELOW_TOLERANCE, VISIBLE, INVALID_DOMAIN }

    public static Signal probe(ToDoubleFunction<double[]> reference, double[][] rows, int column,
                               double absolute, double relative) {
        if (rows.length < 2 || column < 0 || !Double.isFinite(absolute) || !Double.isFinite(relative)
                || absolute < 0 || relative < 0) throw new IllegalArgumentException("probe");
        boolean varies = false, differs = false, visible = false;
        for (int i = 0; i < rows.length; i++) {
            double[] row = rows[i].clone();
            double a = reference.applyAsDouble(row);
            double shifted = rows[(i + 1) % rows.length][column];
            varies |= shifted != row[column];
            row[column] = shifted;
            double b = reference.applyAsDouble(row);
            if (!Double.isFinite(a) || !Double.isFinite(b)) return Signal.INVALID_DOMAIN;
            differs |= a != b;
            visible |= Math.abs(a - b) > absolute + relative * Math.abs(a);
        }
        if (!varies) return Signal.FIXED;
        if (!differs) return Signal.UNRESOLVED;
        return visible ? Signal.VISIBLE : Signal.BELOW_TOLERANCE;
    }
}
