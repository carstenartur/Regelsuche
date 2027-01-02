package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Joint QR fit of a symbolic basis. All centering and scaling belong to the current training fold. */
final class SymbolicFit {
    final List<ScientificFormula> terms;
    final double[] weights;
    final double intercept;

    SymbolicFit(List<ScientificFormula> terms, double[] weights, double intercept) {
        this.terms = List.copyOf(terms);
        this.weights = weights.clone();
        this.intercept = intercept;
    }

    static SymbolicFit fit(double[][] x, double[] y, List<ScientificFormula> terms, double penalty) {
        int n = y.length, p = terms.size();
        double center = Arrays.stream(y).average().orElseThrow();
        double[] target = new double[n + p];
        for (int i = 0; i < n; i++) target[i] = y[i] - center;
        double[][] columns = new double[p][n + p];
        double[] means = new double[p], scales = new double[p];
        for (int j = 0; j < p; j++) {
            double[] col = columns[j];
            for (int i = 0; i < n; i++) col[i] = terms.get(j).applyAsDouble(x[i]);
            double mean = Arrays.stream(col, 0, n).average().orElseThrow();
            double sum = 0;
            for (int i = 0; i < n; i++) {
                col[i] -= mean;
                sum += col[i] * col[i];
            }
            if (!Double.isFinite(sum)) throw new ArithmeticException("Unscalable column");
            means[j] = mean;
            scales[j] = sum > 0 ? Math.sqrt(sum / n) : 1;
            for (int i = 0; i < n; i++) col[i] /= scales[j];
            col[n + j] = Math.sqrt(penalty);
        }
        double[] beta = CenteredLeastSquares.solve(columns, target, false);
        for (int j = 0; j < p; j++) {
            beta[j] /= scales[j];
            center -= means[j] * beta[j];
        }
        return new SymbolicFit(terms, beta, center);
    }

    /** Balanced summation keeps the depth logarithmic, including interaction models. */
    ScientificFormula formula() {
        return formula(false);
    }

    ScientificFormula formula(boolean retainSlots) {
        var items = new ArrayList<ScientificFormula>();
        items.add(literal(intercept));
        for (int j = 0; j < weights.length; j++) {
            if (retainSlots) items.add(literal(weights[j]).multiply(terms.get(j)));
            else if (weights[j] == 1) items.add(terms.get(j));
            else if (weights[j] != 0) items.add(literal(weights[j]).multiply(terms.get(j)));
        }
        return sum(items, 0, items.size());
    }

    private static ScientificFormula sum(List<ScientificFormula> items, int lo, int hi) {
        if (hi - lo == 1) return items.get(lo);
        int mid = (lo + hi) >>> 1;
        return sum(items, lo, mid).add(sum(items, mid, hi));
    }
}
