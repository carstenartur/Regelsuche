package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

/** Infers a polynomial from distinct fit abscissae and replays its rational values on unseen rows. */
final class ExactObservedPolynomial {
    private static final int MAX_DEGREE = 6;
    private static final int MAX_COLUMNS = 16;
    private static final double MAX_EXACT_INTEGER = 0x1.0p53;

    private ExactObservedPolynomial() {}

    static List<EquationModel> fit(double[][] x, double[] y, int[][] folds) {
        var targets = new ExactRational[y.length];
        for (int i = 0; i < y.length; i++) {
            targets[i] = observed(y[i]);
            if (targets[i] == null) return List.of();
        }
        var models = new ArrayList<EquationModel>();
        for (int col = 0; col < Math.min(MAX_COLUMNS, x[0].length); col++) {
            var points = fitPoints(x, targets, folds[0], col);
            if (points.size() < 3) continue;
            var coefficients = interpolate(points);
            if (coefficients.length == 1 || !representable(coefficients)) continue;
            if (!matches(coefficients, x, targets, col, folds[0])
                    || !matches(coefficients, x, targets, col, folds[1])
                    || !matches(coefficients, x, targets, col, folds[2])) continue;
            ScientificFormula formula = formula(coefficients, col);
            models.add(new EquationModel("observed_exact_polynomial", formula.expression(),
                    formula.boundedOperationCount() + 1, 0, formula));
        }
        return models;
    }

    private static TreeMap<ExactRational, ExactRational> fitPoints(double[][] x, ExactRational[] y, int[] fit, int col) {
        var points = new TreeMap<ExactRational, ExactRational>();
        for (int row : fit) {
            var value = observed(x[row][col]);
            if (value == null) {
                points.clear();
                break;
            }
            var previous = points.putIfAbsent(value, y[row]);
            if (previous != null && !previous.equals(y[row])) {
                points.clear();
                break;
            }
        }
        return points;
    }

    /** Bounded exact dyadic conversion. Decimal guesses and rounded integers are never snapped. */
    static ExactRational observed(double value) {
        if (!Double.isFinite(value) || Math.abs(value) > MAX_EXACT_INTEGER) return null;
        for (int bits = 0; bits <= 16; bits++) {
            double scaled = Math.scalb(value, bits);
            if (scaled == Math.rint(scaled)) {
                return bits == 0 ? ExactRational.integer((long) scaled)
                        : new ExactRational(BigInteger.valueOf((long) scaled), BigInteger.ONE.shiftLeft(bits));
            }
        }
        return null;
    }

    private static ExactRational[] interpolate(TreeMap<ExactRational, ExactRational> points) {
        // Reserve at least one distinct fit abscissa to test the interpolant independently.
        int count = Math.min(MAX_DEGREE + 1, points.size() - 1);
        var nodes = points.keySet().stream().limit(count).toArray(ExactRational[]::new);
        var differences = Arrays.stream(nodes).map(points::get).toArray(ExactRational[]::new);
        for (int order = 1; order < count; order++) {
            for (int i = count - 1; i >= order; i--) {
                differences[i] = differences[i].subtract(differences[i - 1]).divide(nodes[i].subtract(nodes[i - order]));
            }
        }
        ExactRational[] polynomial = {differences[count - 1]};
        for (int i = count - 2; i >= 0; i--) {
            var expanded = new ExactRational[polynomial.length + 1];
            Arrays.fill(expanded, ExactRational.ZERO);
            expanded[0] = differences[i];
            for (int j = 0; j < polynomial.length; j++) {
                expanded[j] = expanded[j].subtract(nodes[i].multiply(polynomial[j]));
                expanded[j + 1] = expanded[j + 1].add(polynomial[j]);
            }
            polynomial = expanded;
        }
        int length = polynomial.length;
        while (length > 1 && polynomial[length - 1].isZero()) length--;
        return Arrays.copyOf(polynomial, length);
    }

    static boolean representable(ExactRational[] coefficients) {
        return Arrays.stream(coefficients).allMatch(c -> c.numerator().abs().bitLength() <= 53
                && c.denominator().bitLength() <= 53);
    }

    private static boolean matches(ExactRational[] coefficients, double[][] x, ExactRational[] y, int col, int[] rows) {
        for (int row : rows) {
            var value = observed(x[row][col]);
            if (value == null) return false;
            var prediction = coefficients[coefficients.length - 1];
            for (int i = coefficients.length - 2; i >= 0; i--) {
                prediction = prediction.multiply(value).add(coefficients[i]);
            }
            if (!prediction.equals(y[row])) return false;
        }
        return true;
    }

    static ScientificFormula formula(ExactRational[] coefficients, int col) {
        long[] numerators = new long[coefficients.length];
        long[] denominators = new long[coefficients.length];
        for (int i = 0; i < coefficients.length; i++) {
            numerators[i] = coefficients[i].numerator().longValueExact();
            denominators[i] = coefficients[i].denominator().longValueExact();
        }
        return formula(numerators, denominators, col);
    }

    /** Both interpolation paths emit the same Horner tree from reduced, representable coefficients. */
    static ScientificFormula formula(long[] numerators, long[] denominators, int col) {
        var input = ScientificFormula.input(col);
        int degree = numerators.length - 1;
        var value = fraction(numerators[degree], denominators[degree]);
        boolean monic = numerators[degree] == 1 && denominators[degree] == 1;
        // With no power operator use dense Horner, including missing degrees, before validation.
        boolean sparse = SearchGrammar.current().allows(FormulaOperator.POWER);
        int previous = degree;
        for (int i = degree - 1; i >= 0; i--) {
            if (sparse && i > 0 && numerators[i] == 0) continue;
            int gap = previous - i;
            var power = gap == 1 ? input : input.pow(ScientificFormula.literal(gap));
            value = previous == degree && monic ? power : value.multiply(power);
            if (numerators[i] != 0) value = value.add(fraction(numerators[i], denominators[i]));
            previous = i;
        }
        return value;
    }

    private static ScientificFormula fraction(long n, long d) {
        var numerator = ScientificFormula.literal(n);
        return d == 1 ? numerator : numerator.divide(ScientificFormula.literal(d));
    }

    static ScientificFormula fraction(ExactRational coefficient) {
        return fraction(coefficient.numerator().longValueExact(), coefficient.denominator().longValueExact());
    }
}
