package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/** The bounded set of bivariate and affine designs tested on exactly observed coordinates. */
final class ObservedPolynomialBases {
    private ObservedPolynomialBases() {}

    record Term(ScientificFormula expression, ExactRational[] values, int axes) {
        Term product(Term other) {
            var result = new ExactRational[values.length];
            for (int i = 0; i < result.length; i++) result[i] = values[i].multiply(other.values[i]);
            var text = this == other ? expression.pow(ScientificFormula.literal(2)) : expression.multiply(other.expression);
            return new Term(text, result, axes | other.axes);
        }
    }

    static List<List<Term>> designs(double[][] x, int[] fit) {
        var axes = new ArrayList<Term>();
        for (int col = 0; col < Math.min(16, x[0].length) && axes.size() < 6; col++) {
            var values = new ExactRational[x.length];
            for (int i = 0; i < x.length; i++) {
                values[i] = ExactObservedPolynomial.observed(x[i][col]);
                if (values[i] == null) break;
            }
            if (values[values.length - 1] != null && Arrays.stream(fit).anyMatch(i -> !values[i].equals(values[fit[0]]))) {
                axes.add(new Term(ScientificFormula.input(col), values, 1 << axes.size()));
            }
        }
        if (axes.size() < 2) return List.of();
        var bases = new LinkedHashSet<List<Term>>();
        bases.add(List.copyOf(axes));
        var squares = axes.stream().map(term -> term.product(term)).toList();
        for (int i = 0; i < axes.size(); i++) {
            for (int j = i+1; j < axes.size(); j++) {
                Term u = axes.get(i), v = axes.get(j);
                if (!independentlyVaried(u, v, fit)) continue;
                var mixed = u.product(v);
                bases.add(List.of(u, v));
                bases.add(List.of(mixed));
                bases.add(List.of(u, v, mixed));
                bases.add(List.of(u, v, squares.get(i), mixed, squares.get(j)));
            }
        }
        return List.copyOf(bases);
    }

    private static boolean independentlyVaried(Term u, Term v, int[] fit) {
        var x0 = u.values[fit[0]];
        var y0 = v.values[fit[0]];
        ExactRational dx = null, dy = null;
        for (int row : fit) {
            var x = u.values[row].subtract(x0);
            var y = v.values[row].subtract(y0);
            if (dx == null) {
                if (!x.isZero() || !y.isZero()) { dx = x; dy = y; }
            } else if (!dx.multiply(y).equals(dy.multiply(x))) {
                return true;
            }
        }
        return false;
    }
}
