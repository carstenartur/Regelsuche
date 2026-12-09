package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.dot;
import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.unitDirection;
import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.values;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Identify weights inside a shared factor or a denominator using only the fitting fold. */
final class InnerFactorSearch {
    private static final int PROBES = 24;
    private static final int FACTORS = 96;
    private static final int TERMS = 256;
    private static final int BUCKETS = 2048;
    private final double[][] x;
    private final double[] y;
    private final double[] response = new double[PROBES];
    private final List<Term> terms;
    private final Map<String, EquationModel> models = new LinkedHashMap<>();
    private int attempts;
    private final SearchDiagnostics.Recorder trace;

    private record Term(ScientificFormula formula, double[] probe) {}

    // Each term contributes a plain and a multiplied column. Reuse the index for each factor.
    private final double[][] directions = new double[2 * TERMS][PROBES];
    private final double[] projections = new double[2 * TERMS];
    private final int[] heads = new int[BUCKETS];
    private final int[] next = new int[2 * TERMS];

    private InnerFactorSearch(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        this.trace = trace;
        this.x = x;
        this.y = y;
        var rows = new double[PROBES][];
        for (int i = 0; i < PROBES; i++) {
            int row = i * (x.length - 1) / (PROBES - 1);
            rows[i] = x[row];
            response[i] = y[row];
        }
        terms = dictionary(rows);
    }

    private static List<Term> dictionary(double[][] rows) {
        var dictionary = new LinkedHashMap<Expr, Term>();
        var inputs = new ScientificFormula[rows[0].length];
        Arrays.setAll(inputs, ScientificFormula::input);
        var ops = List.<UnaryOperator<ScientificFormula>>of(ScientificFormula::sqrt,
                ScientificFormula::log, ScientificFormula::sin, ScientificFormula::cos, ScientificFormula::exp);
        for (var v : inputs) add(dictionary, v, rows);
        for (var op : ops) for (var v : inputs) add(dictionary, op.apply(v), rows);
        // Cycle through every outer operation and every input before repeating a pairing.
        for (int shift = 1; shift <= ops.size() && dictionary.size() < FACTORS; shift++) {
            for (int i = 0; i < ops.size(); i++) {
                var outer = ops.get((i + shift) % ops.size());
                for (var v : inputs) add(dictionary, outer.apply(ops.get(i).apply(v)), rows);
            }
        }
        new CoordinateDictionary(rows, CoordinateDictionary.Mode.EXPANDED).columns().stream()
                .map(CoordinateDictionary.Column::formula).filter(f -> !dictionary.containsKey(f.tree()))
                .sorted(Comparator.comparingInt(ScientificFormula::operationCount)).limit(TERMS - dictionary.size())
                .forEach(f -> dictionary.put(f.tree(), new Term(f, values(f, rows))));
        return List.copyOf(dictionary.values());
    }

