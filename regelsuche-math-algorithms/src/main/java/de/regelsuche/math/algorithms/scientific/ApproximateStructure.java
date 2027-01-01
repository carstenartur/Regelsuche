package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import java.util.ArrayList;
import java.util.List;

/** Enumerate shallow expression trees with a shared inner node. Fit scale and
 * offset by least squares instead of requiring pointwise exact agreement. */
final class ApproximateStructure {
    private ApproximateStructure() {}

    static SymbolicFit fit(Sample data, EquationSearchDeadline deadline) {
        var roots = new ArrayList<ScientificFormula>();
        for (int i = 0; i < data.x()[0].length; i++) {
            var a = ScientificFormula.input(i);
            roots.add(a);
            for (int j = 0; j < i; j++) {
                var b = ScientificFormula.input(j);
                roots.add(a.add(b));
                roots.add(a.subtract(b));
                roots.add(a.multiply(b));
            }
        }
        double best = Double.POSITIVE_INFINITY;
        ScientificFormula winner = null;
        for (var root : roots) {
            var sin = root.sin();
            var exp = root.exp();
            for (var f : List.of(root, sin, root.cos(), root.tanh(), exp, root.abs(), root.sqrt(),
                    root.log(), root.multiply(sin), root.multiply(exp), sin.multiply(exp))) {
                if (deadline.stopRequested()) return null;
                if (!data.domain().accepts(f)) continue;
                double error = residual(data, f);
                if (error < best) {
                    best = error;
                    winner = f;
                }
            }
        }
        return winner == null ? null : SymbolicFit.fit(data.x(), data.y(), List.of(winner), 0);
    }

    // Centered online covariance avoids a QR decomposition per proposed term.
    private static double residual(Sample data, ScientificFormula f) {
        double mx = 0, my = 0, xx = 0, xy = 0, yy = 0;
        for (int i = 0; i < data.y().length; i++) {
            double x = f.applyAsDouble(data.x()[i]);
            double y = data.y()[i];
            double dx = x - mx, dy = y - my;
            mx += dx / (i + 1);
            my += dy / (i + 1);
            xx += dx * (x - mx);
            xy += dx * (y - my);
            yy += dy * (y - my);
        }
        return xx > 0 && Double.isFinite(xx) && Double.isFinite(xy)
                ? Math.max(0, yy - xy / xx * xy) : Double.POSITIVE_INFINITY;
    }
}
