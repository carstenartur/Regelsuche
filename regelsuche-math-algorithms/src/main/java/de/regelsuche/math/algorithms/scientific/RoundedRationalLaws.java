package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

/** Generates rational coefficients on disjoint fit subsets, then checks all sampled response intervals. */
final class RoundedRationalLaws {
    static final String FAMILY = "rounded_rational_law";
    private static final SmallRatio ZERO = new SmallRatio(0, 1);

    private RoundedRationalLaws() {}

    static List<EquationModel> fit(double[][] x, double[] y, int[][] folds, double radius) {
        if (folds[0].length < 16) return List.of();
        var models = new LinkedHashMap<String, EquationModel>();
        var axes = new ArrayList<ScientificFormula>();
        for (int i = 0; i < Math.min(6, x[0].length); i++) axes.add(ScientificFormula.input(i));
        var designs = new ArrayList<List<ScientificFormula>>();
        designs.add(axes);
        for (int i = 0; i < axes.size(); i++) {
            var a = axes.get(i);
            designs.add(List.of(a));
            designs.add(List.of(a, a.multiply(a)));
            for (int j = i+1; j < axes.size(); j++) {
                var b = axes.get(j);
                var product = a.multiply(b);
                designs.add(List.of(product));
                designs.add(List.of(a, b, product));
            }
        }
        for (var terms : designs) {
            var a = propose(terms, x, y, folds[0], 0);
            if (a == null || !Arrays.equals(a, propose(terms, x, y, folds[0], 1))) continue;
            ScientificFormula formula = formula(terms, a);
            if (formula != null && matches(formula, x, y, radius)) {
                models.putIfAbsent(formula.expression(), new EquationModel(FAMILY, formula.expression(),
                        formula.boundedOperationCount() + 1, 0, formula));
            }
        }
        return List.copyOf(models.values());
    }

    private static SmallRatio[] propose(List<ScientificFormula> terms, double[][] x, double[] y, int[] fit, int parity) {
        int n = (fit.length + 1 - parity) / 2;
        if (n <= terms.size() + 1) return null;
        double[][] columns = new double[terms.size()][n];
        double[] response = new double[n];
        for (int i = 0; i < n; i++) {
            int row = fit[2*i + parity];
            response[i] = y[row];
            for (int j = 0; j < terms.size(); j++) {
                columns[j][i] = terms.get(j).applyAsDouble(x[row]);
                if (!Double.isFinite(columns[j][i])) return null;
            }
        }
        double[] slopes = CenteredLeastSquares.solveFullRank(columns, response);
        if (slopes == null) return null;
        double intercept = 0;
        for (int i = 0; i < n; i++) {
            int row = fit[2*i + parity];
            double residual = y[row];
            for (int j = 0; j < terms.size(); j++) residual -= slopes[j] * terms.get(j).applyAsDouble(x[row]);
            intercept += residual / n;
        }
        var ratios = new SmallRatio[slopes.length + 1];
        for (int i = 0; i < ratios.length; i++) {
            double value = i == 0 ? intercept : slopes[i - 1];
            ratios[i] = Math.abs(value) < 0.002 ? ZERO : SmallRatio.near(value, 0.01);
            if (ratios[i] == null) return null;
        }
        return ratios;
    }

    private static ScientificFormula formula(List<ScientificFormula> terms, SmallRatio[] ratios) {
        ScientificFormula sum = null;
        for (int i = 0; i < terms.size(); i++) {
            SmallRatio c = ratios[i+1];
            if (c.numerator() == 0) continue;
            var term = terms.get(i);
            if (c.numerator() != 1 || c.denominator() != 1) term = fraction(c).multiply(term);
            sum = sum == null ? term : sum.add(term);
        }
        return sum == null || ratios[0].numerator() == 0 ? sum : fraction(ratios[0]).add(sum);
    }

    private static ScientificFormula fraction(SmallRatio ratio) {
        var top = ScientificFormula.literal(ratio.numerator());
        return ratio.denominator() == 1 ? top : top.divide(ScientificFormula.literal(ratio.denominator()));
    }

    private static boolean matches(ScientificFormula formula, double[][] x, double[] y, double radius) {
        for (int i = 0; i < y.length; i++) {
            double prediction = formula.applyAsDouble(x[i]);
            double error = Math.abs(prediction - y[i]);
            if (!Double.isFinite(error) || error - radius > 8 * Math.ulp(y[i])) return false;
        }
        return true;
    }
}