    private static void add(Map<Expr, Term> dictionary, ScientificFormula f, double[][] rows) {
        var probe = values(f, rows);
        if (probe != null && unitDirection(probe.clone())) dictionary.put(f.tree(), new Term(f, probe));
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, new SearchDiagnostics(false).stage("inner_factor", 0));
    }

    static List<EquationModel> fit(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        if (x.length < 36 || x[0].length > 8 || !Arrays.stream(y).allMatch(Double::isFinite)) return List.of();
        var search = new InnerFactorSearch(x, y, trace);
        if (!unitDirection(search.response.clone())) return List.of();
        for (int i = 0; i < Math.min(FACTORS, search.terms.size()) && !search.full(); i++) {
            var factor = search.terms.get(i);
            search.pairs(factor, false);
            search.pairs(factor, true);
        }
        var factors = search.terms.stream().limit(FACTORS).map(Term::formula).toList();
        for (var model : ProjectedCoordinateSearch.fitInnerFactors(x, y, factors, trace)) {
            if (search.models.putIfAbsent(model.expression(), model) == null) trace.accepted();
            else trace.duplicate();
        }
        return List.copyOf(search.models.values());
    }

    private boolean full() {
        return attempts >= 64 || models.size() >= 12;
    }

    /**
     * Solve T = a + b Z + c G + d H, with each of G and H plain or multiplied by Z.
     * For products (T,Z) = (y,f), for quotients (T,Z) = (y*f,y).
     * Removing 1, Z and T leaves parallel residuals for G and H.
     */
    private void pairs(Term factor, boolean quotient) {
        trace.proposed();
        var z = quotient ? response : factor.probe();
        var axis = z.clone();
        var target = quotient ? product(response, factor.probe()) : response.clone();
        if (target == null) { trace.nonfiniteRejected(); return; }
        if (!unitDirection(axis) || !unitDirection(target) || !remove(target, axis)) {
            trace.screenRejected();
            return;
        }
        Arrays.fill(heads, -1);
        for (int i = 0; i < 2 * terms.size() && !full(); i++) {
            if (!project(i, z, axis, target)) continue;
            int slot = bucket(directions[i]);
            for (int j = heads[slot]; j != -1 && !full(); j = next[j]) {
                // Two response multiples alone can explain y*f by a tautology on every dataset.
                if (scaled(i) == quotient && scaled(j) == quotient) continue;
                if (independentMatch(i, j)) refit(factor.formula(), quotient, j, i);
            }
            next[i] = heads[slot];
            heads[slot] = i;
        }
    }

    private boolean project(int i, double[] z, double[] axis, double[] target) {
        var column = directions[i];
        var source = terms.get(i / 2).probe();
        if (scaled(i)) {
            if (!multiply(z, source, column)) return false;
        } else {
            System.arraycopy(source, 0, column, 0, PROBES);
        }
        if (!unitDirection(column) || !remove(column, axis)) return false;
        projections[i] = dot(column, target);
        return remove(column, target);
    }

    private static boolean scaled(int i) {
        return (i & 1) != 0;
    }

    private static int bucket(double[] direction) {
        int key = 0;
        for (int i = 0; i < PROBES; i += 5) key = 31 * key + (int) Math.round(1000 * Math.abs(direction[i]));
        return key & (BUCKETS - 1);
    }

    private boolean independentMatch(int i, int j) {
        double cosine = dot(directions[i], directions[j]);
        // Pairs already parallel before removing T carry no information about its coefficient.
        return Math.abs(cosine) >= 1 - 1e-12
                && Math.abs(projections[i] - Math.signum(cosine) * projections[j]) > 1e-9;
    }

    private static boolean remove(double[] column, double[] axis) {
        double scale = dot(column, axis);
        for (int i = 0; i < column.length; i++) column[i] -= scale * axis[i];
        double norm = Math.sqrt(dot(column, column));
        if (!(norm > 1e-9)) return false;
        for (int i = 0; i < column.length; i++) column[i] /= norm;
        return true;
    }

    private static double[] product(double[] a, double[] b) {
        var result = new double[a.length];
        return multiply(a, b, result) ? result : null;
    }

    private static boolean multiply(double[] a, double[] b, double[] result) {
        for (int i = 0; i < a.length; i++) {
            result[i] = a[i] * b[i];
            if (!Double.isFinite(result[i])) return false;
        }
        return true;
    }

    private void refit(ScientificFormula factor, boolean quotient, int i, int j) {
        double[] f = values(factor, x);
        double[] g = values(terms.get(i / 2).formula(), x);
        double[] h = values(terms.get(j / 2).formula(), x);
        if (f == null || g == null || h == null) { trace.fitRejected(); return; }
        attempts++;
        trace.refit();
        var z = quotient ? y : f;
        var ones = new double[x.length];
        Arrays.fill(ones, 1);
        var columns = new double[][]{ones, z.clone(), scaled(i) ? product(z, g) : g, scaled(j) ? product(z, h) : h};
        var target = quotient ? product(y, f) : y.clone();
        if (columns[2] == null || columns[3] == null || target == null) { trace.fitRejected(); return; }
        var w = CenteredLeastSquares.solveUncenteredFullRank(columns, target);
        if (w == null || !Arrays.stream(w).allMatch(Double::isFinite)) { trace.fitFailed(); return; }
        if (!emit(factor, quotient, i, j, w, true)) emit(factor, quotient, i, j, w, false);
    }

    private boolean emit(ScientificFormula f, boolean quotient, int i, int j, double[] weights, boolean simplify) {
        var sums = new ScientificFormula[2];
        int[] indices = {0, 1, i, j};
        int parameters = 0;
        for (int k = 0; k < weights.length; k++) {
            if (weights[k] == 0 || simplify && Math.abs(weights[k]) <= 1e-10) {
                if (k >= 2) return false;
                continue;
            }
            int index = indices[k];
            var ratio = simplify ? SmallRatio.near(weights[k], 1e-7) : null;
            if (ratio == null) parameters++;
            var term = weighted(k < 2 ? null : terms.get(index / 2).formula(), weights[k], ratio);
            int side = scaled(index) ? 1 : 0;
            sums[side] = sums[side] == null ? term : sums[side].add(term);
        }
        var formula = compose(f, quotient, sums[0], sums[1]);
        if (formula == null || !matches(formula)) { trace.fitRejected(); return false; }
        var model = new EquationModel("inner_factor", formula.expression(), formula.operationCount() + 1,
                parameters, formula);
        if (models.putIfAbsent(model.expression(), model) == null) trace.accepted();
        else trace.duplicate();
        return true;
    }

    private static ScientificFormula weighted(ScientificFormula term, double weight, SmallRatio ratio) {
        var coefficient = ratio == null ? literal(weight) : RationalCoordinateFit.fraction(ratio);
        if (term == null) return coefficient;
        return ratio != null && ratio.value() == 1 ? term : coefficient.multiply(term);
    }

    private static ScientificFormula compose(ScientificFormula f, boolean quotient, ScientificFormula plain,
                                             ScientificFormula multiplier) {
        if (quotient) return plain == null ? null : plain.divide(multiplier == null ? f : f.subtract(multiplier));
        var product = f.multiply(multiplier);
        return plain == null ? product : plain.add(product);
    }

    private boolean matches(ScientificFormula formula) {
        for (int i = 0; i < x.length; i++) {
            double prediction = formula.applyAsDouble(x[i]);
            if (!Double.isFinite(prediction) || Math.abs(prediction - y[i]) >
                    1e-9 * Math.abs(y[i]) + 64 * Math.ulp(y[i])) return false;
        }
        return true;
    }
}
