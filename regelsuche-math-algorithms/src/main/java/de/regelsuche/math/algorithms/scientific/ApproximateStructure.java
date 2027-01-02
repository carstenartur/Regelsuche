package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import java.util.ArrayList;
import java.util.List;

/** Enumerate shallow expression trees with a shared inner node. Fit scale and
 * offset by least squares instead of requiring pointwise exact agreement. */
final class ApproximateStructure {
    private ApproximateStructure() {}

    static SymbolicFit fit(Sample data, EquationSearchDeadline deadline) {
        return fit(data, deadline, ignored -> {});
    }

    static SymbolicFit fit(Sample data, EquationSearchDeadline deadline,
                           java.util.function.Consumer<ScientificFormula> retain) {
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
        record Candidate(ScientificFormula term, double loss) {}
        var candidates = new ArrayList<Candidate>();
        for (var root : roots) {
            var sin = root.sin();
            var exp = root.exp();
            for (var f : List.of(root, sin, root.cos(), root.tanh(), exp, root.abs(), root.sqrt(),
                    root.log(), root.multiply(sin), root.multiply(exp), sin.multiply(exp))) {
                if (deadline.stopRequested()) {
                    SearchTrace.record("term", "BUDGET", f, Double.NaN);
                    return null;
                }
                if (!data.domain().accepts(f)) {
                    SearchTrace.record("term", "DOMAIN", f, Double.NaN);
                    continue;
                }
                double error = residual(data, f);
                SearchTrace.record("term", Double.isFinite(error) ? "RANKED_SSE" : "DEGENERATE", f, error);
                if (Double.isFinite(error)) candidates.add(new Candidate(f, error));
            }
        }
        // Scaling and offset can invalidate the box even when the term itself is safe.
        candidates.sort(java.util.Comparator.comparingDouble(Candidate::loss));
        SymbolicFit first = null;
        for (var candidate : candidates) {
            if (deadline.stopRequested()) {
                SearchTrace.record("term", "REFIT_BUDGET", candidate.term(), candidate.loss());
                break;
            }
            try {
                var fit = SymbolicFit.fit(data.x(), data.y(), List.of(candidate.term()), 0);
                var formula = data.domain().certify(fit);
                if (first == null) first = fit;
                SearchTrace.record("term", "REFIT", formula, candidate.loss(), candidate.term());
                retain.accept(formula);
            } catch (ArithmeticException invalidFit) {
                SearchTrace.record("term", "REFIT_REJECTED", candidate.term(), candidate.loss());
            }
        }
        return first;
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
