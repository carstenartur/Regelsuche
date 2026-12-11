package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Weighted;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** Refits sparse additive supports after imposing proposed linear relations on their coefficients. */
final class LinkedAdditiveSearch {
    private LinkedAdditiveSearch() {}

    private record Term(String text, double coefficient, int cost, ToDoubleFunction<double[]> factor,
                        double[] observations) {
        boolean constant() { return observations == null; }
        double observed(int row) { return constant() ? 1 : observations[row]; }
    }

    static List<EquationModel> fit(List<Weighted> support, double offset, double[] y, double magnitude) {
        if (magnitude == 0) return List.of();
        var terms = new ArrayList<Term>();
        for (Weighted w : support) {
            var c = w.column();
            terms.add(new Term(c.expression(), w.slope(), c.complexity(), c.evaluate(), c.values()));
        }
        terms.sort(Comparator.comparing(Term::text));
        int frequencies = (int) support.stream().mapToInt(t -> t.column().frequencyAxis())
                .filter(axis -> axis >= 0).distinct().count();
        var result = new ArrayList<EquationModel>();
        double loss = freeLoss(terms, offset, y, magnitude);
        // This is a proposal screen. The two untouched validation folds compare predictive loss.
        double limit = 1.5 * loss + y.length * 1e-6;
        if (!Double.isFinite(limit)) return List.of();
        if (offset != 0 && Math.abs(offset / magnitude) <= 0.02) {
            refit(terms, CoefficientBlocks.independent(terms.size()), y, magnitude, limit, frequencies, result);
            propose(terms, y, magnitude, limit, frequencies, result);
        }
        if (offset != 0) terms.add(new Term("1", offset, 1, ScientificFormula.literal(1), null));
        propose(terms, y, magnitude, limit, frequencies, result);
        return result;
    }

    private static double freeLoss(List<Term> terms, double intercept, double[] y, double magnitude) {
        double sum = 0;
        for (int i = 0; i < y.length; i++) {
            double value = intercept;
            for (Term term : terms) value += term.coefficient * term.observed(i);
            double residual = value / magnitude - y[i] / magnitude;
            sum += residual * residual;
        }
        return sum;
    }

    private static void propose(List<Term> terms, double[] y, double magnitude, double limit, int frequencies,
                                List<EquationModel> result) {
        var coefficients = terms.stream().mapToDouble(Term::coefficient).toArray();
        for (int[][] partition : CoefficientBlocks.candidates(coefficients)) {
            refit(terms, partition, y, magnitude, limit, frequencies, result);
        }
    }

    private static void refit(List<Term> terms, int[][] partition, double[] y, double magnitude, double limit,
                              int frequencies, List<EquationModel> result) {
        int n = y.length;
        double[][] columns = new double[partition.length][2 * n];
        for (int j = 0; j < columns.length; j++) {
            if (!fillColumn(columns[j], terms, partition[j], n)) return;
        }
        // Paired rows (x,y),(-x,-y) make the implicit intercept zero, including when a block
        // contains a constant. Each coefficient therefore minimizes the original constrained loss.
        double[] response = new double[2 * n];
        for (int i = 0; i < n; i++) {
            response[i] = y[i];
            response[n + i] = -y[i];
        }
        double[] fitted = CenteredLeastSquares.solve(columns, response);
        double[] predicted = new double[n];
        for (int j = 0; j < fitted.length; j++) {
            if (!Double.isFinite(fitted[j]) || fitted[j] == 0) return;
            for (int i = 0; i < n; i++) predicted[i] += fitted[j] * observed(terms, partition[j], i);
        }
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double residual = predicted[i] / magnitude - y[i] / magnitude;
            sum += residual * residual;
        }
        if (sum <= limit) result.add(model(terms, partition, fitted, frequencies));
    }

    private static boolean fillColumn(double[] column, List<Term> terms, int[] weights, int n) {
        for (int i = 0; i < n; i++) {
            double value = observed(terms, weights, i);
            if (!Double.isFinite(value)) return false;
            column[i] = value;
            column[i + n] = -value;
        }
        return true;
    }

    private static double observed(List<Term> terms, int[] weights, int row) {
        double value = 0;
        for (int k = 0; k < weights.length; k++) {
            if (weights[k] != 0) value += weights[k] * terms.get(k).observed(row);
        }
        return value;
    }

    private record Component(int weight, ToDoubleFunction<double[]> factor) {}
    private record Block(String expression, int cost, double amplitude, List<Component> terms) {
        double predict(double[] x) {
            double sum = 0;
            for (Component term : terms) sum += term.weight * term.factor.applyAsDouble(x);
            return amplitude * sum;
        }
    }

    private static Block block(List<Term> terms, int[] weights, double scale) {
        var components = new ArrayList<Component>();
        var text = new StringBuilder();
        int cost = 0;
        for (int i = 0; i < weights.length; i++) {
            int weight = weights[i];
            if (weight == 0) continue;
            Term term = terms.get(i);
            components.add(new Component(weight, term.factor));
            if (!text.isEmpty()) {
                text.append(weight > 0 ? "+" : "-");
                cost++;
            }
            int magnitude = Math.abs(weight);
            if (magnitude != 1 && !term.constant()) {
                text.append(magnitude).append('*');
                cost += 2;
            }
            text.append(term.constant() ? Integer.toString(magnitude) : term.text);
            cost += term.cost;
        }
        String expression;
        if (components.size() == 1 && text.toString().equals("1")) {
            expression = Double.toString(scale);
        } else {
            expression = "(" + scale + ")*(" + text + ")";
            cost += 2;
        }
        return new Block(expression, cost, scale, List.copyOf(components));
    }

    private static EquationModel model(List<Term> terms, int[][] partition, double[] scales, int frequencies) {
        var blocks = new ArrayList<Block>();
        var expression = new StringBuilder();
        int complexity = partition.length - 1;
        for (int i = 0; i < partition.length; i++) {
            Block block = block(terms, partition[i], scales[i]);
            if (!expression.isEmpty()) expression.append('+');
            expression.append(block.expression);
            complexity += block.cost;
            blocks.add(block);
        }
        var portable = portable(blocks);
        if (portable != null) {
            return new EquationModel("linked_additive", expression.toString(), complexity, blocks.size() + frequencies, portable);
        }
        return new EquationModel("linked_additive", expression.toString(), complexity, blocks.size() + frequencies,
                x -> {
                    double sum = 0;
                    for (Block block : blocks) sum += block.predict(x);
                    return sum;
                });
    }

    private static ScientificFormula portable(List<Block> blocks) {
        var result = ScientificFormula.literal(0);
        for (Block block : blocks) {
            var sum = ScientificFormula.literal(0);
            for (Component component : block.terms) {
                if (!(component.factor instanceof ScientificFormula factor) || factor.portableTree().isEmpty()) return null;
                sum = sum.add(ScientificFormula.literal(component.weight).multiply(factor));
            }
            result = result.add(ScientificFormula.literal(block.amplitude).multiply(sum));
        }
        return result;
    }
}
