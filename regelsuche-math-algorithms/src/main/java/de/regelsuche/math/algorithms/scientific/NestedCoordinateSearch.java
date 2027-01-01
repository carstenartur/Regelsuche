package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.dot;
import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.unitDirection;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/** Matches two expression trees by their directions after removing the constant and the measured response. */
final class NestedCoordinateSearch {
    private static final int SCREEN = 24;
    private static final int MAX_TREES = 24_000;
    private static final int MAX_REFITS = 96;
    private static final int MAX_MODELS = 16;
    private final double[][] x;
    private final double[] y;
    private final double[][] probes = new double[SCREEN][];
    private final double[] response = new double[SCREEN];
    private final double[] axis = new double[SCREEN];
    private final Map<Long, List<Feature>> index = new HashMap<>();
    private final Map<String, EquationModel> models = new LinkedHashMap<>();
    private final SearchDiagnostics.Recorder trace;
    private int refits;

    private record Feature(ScientificFormula formula, double[] original, double[] direction) {}
    private enum Relation { SINGLE, SUM, PRODUCT, QUOTIENT, RECIPROCAL }

    private NestedCoordinateSearch(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        this.x = x;
        this.y = y;
        this.trace = trace;
        // Avoid 0/0 when screening products. All rows, including zeros, participate in fitting.
        int[] support = IntStream.range(0, y.length).filter(i -> y[i] != 0).toArray();
        boolean useSupport = support.length >= SCREEN;
        for (int i = 0; i < SCREEN; i++) {
            int row = useSupport ? support[i * (support.length - 1) / (SCREEN - 1)]
                    : i * (x.length - 1) / (SCREEN - 1);
            probes[i] = x[row];
            response[i] = y[row];
            axis[i] = y[row];
        }
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, new SearchDiagnostics(false).stage("nested_coordinate", 0));
    }

    static List<EquationModel> fit(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        if (x.length < 36 || x[0].length > 8) return List.of();
        var search = new NestedCoordinateSearch(x, y, trace);
        if (!unitDirection(search.axis)) return List.of();
        search.search();
        return List.copyOf(search.models.values());
    }

    private void search() {
        var trees = trees(x[0].length);
        // If f = a + b*g + c*y, the projections of f and g onto the orthogonal
        // complement of {1,y} have the same direction up to sign. No pairwise grid is needed.
        for (var tree : trees) {
            trace.proposed();
            var values = CoordinateDictionary.values(tree, probes);
            if (values == null) { trace.nonfiniteRejected(); continue; }
            if (!unitDirection(values)) { trace.screenRejected(); continue; }
            var direction = values.clone();
            if (!residual(direction)) {
                refit(Relation.SINGLE, tree, null);
                continue;
            }
            matchSum(new Feature(tree, values, direction));
            if (full()) return;
        }

        // y/f = a + b*g proposes a product. y*f = a + b*g + c*y allows a shifted denominator.
        for (var tree : trees) {
            if (full()) return;
            trace.proposed();
            var values = CoordinateDictionary.values(tree, probes);
            if (values == null) { trace.nonfiniteRejected(); continue; }
            query(tree, values, Relation.PRODUCT);
            query(tree, values, Relation.QUOTIENT);
        }
    }

    private void matchSum(Feature feature) {
        var matches = index.computeIfAbsent(key(feature.direction()), ignored -> new ArrayList<>());
        // A single extreme value can make unrelated columns look parallel even before projection.
        // Such pairs carry no independent information on the probes and must not consume the fit budget.
        for (var other : matches) {
            if (parallel(feature.original(), other.original())) return;
        }
        for (var other : matches) {
            if (parallel(feature.direction(), other.direction())) refit(Relation.SUM, feature.formula(), other.formula());
        }
        if (matches.size() < 4) matches.add(feature);
    }

    private boolean full() {
        return refits >= MAX_REFITS || models.size() >= MAX_MODELS;
    }

    private boolean residual(double[] direction) {
        double projection = dot(direction, axis);
        for (int i = 0; i < direction.length; i++) direction[i] -= projection * axis[i];
        double norm = Math.sqrt(dot(direction, direction));
        if (!(norm > 1e-10)) return false;
        for (int i = 0; i < direction.length; i++) direction[i] /= norm;
        return true;
    }

    private void query(ScientificFormula tree, double[] factor, Relation relation) {
        double[] target = transformed(response, factor, relation);
        if (target == null) return;
        if (!unitDirection(target) || !residual(target)) {
            // y*f = a + c*y corresponds to a constant numerator over a shifted denominator.
            if (relation == Relation.QUOTIENT) refit(Relation.RECIPROCAL, tree, null);
            return;
        }
        var matches = index.get(key(target));
        if (matches == null) { trace.screenRejected(); return; }
        for (var other : matches) {
            if (parallel(target, other.direction())) refit(relation, tree, other.formula());
        }
    }

    private static double[] transformed(double[] observations, double[] factor, Relation relation) {
        double[] result = new double[observations.length];
        for (int i = 0; i < result.length; i++) {
            result[i] = relation == Relation.PRODUCT ? observations[i] / factor[i] : observations[i] * factor[i];
            if (!Double.isFinite(result[i])) return null;
        }
        return result;
    }

    /** The key only shortlists pairs. All coordinates and all fitting rows are checked afterwards. */
    private static long key(double[] direction) {
        long result = 0;
        for (int i = 0; i < 4; i++) {
            result = (result << 15) | Math.round(10000 * Math.abs(direction[5 * i]));
        }
        return result;
    }

    private static boolean parallel(double[] a, double[] b) {
        return Math.abs(dot(a, b)) >= 1 - 1e-12;
    }

    private void refit(Relation relation, ScientificFormula f, ScientificFormula g) {
        if (full()) return;
        double[] first = CoordinateDictionary.values(f, x);
        double[] second = g == null ? null : CoordinateDictionary.values(g, x);
        if (first == null || g != null && second == null) { trace.fitRejected(); return; }
        if (relation == Relation.SUM && redundant(first, second)) { trace.screenRejected(); return; }
        double[] target = switch (relation) {
            case QUOTIENT, RECIPROCAL -> transformed(y, first, relation);
            default -> y;
        };
        if (target == null) { trace.fitRejected(); return; }
        if (relation == Relation.PRODUCT) {
            for (int i = 0; i < second.length; i++) {
                second[i] *= first[i];
                if (!Double.isFinite(second[i])) { trace.fitRejected(); return; }
            }
        }
        refits++;
        trace.refit();
        var ones = new double[x.length];
        Arrays.fill(ones, 1);
        double[][] columns = switch (relation) {
            case SINGLE -> new double[][]{ones, first};
            case SUM -> new double[][]{ones, first, second};
            case PRODUCT -> new double[][]{first, second};
            case QUOTIENT -> new double[][]{ones, second, y.clone()};
            case RECIPROCAL -> new double[][]{ones, y.clone()};
        };
        var free = CenteredLeastSquares.solveUncenteredFullRank(columns, target.clone());
        if (free == null || !Arrays.stream(free).allMatch(Double::isFinite)) { trace.fitFailed(); return; }
        if (!emit(relation, f, g, free, true)) emit(relation, f, g, free, false);
    }

    private static boolean redundant(double[] a, double[] b) {
        var left = a.clone();
        var right = b.clone();
        return !unitDirection(left) || !unitDirection(right) || parallel(left, right);
    }

    private boolean emit(Relation relation, ScientificFormula f, ScientificFormula g, double[] free, boolean restrict) {
        var factors = new ScientificFormula[free.length];
        int parameters = 0;
        for (int i = 0; i < free.length; i++) {
            double weight = free[i];
            if (restrict && Math.abs(weight) <= 1e-10) continue;
            var ratio = restrict ? SmallRatio.near(weight, 1e-7) : null;
            if (ratio == null) parameters++;
            factors[i] = ratio == null ? literal(weight) : RationalCoordinateFit.fraction(ratio);
        }
        var formula = compose(relation, f, g, factors);
        if (formula == null || !fits(formula)) { trace.fitRejected(); return false; }
        var model = new EquationModel("nested_coordinate", formula.expression(),
                formula.boundedOperationCount() + 1, parameters, formula);
        if (models.putIfAbsent(model.expression(), model) == null) trace.accepted();
        else trace.duplicate();
        return true;
    }

    private static ScientificFormula compose(Relation relation, ScientificFormula f, ScientificFormula g,
                                              ScientificFormula[] factors) {
        return switch (relation) {
            case SINGLE -> affine(factors, f);
            case SUM -> factors[1] == null || factors[2] == null ? null : affine(factors, f).add(scale(factors[2], g));
            case PRODUCT -> factors[1] == null ? null : f.multiply(affine(factors, g));
            case QUOTIENT -> factors[1] == null ? null : affine(factors, g).divide(shift(f, factors[2]));
            case RECIPROCAL -> factors[0] == null ? null : factors[0].divide(shift(f, factors[1]));
        };
    }

    private static ScientificFormula shift(ScientificFormula f, ScientificFormula offset) {
        return offset == null ? f : f.subtract(offset);
    }

    private static ScientificFormula affine(ScientificFormula[] factors, ScientificFormula f) {
        if (factors[1] == null) return null;
        var scaled = scale(factors[1], f);
        return factors[0] == null ? scaled : factors[0].add(scaled);
    }

    private static ScientificFormula scale(ScientificFormula factor, ScientificFormula term) {
        return factor.tree().equals(literal(1).tree()) ? term : factor.multiply(term);
    }

    private boolean fits(ScientificFormula formula) {
        for (int i = 0; i < x.length; i++) {
            double prediction = formula.applyAsDouble(x[i]);
            if (!Double.isFinite(prediction) || Math.abs(prediction - y[i]) >
                    1e-9 * Math.abs(y[i]) + 64 * Math.ulp(y[i])) return false;
        }
        return true;
    }

    private static List<ScientificFormula> trees(int width) {
        var leaves = new ArrayList<ScientificFormula>();
        for (int i = 0; i < width; i++) leaves.add(ScientificFormula.input(i));
        var axes = List.copyOf(leaves);
        var transforms = List.<UnaryOperator<ScientificFormula>>of(ScientificFormula::sqrt,
                ScientificFormula::log, ScientificFormula::sin, ScientificFormula::cos,
                ScientificFormula::exp, v -> literal(1).divide(v), v -> v.multiply(v));
        for (var transform : transforms) {
            for (var v : axes) leaves.add(transform.apply(v));
        }
        var trees = new ArrayList<>(leaves);
        for (var v : leaves) {
            append(trees, v);
            append(trees, literal(-1).multiply(v));
        }
        // Increasing maximum leaf index keeps raw and single-transform arguments inexpensive.
        for (int i = 0; i < leaves.size(); i++) {
            var a = leaves.get(i);
            for (int j = 0; j < i; j++) {
                var b = leaves.get(j);
                for (var argument : List.of(a.add(b), a.subtract(b), b.subtract(a), a.multiply(b),
                        a.divide(b), b.divide(a))) {
                    if (trees.size() + 8 > MAX_TREES) return trees;
                    append(trees, argument);
                }
            }
        }
        return trees;
    }

    private static void append(List<ScientificFormula> trees, ScientificFormula argument) {
        trees.addAll(List.of(argument, argument.sqrt(), argument.log(), argument.sin(), argument.cos(),
                argument.exp(), argument.multiply(argument), literal(1).divide(argument)));
    }
}
