package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.dot;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/** Partial regression on the fitting fold. Project out shared terms before looking for interactions. */
final class ProjectedCoordinateSearch {
    private static final int MAX_INTERACTIONS = 1024;
    private static final int MAX_TERMS = 10;
    private static final double DEPENDENCE = 1e-9;
    private final String family;
    private final SearchDiagnostics.Recorder trace;
    private final boolean reportModels;
    private final double[][] x;
    private final double[] y;
    private final List<Term> base = new ArrayList<>();
    private final List<double[]> directions = new ArrayList<>();
    private final Map<String, EquationModel> laws = new LinkedHashMap<>();

    private record Term(ScientificFormula formula, double[] values, boolean denominator) {
        Term timesResponse(double[] y) {
            double[] product = new double[y.length];
            for (int i = 0; i < y.length; i++) product[i] = y[i] * values[i];
            return new Term(formula, product, true);
        }
    }

    private record Residual(Term term, double[] direction, double correlation) {}

    private ProjectedCoordinateSearch(double[][] x, double[] y, String family,
            SearchDiagnostics.Recorder trace, boolean reportModels) {
        this.family = family;
        this.trace = trace;
        this.reportModels = reportModels;
        this.x = x;
        this.y = y;
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, new SearchDiagnostics(false).stage("projected_coordinate", 0));
    }

    static List<EquationModel> fit(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        if (x.length < 36 || x[0].length > 8 || magnitude(y) == 0) return List.of();
        var search = new ProjectedCoordinateSearch(x, y, "projected_coordinate", trace, true);
        search.search();
        return List.copyOf(search.laws.values());
    }

    /** Refit a screened support with unit denominator intercept on the entire fitting fold. */
    static EquationModel fitShared(double[][] x, double[] y, List<ScientificFormula> plain,
                                   List<ScientificFormula> denominator) {
        return fitShared(x, y, plain, denominator, new SearchDiagnostics(false).stage("shared_coordinate", 0));
    }

    static EquationModel fitShared(double[][] x, double[] y, List<ScientificFormula> plain,
            List<ScientificFormula> denominator, SearchDiagnostics.Recorder trace) {
        var search = new ProjectedCoordinateSearch(x, y, "shared_coordinate", trace, false);
        search.add(literal(1));
        // The probe already established independence. Keep both extras even when
        // the general dictionary's n/3 admission limit would discard the last one.
        for (var term : plain) {
            var values = CoordinateDictionary.values(term, x);
            if (values == null) { trace.fitRejected(); return null; }
            search.base.add(new Term(term, values, false));
        }
        for (var term : denominator) {
            var values = CoordinateDictionary.values(term, x);
            if (values == null) { trace.fitRejected(); return null; }
            var product = new Term(term, values, false).timesResponse(y);
            if (!Double.isFinite(magnitude(product.values()))) { trace.fitRejected(); return null; }
            search.base.add(product);
        }
        var target = search.base.getFirst().timesResponse(y);
        if (!search.refit(target, search.base)) return null;
        return search.laws.values().iterator().next();
    }

    /** Screen a sparse inner sum against one shared factor, reusing the rank-revealing fit. */
    static List<EquationModel> fitInnerFactors(double[][] x, double[] y, List<ScientificFormula> factors) {
        return fitInnerFactors(x, y, factors, new SearchDiagnostics(false).stage("inner_factor", 0));
    }

    static List<EquationModel> fitInnerFactors(double[][] x, double[] y, List<ScientificFormula> factors,
            SearchDiagnostics.Recorder trace) {
        var search = new ProjectedCoordinateSearch(x, y, "inner_factor", trace, false);
        search.add(literal(1));
        // Reserve half the independent columns for the products. Interleave transforms across inputs.
        var axes = new ScientificFormula[x[0].length];
        Arrays.setAll(axes, ScientificFormula::input);
        for (var v : axes) search.add(v);
        var transforms = List.<UnaryOperator<ScientificFormula>>of(ScientificFormula::sqrt,
                ScientificFormula::log, ScientificFormula::sin, ScientificFormula::cos,
                ScientificFormula::exp, v -> literal(1).divide(v));
        for (var transform : transforms) {
            for (var v : axes) if (search.base.size() < x.length / 6) search.add(transform.apply(v));
        }
        var target = search.base.getFirst().timesResponse(y);
        if (!search.explained(target)) search.factorSums(target, factors);
        return List.copyOf(search.laws.values());
    }

    private void factorSums(Term target, List<ScientificFormula> factors) {
        var background = List.copyOf(base);
        for (var f : factors) {
            var values = CoordinateDictionary.values(f, x);
            if (values == null) continue;
            // A quotient y = N/f is linear in all numerator weights, even when N has many terms.
            var numerator = new Term(f, values, false).timesResponse(y);
            if (explained(numerator)) refit(numerator, background);
            // A product can coexist with an additive background. No division at f = 0.
            add(f);
            for (int i = 1; i < background.size(); i++) add(f.multiply(background.get(i).formula));
            if (explained(target)) refit(target, base);
            base.subList(background.size(), base.size()).clear();
            directions.subList(background.size(), directions.size()).clear();
            if (laws.size() >= 8) break;
        }
    }

    private boolean explained(Term target) {
        var direction = scaled(target.values);
        return direction != null && project(direction) < DEPENDENCE;
    }

    private void search() {
        add(literal(1));
        for (int i = 0; i < x[0].length; i++) add(ScientificFormula.input(i));
        for (int i = 0; i < x[0].length; i++) {
            var v = ScientificFormula.input(i);
            for (var f : List.of(v.sqrt(), v.log(), v.sin(), v.cos(), v.exp(), literal(1).divide(v),
                    v.multiply(v), literal(1).divide(v.sqrt()), v.multiply(v.sqrt()))) add(f);
        }
        var target = base.getFirst().timesResponse(y);
        refit(target, base);
        findInteractions(target);

        // A dependence among f and y*g gives N(x) = y D(x). Let each new denominator
        // term fix the scale in turn so that D need not have a nonzero constant.
        for (var term : List.copyOf(base)) {
            if (base.size() >= x.length / 2) break;
            var anchor = term.timesResponse(y);
            double[] values = scaled(anchor.values());
            if (values == null) continue;
            if (project(values) < DEPENDENCE) {
                refit(anchor, base);
            } else {
                base.add(anchor);
                directions.add(values);
            }
        }
    }

    private void add(ScientificFormula formula) {
        if (base.size() >= x.length / 3) return;
        trace.proposed();
        var values = CoordinateDictionary.values(formula, x);
        if (values == null) { trace.nonfiniteRejected(); return; }
        var direction = scaled(values);
        if (direction == null || project(direction) < DEPENDENCE) { trace.screenRejected(); return; }
        base.add(new Term(formula, values, false));
        directions.add(direction);
    }

    private void findInteractions(Term target) {
        double[] remainder = scaled(y);
        if (remainder == null || project(remainder) < DEPENDENCE) return;
        var pool = new ArrayList<Residual>();
        // Products and ratios of two elementary transforms may involve the same axis.
        for (int j = 1; j < base.size() && pool.size() < MAX_INTERACTIONS / 2; j++) {
            var b = base.get(j).formula();
            for (int i = 1; i <= j; i++) {
                var a = base.get(i).formula();
                offer(a.multiply(b), remainder, pool);
                if (i != j) {
                    offer(a.divide(b), remainder, pool);
                    offer(b.divide(a), remainder, pool);
                }
            }
        }
        var dictionary = new CoordinateDictionary(x, CoordinateDictionary.Mode.EXPANDED);
        for (var column : dictionary.columns()) offer(column.formula(), remainder, pool);
        int attempts = 0;
        for (var candidate : pool) {
            if (Math.abs(candidate.correlation()) < 1 - 1e-12) continue;
            if (refit(target, plus(candidate))) return;
            if (++attempts == 16) break;
        }
        attempts = 0;
        for (int i = 0; i < pool.size(); i++) {
            var a = pool.get(i);
            for (int j = i + 1; j < pool.size(); j++) {
                var b = pool.get(j);
                double correlation = dot(a.direction(), b.direction());
                double independent = 1 - correlation * correlation;
                if (independent <= 1e-12) continue;
                double partial = b.correlation() - correlation * a.correlation();
                double explained = a.correlation() * a.correlation() + partial * partial / independent;
                if (explained >= 1 - 1e-12 && (refit(target, plus(a, b)) || ++attempts == 16)) return;
            }
        }
    }

    private List<Term> plus(Residual... extra) {
        var terms = new ArrayList<>(base);
        for (var item : extra) terms.add(item.term());
        return terms;
    }

    private void offer(ScientificFormula formula, double[] target, List<Residual> pool) {
        if (pool.size() >= MAX_INTERACTIONS) return;
        trace.proposed();
        var values = CoordinateDictionary.values(formula, x);
        if (values == null) { trace.nonfiniteRejected(); return; }
        var direction = scaled(values);
        if (direction == null || project(direction) < DEPENDENCE) { trace.screenRejected(); return; }
        pool.add(new Residual(new Term(formula, values, false), direction, dot(direction, target)));
    }

    /** Two passes of modified Gram-Schmidt reduce cancellation on narrow measurement intervals. */
    private double project(double[] column) {
        return project(column, directions);
    }

    static double project(double[] column, List<double[]> directions) {
        for (int pass = 0; pass < 2; pass++) {
            for (var q : directions) {
                double coefficient = dot(q, column);
                for (int i = 0; i < column.length; i++) column[i] -= coefficient * q[i];
            }
        }
        double norm = Math.sqrt(dot(column, column));
        if (norm > 0) for (int i = 0; i < column.length; i++) column[i] /= norm;
        return norm;
    }

    private static double[] scaled(double[] values) {
        double scale = magnitude(values);
        if (!(scale > 0) || !Double.isFinite(scale)) return null;
        var result = values.clone();
        for (int i = 0; i < result.length; i++) result[i] /= scale;
        double norm = Math.sqrt(dot(result, result));
        for (int i = 0; i < result.length; i++) result[i] /= norm;
        return result;
    }

    private static double magnitude(double[] values) {
        double largest = 0;
        for (double value : values) largest = Math.max(largest, Math.abs(value));
        return largest;
    }

    private boolean refit(Term target, List<Term> terms) {
        trace.refit();
        var weights = solve(terms, target);
        if (weights == null) { trace.fitFailed(); return false; }
        double scale = magnitude(target.values());
        for (double cut : new double[]{1e-5, 1e-8, 1e-11, 0}) {
            var support = new ArrayList<Term>();
            for (int i = 0; i < terms.size(); i++) {
                if (Math.abs(weights[i]) * magnitude(terms.get(i).values()) > cut * scale) support.add(terms.get(i));
            }
            if (support.size() > MAX_TERMS) break;
            if (support.isEmpty()) continue;
            var slopes = solve(support, target);
            if (slopes == null || !Arrays.stream(slopes).allMatch(Double::isFinite)) {
                trace.fitFailed();
                continue;
            }
            if (emit(target, support, slopes, true) || emit(target, support, slopes, false)) return true;
        }
        return false;
    }

    private static double[] solve(List<Term> terms, Term target) {
        var columns = new double[terms.size()][];
        for (int i = 0; i < columns.length; i++) columns[i] = terms.get(i).values().clone();
        return CenteredLeastSquares.solveUncenteredFullRank(columns, target.values().clone());
    }

    private boolean emit(Term anchor, List<Term> terms, double[] weights, boolean simplify) {
        ScientificFormula numerator = null;
        ScientificFormula denominator = anchor.formula();
        int parameters = 0;
        for (int i = 0; i < weights.length; i++) {
            var term = terms.get(i);
            double slope = term.denominator() ? -weights[i] : weights[i];
            var ratio = simplify ? SmallRatio.near(slope, 1e-7) : null;
            if (ratio == null) parameters++;
            var coefficient = ratio == null ? literal(slope) : RationalCoordinateFit.fraction(ratio);
            var component = term.formula();
            if (component == base.getFirst().formula()) component = coefficient;
            else if (ratio == null || ratio.value() != 1) component = coefficient.multiply(component);
            if (term.denominator()) denominator = denominator.add(component);
            else numerator = numerator == null ? component : numerator.add(component);
        }
        if (numerator == null) return false;
        var formula = denominator == base.getFirst().formula() ? numerator : numerator.divide(denominator);
        // Always check the executable quotient. A vanishing denominator also solves the implicit equation.
        double scale = magnitude(y);
        for (int i = 0; i < y.length; i++) {
            double prediction = formula.applyAsDouble(x[i]);
            if (!Double.isFinite(prediction) || Math.abs(prediction - y[i]) >
                    1e-10 * scale + 1e-9 * Math.abs(y[i])) {
                trace.fitRejected();
                return false;
            }
        }
        var model = new EquationModel(family, formula.expression(),
                formula.boundedOperationCount() + 1, parameters, formula);
        var previous = laws.putIfAbsent(model.expression(), model);
        if (reportModels) {
            if (previous == null) trace.accepted();
            else trace.duplicate();
        }
        return true;
    }
}
