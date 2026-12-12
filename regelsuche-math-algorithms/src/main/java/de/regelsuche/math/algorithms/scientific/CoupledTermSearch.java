package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Column;
import de.regelsuche.math.algorithms.scientific.SparseAdditiveSearch.Weighted;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.UnaryOperator;

/** Sparse additive models over polynomials, unary responses and coordinate × response interactions. */
final class CoupledTermSearch {
    private static final String FAMILY = "coupled_terms";
    private static final int MAX_DIMENSIONS = 4;
    private static final int MAX_TERMS = 10;
    private static final int CANDIDATES_PER_SIZE_AND_LOSS = 3;

    private record Response(String pattern, int complexity, UnaryOperator<ScientificNativeProgram> function) {}
    private static final List<Response> RESPONSES = List.of(
            new Response("sin($)", 2, ScientificNativeProgram::sin),
            new Response("cos($)", 2, ScientificNativeProgram::cos),
            new Response("Abs($)", 2, ScientificNativeProgram::abs),
            new Response("Abs($)**(1/3)", 4, v -> v.abs().cbrt()),
            new Response("sqrt(Abs($))", 3, v -> v.abs().sqrt()),
            new Response("Abs($)**(2/3)", 4, v -> {
                var root = v.abs().cbrt();
                return root.multiply(root);
            }),
            new Response("exp(-Abs($))", 4, v -> v.abs().negate().exp()),
            new Response("log1p(Abs($))", 5, v -> v.abs().log1p()));

