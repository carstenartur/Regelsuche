package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.NavigableMap;
import java.util.TreeMap;

/** Small executable real constants. Suggestions are hypotheses, never exactness certificates. */
final class ConstantDictionary {
    private static final NavigableMap<Double, ScientificFormula> VALUES = new TreeMap<>();
    private static final ScientificFormula ONE = literal(1);
    static {
        var pi = literal(4).multiply(ONE.atan());
        var e = ONE.exp();
        for (var unit : new ScientificFormula[]{ONE, pi, e, pi.multiply(pi), literal(2).multiply(pi).sqrt()}) {
            scaled(unit);
            scaled(ONE.divide(unit));
            add(unit.log());
        }
        for (int i = 2; i <= 16; i++) {
            var root = literal(i).sqrt();
            scaled(root);
            for (int n = 1; n <= 6; n++) {
                for (int a = 1; a <= 4; a++) {
                    var term = literal(n).multiply(root).divide(literal(2));
                    add(literal(a).add(term));
                    add(literal(a).subtract(term));
                }
            }
            add(literal(i).log());
            add(root.log());
            for (int j = 1; j < i; j++) {
                var other = j == 1 ? ONE : literal(j).sqrt();
                algebraic(root.add(other));
                algebraic(root.subtract(other));
                add(literal(j).add(root));
                add(literal(j).add(root.divide(literal(2))));
            }
        }
        for (int denominator = 2; denominator <= 100; denominator++)
            for (int n = 1; n < denominator; n++) add(literal(n).divide(literal(denominator)));
    }

    private ConstantDictionary() {}

    private static void algebraic(ScientificFormula value) {
        add(value);
        add(value.log());
        add(value.divide(literal(2)));
        add(ONE.divide(value));
    }

    private static void scaled(ScientificFormula unit) {
        add(unit);
        for (int n = 1; n <= 12; n++) {
            var multiple = literal(n).multiply(unit);
            add(multiple);
            add(multiple.log());
            for (int d = 2; d <= 12; d++) add(multiple.divide(literal(d)));
        }
    }

    private static void add(ScientificFormula expression) {
        double value = expression.applyAsDouble(new double[0]);
        if (value == Math.rint(value) && value > 0 && value <= 100) expression = literal(value);
        if (Double.isFinite(value) && value > 0)
            VALUES.merge(value, expression, (a, b) -> a.boundedOperationCount() <= b.boundedOperationCount() ? a : b);
    }

    static ScientificFormula match(double value) {
        if (!Double.isFinite(value) || value == 0) return null;
        double target = Math.abs(value);
        double radius = target * 5e-12;
        var entries = VALUES.subMap(target - radius, true, target + radius, true);
        if (entries.isEmpty()) return null;
        // Algebraically identical constructions can differ by a few binary ulps.
        if (entries.lastKey() - entries.firstKey() > 16 * Math.ulp(target)) return null;
        ScientificFormula best = null;
        for (var f : entries.values())
            if (best == null || f.boundedOperationCount() < best.boundedOperationCount()) best = f;
        return value < 0 ? literal(-1).multiply(best) : best;
    }
}
