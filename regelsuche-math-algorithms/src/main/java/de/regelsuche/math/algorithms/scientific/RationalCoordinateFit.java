package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/** Discrete hypotheses on the transformed fitting fold, validated later in the original response units. */
final class RationalCoordinateFit {
    private RationalCoordinateFit() {}

    static void variants(List<ScientificFormula> terms, double[][] values, double[] response,
                         ResidualSpectrumSearch.Fit free, String family, UnaryOperator<ScientificFormula> restore,
                         Consumer<EquationModel> accept) {
        int count = terms.size() + 1;
        var ratios = new SmallRatio[count];
        int available = 0;
        for (int i = 0; i < count; i++) {
            double coefficient = i == 0 ? free.intercept() : free.slopes()[i - 1];
            ratios[i] = Math.abs(coefficient) <= 1e-10 ? new SmallRatio(0, 1) : SmallRatio.near(coefficient, 1e-6);
            if (ratios[i] != null) available |= 1 << i;
        }
        for (int mask = available; mask != 0; mask = (mask - 1) & available) {
            var formula = restore.apply(refit(terms, values, response, ratios, mask));
            accept.accept(new EquationModel("rational_" + family, formula.expression(),
                    formula.operationCount() + 1, count - Integer.bitCount(mask), formula));
        }
    }

    private static ScientificFormula refit(List<ScientificFormula> terms, double[][] values,
                                            double[] response, SmallRatio[] ratios, int mask) {
        var remaining = response.clone();
        boolean fitIntercept = (mask & 1) == 0;
        var slopes = fitFreeSlopes(values, ratios, mask, remaining, fitIntercept);
        int next = 0;
        ScientificFormula sum = null;
        for (int i = 1; i < ratios.length; i++) {
            ScientificFormula weight;
            if ((mask & (1 << i)) != 0) {
                weight = fraction(ratios[i]);
            } else {
                double slope = slopes[next++];
                weight = ScientificFormula.literal(slope);
                subtractColumn(remaining, slope, values[i - 1]);
            }
            var term = weight.multiply(terms.get(i - 1));
            sum = sum == null ? term : sum.add(term);
        }
        double intercept = fitIntercept ? java.util.Arrays.stream(remaining).average().orElseThrow() : ratios[0].value();
        if (intercept == 0) return sum;
        var constant = fitIntercept ? ScientificFormula.literal(intercept) : fraction(ratios[0]);
        return constant.add(sum);
    }

    /** Remove fixed terms in input order before solving the unrestricted columns on the fitting fold. */
    private static double[] fitFreeSlopes(double[][] values, SmallRatio[] ratios, int mask,
                                           double[] remaining, boolean fitIntercept) {
        if (!fitIntercept) {
            double intercept = ratios[0].value();
            for (int j = 0; j < remaining.length; j++) remaining[j] -= intercept;
        }
        var features = new ArrayList<double[]>();
        for (int i = 1; i < ratios.length; i++) {
            if ((mask & (1 << i)) != 0) subtractColumn(remaining, ratios[i].value(), values[i - 1]);
            else features.add(values[i - 1].clone());
        }
        return CenteredLeastSquares.solve(features.toArray(double[][]::new), remaining.clone(), fitIntercept);
    }

    private static void subtractColumn(double[] remaining, double slope, double[] values) {
        for (int j = 0; j < remaining.length; j++) remaining[j] -= slope * values[j];
    }

    private static ScientificFormula fraction(SmallRatio r) {
        var numerator = ScientificFormula.literal(r.numerator());
        return r.denominator() == 1 ? numerator : numerator.divide(ScientificFormula.literal(r.denominator()));
    }

    static boolean compatible(EquationModel free, EquationModel fixed, double[][] x, double[] y, int[] rows) {
        for (int row : rows) {
            double a = free.predict(x[row]), b = fixed.predict(x[row]);
            if (!Double.isFinite(a) || !Double.isFinite(b)) return false;
            double error = Math.abs(a - y[row]);
            double allowance = Math.min(1e-5 * Math.abs(y[row]), Math.max(64 * Math.ulp(y[row]), error));
            double fixedError = Math.abs(b - y[row]);
            if (!Double.isFinite(error) || !Double.isFinite(fixedError) || fixedError - error > allowance) return false;
        }
        return true;
    }
}