    private CoupledTermSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (x[0].length < 2 || x[0].length > MAX_DIMENSIONS || y.length < 12) return List.of();
        double magnitude = Arrays.stream(y).map(Math::abs).max().orElseThrow();
        if (magnitude == 0) return List.of();
        var dictionary = dictionary(x);
        var models = new ArrayList<>(ForwardEquationSearch.fitDictionary(x, y, dictionary.full, FAMILY));
        var fits = new SparseFits(y, magnitude);
        fits.search(dictionary.full);
        fits.search(dictionary.unary);
        // Isolate one directed interaction at a time. In correlated measurements several different
        // columns can imitate a single effect and dilute its coefficient in the joint fit.
        for (var pair : dictionary.pairs) {
            if (!pair.isEmpty()) {
                var restricted = new ArrayList<>(dictionary.unary);
                restricted.addAll(pair);
                fits.search(restricted);
            }
        }
        models.addAll(fits.candidates());
        models.addAll(TermExchangeSearch.fit(dictionary.full, y, magnitude, fits.relativeWeights));
        return models;
    }

    private record Dictionary(List<Column> full, List<Column> unary, List<List<Column>> pairs) {}

    private static Dictionary dictionary(double[][] x) {
        var full = SparseAdditiveSearch.polynomial(x);
        var unary = new ArrayList<Column>();
        var pairs = new ArrayList<List<Column>>();
        int dimensions = x[0].length;
        for (int i = 0; i < dimensions * dimensions; i++) pairs.add(new ArrayList<>());
        for (int j = 0; j < dimensions; j++) {
            int axis = j;
            SparseAdditiveSearch.addPowers(unary, x, axis);
            for (var response : RESPONSES) {
                String expression = response.pattern.replace("$", "x" + axis);
                var program = response.function.apply(ScientificNativeProgram.input(axis));
                Column transformed = SparseAdditiveSearch.addColumn(full, x, expression, response.complexity,
                        program);
                if (transformed != null) unary.add(transformed);
                for (int i = 0; i < dimensions; i++) {
                    int factor = i;
                    Column product = SparseAdditiveSearch.addColumn(full, x, "x" + i + "*" + expression,
                            2 + response.complexity, ScientificNativeProgram.input(factor).multiply(program));
                    if (product != null) pairs.get(i * dimensions + j).add(product);
                }
            }
        }
        return new Dictionary(full, unary, pairs);
    }

    private static double[] relativeWeights(double[] y, double magnitude) {
        double[] sorted = Arrays.stream(y).map(Math::abs).sorted().toArray();
        double floor = Math.max(sorted[y.length / 10], magnitude * 1e-6);
        if (floor == 0) floor = magnitude;
        double[] weights = new double[y.length];
        for (int i = 0; i < y.length; i++) weights[i] = floor / Math.max(floor, Math.abs(y[i]));
        return weights;
    }

    /** Fits within the training fold and bounds the shortlist before independent validation. */
    private static final class SparseFits {
        private final double[] y;
        private final double magnitude;
        private final double[] relativeWeights;
        private final List<List<Scored>> bySize = new ArrayList<>();
        private record Scored(EquationModel model, double squaredError, double weightedError) {}

        SparseFits(double[] y, double magnitude) {
            this.y = y;
            this.magnitude = magnitude;
            this.relativeWeights = relativeWeights(y, magnitude);
            for (int i = 0; i <= MAX_TERMS + 1; i++) bySize.add(new ArrayList<>());
        }

        void search(List<Column> columns) {
            if (columns.size() + 2 >= y.length) return;
            prune(columns, null);
            prune(columns, relativeWeights);
        }

        /** Backward elimination also finds groups that explain the response collectively. */
        private void prune(List<Column> active, double[] weights) {
            while (!active.isEmpty()) {
                var fitted = regress(active, y, weights == null, weights);
                if (fitted.isEmpty()) return;
                fitted.sort(Comparator.comparingDouble(Weighted::contribution).reversed());
                if (fitted.size() <= MAX_TERMS) {
                    double offset = weights == null ? SparseAdditiveSearch.intercept(fitted, y, magnitude) : 0;
                    if (Double.isFinite(offset)) score(fitted, offset);
                    // Fit the same support without a constant term; removing an estimated offset
                    // without refitting its slopes would describe a different regression.
                    var noOffset = regress(fitted.stream().map(Weighted::column).toList(), y, false, null);
                    if (!noOffset.isEmpty()) score(noOffset, 0);
                }
                int keep = fitted.size() <= MAX_TERMS ? fitted.size() - 1 : Math.max(MAX_TERMS, fitted.size() / 2);
                active = fitted.subList(0, keep).stream().map(Weighted::column).toList();
            }
        }

        private void score(List<Weighted> terms, double offset) {
            double[] predictions = new double[y.length];
            Arrays.fill(predictions, offset);
            for (var term : terms) {
                double[] values = term.column().values();
                for (int i = 0; i < y.length; i++) predictions[i] += values[i] * term.slope();
            }
            double loss = 0;
            double weightedLoss = 0;
            for (int i = 0; i < y.length; i++) {
                double error = predictions[i] / magnitude - y[i] / magnitude;
                loss += error * error;
                double weighted = error * relativeWeights[i];
                weightedLoss += weighted * weighted;
            }
            if (!Double.isFinite(loss)) return;
            var model = SparseAdditiveSearch.render(terms, offset, FAMILY);
            bySize.get(model.fittedParameterCount()).add(new Scored(model, loss, weightedLoss));
        }

        List<EquationModel> candidates() {
            var retained = new LinkedHashMap<String, EquationModel>();
            for (var group : bySize) {
                retain(group, Comparator.comparingDouble(Scored::squaredError), retained);
                retain(group, Comparator.comparingDouble(Scored::weightedError), retained);
            }
            return List.copyOf(retained.values());
        }

        private static void retain(List<Scored> group, Comparator<Scored> order,
                                   LinkedHashMap<String, EquationModel> retained) {
            group.sort(order.thenComparingInt(s -> s.model.complexity()).thenComparing(s -> s.model.expression()));
            var expressions = new HashSet<String>();
            for (var scored : group) {
                String expression = scored.model.expression();
                if (expressions.add(expression)) retained.putIfAbsent(expression, scored.model);
                if (expressions.size() >= CANDIDATES_PER_SIZE_AND_LOSS) break;
            }
        }
    }

    private static ArrayList<Weighted> regress(List<Column> columns, double[] y, boolean intercept, double[] weights) {
        double[][] matrix = new double[columns.size()][];
        for (int i = 0; i < columns.size(); i++) matrix[i] = columns.get(i).values().clone();
        double[] response = y.clone();
        if (weights != null) {
            for (double[] column : matrix) {
                for (int r = 0; r < response.length; r++) column[r] *= weights[r];
            }
            for (int r = 0; r < response.length; r++) response[r] *= weights[r];
        }
        double[] slopes = CenteredLeastSquares.solve(matrix, response, intercept);
        var fitted = new ArrayList<Weighted>();
        for (int i = 0; i < slopes.length; i++) {
            if (!Double.isFinite(slopes[i])) return new ArrayList<>();
            if (slopes[i] != 0) fitted.add(new Weighted(columns.get(i), slopes[i]));
        }
        return fitted;
    }
}
