package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/** Invert an outer response, fit its affine argument with Huber weights,
 * then rank candidates in the original measurement units on withheld rows. */
final class RobustInverse {
    private record Response(DoubleUnaryOperator inverse, UnaryOperator<ScientificFormula> forward) {}
    private static final Response[] RESPONSES = {
        new Response(v -> v, f -> f),
        new Response(v -> 1/v, f -> ScientificFormula.literal(1).divide(f)),
        new Response(Math::log, ScientificFormula::exp),
        new Response(Math::exp, ScientificFormula::log),
        new Response(Math::tan, ScientificFormula::atan)
    };

    record Result(ScientificFormula formula, long work) {}

    static Result search(EquationCandidateContext context, long limit, EquationSearchDeadline deadline) {
        double[][] x = context.measurements();
        double[] y = context.targets();
        int n = y.length;
        long cost = 64L * n;
        long used = 0;
        double best = Double.POSITIVE_INFINITY;
        ScientificFormula winner = null;
        if (n < 20) return new Result(null, 0);
        for (int j = 0; j < x[0].length; j++) {
            var v = ScientificFormula.input(j);
            for (var term : new ScientificFormula[]{v, v.sin(), v.cos(), v.multiply(v), v.log(), v.sqrt()}) {
                for (Response outer : RESPONSES) {
                    if (cost > limit-used || deadline.stopRequested()) return new Result(winner, used);
                    used += cost;
                    var fit = fit(term, outer, x, y);
                    if (fit == null) continue;
                    double error = 0, scale = 0;
                    for (int i = 0; i < n; i += 5) {
                        error += Math.abs(y[i]-fit.applyAsDouble(x[i]));
                        scale += Math.abs(y[i]);
                    }
                    if (Double.isFinite(scale) && error < 0.1*scale && error < best) {
                        best = error;
                        winner = fit;
                    }
                }
            }
        }
        return new Result(winner, used);
    }

    private static ScientificFormula fit(ScientificFormula term, Response outer, double[][] x, double[] y) {
        int n = y.length - (y.length+4)/5;
        double[] a = new double[n], b = new double[n], residual = new double[n];
        for (int i = 0, k = 0; i < y.length; i++) {
            if (i%5 == 0) continue;
            a[k] = term.applyAsDouble(x[i]);
            b[k] = outer.inverse.applyAsDouble(y[i]);
            if (!Double.isFinite(a[k]) || !Double.isFinite(b[k])) return null;
            k++;
        }
        double slope = 0, offset = 0, cutoff = Double.POSITIVE_INFINITY;
        for (int step = 0; step < 5; step++) {
            double sum = 0, mx = 0, my = 0, xx = 0, xy = 0;
            for (int i = 0; i < n; i++) {
                double w = Math.min(1, cutoff/Math.max(1e-15, Math.abs(b[i]-offset-slope*a[i])));
                sum += w;
                double dx = a[i]-mx;
                mx += dx*w/sum;
                my += (b[i]-my)*w/sum;
                xx += w*dx*(a[i]-mx);
                xy += w*dx*(b[i]-my);
            }
            slope = xy/xx;
            offset = my-slope*mx;
            if (!Double.isFinite(slope) || !Double.isFinite(offset)) return null;
            for (int i = 0; i < n; i++) residual[i] = Math.abs(b[i]-offset-slope*a[i]);
            Arrays.sort(residual);
            cutoff = Math.max(1e-14, 2*residual[n/2]);
        }
        return outer.forward.apply(term.multiply(ScientificFormula.literal(slope)).add(ScientificFormula.literal(offset)));
    }
}
