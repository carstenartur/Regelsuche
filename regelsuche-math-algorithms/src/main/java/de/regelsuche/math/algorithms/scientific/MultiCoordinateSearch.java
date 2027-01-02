package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/**
 * Bounded search for two interacting coordinates. Both coordinates enter the same regression before
 * either is judged useful. A quadratic numerator and optional affine denominator permit reuse;
 * scales and shifts inside the two coordinates are profiled jointly on the complete fitting fold.
 */
final class MultiCoordinateSearch {
    private static final List<ScientificFormula.Op> LINKS = List.of(ScientificFormula.Op.SIN,
            ScientificFormula.Op.COS, ScientificFormula.Op.EXP, ScientificFormula.Op.LOG,
            ScientificFormula.Op.SQRT, ScientificFormula.Op.TANH);
    private static final int MAX_MODELS = 8;
    private static final Comparator<Pair> ORDER = Comparator.comparingDouble(Pair::error)
            .thenComparingInt(p -> p.left().formula().boundedOperationCount() + p.right().formula().boundedOperationCount()
                    + (p.quotient() ? 3 : 0))
            .thenComparingInt(Pair::leftIndex).thenComparingInt(Pair::rightIndex);

    private record Coordinate(ScientificFormula formula, ScientificFormula argument,
                              ScientificFormula.Op link, double[] probeValues, int ordinal) {
        int parameters() {
            if (link == null) return 0;
            return switch (link) {
                case SIN, COS, TANH -> 2;
                case EXP, LOG, SQRT -> 1;
                default -> 0;
            };
        }

        String kind() { return link == null ? "arithmetic" : link.name(); }
    }

    private record Pair(Coordinate left, Coordinate right, int leftIndex, int rightIndex, double error, boolean quotient) {
        String kind() {
            String a = left.kind(), b = right.kind();
            return (quotient ? "quotient:" : "sum:") + (a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a);
        }
    }

    private record AxisPair(int left, int right) {}
    private record PilotColumn(double[] values, int first, int second) {
        boolean uses(int axis) { return first == axis || second == axis; }
    }

    private record Variable(Coordinate coordinate, double[] source, double span, int offset) {
        double[] values(double[] parameters) {
            if (coordinate.parameters() == 0) return source;
            var result = new double[source.length];
            for (int i = 0; i < result.length; i++) {
                double argument = switch (coordinate.link()) {
                    case LOG, SQRT -> source[i] + parameters[offset] * span;
                    case EXP -> parameters[offset] * source[i];
                    default -> parameters[offset] * source[i] + parameters[offset + 1];
                };
                result[i] = coordinate.link().evaluate(argument, 0);
                if (!Double.isFinite(result[i])) return null;
            }
            return result;
        }

        ScientificFormula formula(double[] parameters) {
            if (coordinate.parameters() == 0) return coordinate.formula();
            var argument = coordinate.argument();
            if (coordinate.link() == ScientificFormula.Op.LOG || coordinate.link() == ScientificFormula.Op.SQRT) {
                double shift = parameters[offset] * span;
                if (shift != 0) argument = argument.add(literal(shift));
            } else {
                if (parameters[offset] != 1) argument = literal(parameters[offset]).multiply(argument);
                if (coordinate.parameters() == 2 && parameters[offset + 1] != 0) {
                    argument = argument.add(literal(parameters[offset + 1]));
                }
            }
            return argument.unary(coordinate.link());
        }
    }

    private MultiCoordinateSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y, int level,
                                   SearchControl control, SearchDiagnostics.Recorder trace) {
        if (level < 0 || level >= 3 || level >= control.maxLevels() || x.length < 36
                || x[0].length > 8 || control.stopped()) return List.of();
        double scale = 0;
        for (double value : y) {
            if (!Double.isFinite(value)) return List.of();
            scale = Math.max(scale, Math.abs(value));
        }
        if (scale == 0) return List.of();
        double[] normalized = y.clone();
        for (int i = 0; i < y.length; i++) normalized[i] /= scale;
        if (!CoordinateDictionary.unitDirection(normalized.clone())) return List.of();
        int cap = Math.min(control.maxCoordinates(), level == 0 ? 32 : level == 1 ? 96 : control.maxCoordinates());
        int count = Math.min(x.length, 24 + 8 * level);
        var probes = new double[count][];
        var response = new double[count];
        for (int i = 0; i < count; i++) {
            int row = i * (x.length - 1) / (count - 1);
            probes[i] = x[row];
            response[i] = normalized[row];
        }
        var axes = axisPriority(x, normalized, control, trace);
        if (axes == null || control.stopped()) return List.of();
        var coordinates = coordinates(axes, cap, probes, control, trace);
        var shortlist = screen(coordinates, response, level, control, trace);
        return refinePairs(shortlist, x, y, normalized, scale, level, control, trace);
    }

    private static List<EquationModel> refinePairs(List<Pair> shortlist, double[][] x, double[] y,
                                                   double[] normalized, double scale, int level,
                                                   SearchControl control, SearchDiagnostics.Recorder trace) {
        var models = new LinkedHashMap<String, EquationModel>();
        for (var pair : shortlist) {
            if (!control.tryRefit()) break;
            trace.refit();
            var a = variable(pair.left(), x, 0);
            var b = variable(pair.right(), x, pair.left().parameters());
            if (a == null || b == null) {
                trace.fitFailed();
                continue;
            }
            var parameters = new double[pair.left().parameters() + pair.right().parameters()];
            initialize(a, parameters);
            initialize(b, parameters);
            SeparableCoordinateFit.Design design = p -> terms(a.values(p), b.values(p));
            var fit = SeparableCoordinateFit.refine(design, parameters, normalized, 24 + 8 * level, control, pair.quotient());
            if (fit == null) {
                trace.fitFailed();
                continue;
            }
            var formula = formula(a.formula(fit.parameters()), b.formula(fit.parameters()), fit.linear(), scale, pair.quotient());
            if (!usesBoth(fit.linear().slopes()) || !matches(formula, x, y)) {
                trace.fitRejected();
                continue;
            }
            var model = new EquationModel("multi_coordinate", formula.expression(), formula.boundedOperationCount() + 1,
                    parameters.length + 1 + (int) Arrays.stream(fit.linear().slopes()).filter(v -> v != 0).count(), formula);
            if (models.putIfAbsent(model.expression(), model) == null) trace.accepted();
            if (models.size() >= MAX_MODELS) break;
        }
        return List.copyOf(models.values());
    }

    /**
     * Canonical input-only tie breaking makes a finite prefix independent of the supplied column
     * positions. A conditional quadratic projection can prioritize axes without excluding any of
     * them. Each pilot regression consumes the SAME refit budget as a candidate fit.
     */
    private static int[] axisPriority(double[][] x, double[] y, SearchControl control, SearchDiagnostics.Recorder trace) {
        int width = x[0].length;
        var order = canonicalAxisOrder(x, control);
        if (order == null) return null;
        int count = Math.min(96, x.length);
        int terms = 2 * width + width * (width - 1) / 2;
        // Do not rank inputs by an underdetermined pilot. The broad, canonical grammar remains
        // available, including at the minimum of 36 observations and maximum of eight inputs.
        if (count < 2 * (terms + 1)) {
            return Arrays.stream(order).mapToInt(Integer::intValue).toArray();
        }
        // A stage may be omitted when its complete priority pass no longer fits the shared budget.
        // Changing to a different ordering here would invalidate the 32/96 prefix bookkeeping.
        if (!control.canStartRefits(width + 1)) return null;
        var axisValues = new double[width][count];
        var response = new double[count];
        for (int i = 0; i < count; i++) response[i] = y[i * (y.length - 1) / (count - 1)];
        fillPilotAxisValues(x, order, axisValues, count);
        var columns = pilotColumns(axisValues, order, count);
        double baseline = pilotError(columns, response, control, trace);
        var importance = new double[width];
        if (Double.isFinite(baseline)) for (int axis : order) {
            if (control.stopped()) break;
            var remaining = columns.stream().filter(column -> !column.uses(axis)).toList();
            double error = pilotError(remaining, response, control, trace);
            if (Double.isFinite(error)) importance[axis] = Math.max(0, error - baseline);
        }
        // Stable ties retain the canonical input-only order; all numerical operations above also
        // use that order, so a column permutation gives the same floating-point priorities.
        Arrays.sort(order, (a, b) -> Double.compare(importance[b], importance[a]));
        return Arrays.stream(order).mapToInt(Integer::intValue).toArray();
    }

    private static Integer[] canonicalAxisOrder(double[][] x, SearchControl control) {
        int width = x[0].length;
        var sorted = new double[width][x.length];
        var order = new Integer[width];
        for (int j = 0; j < width; j++) {
            if (control.stopped()) return null;
            order[j] = j;
            for (int i = 0; i < x.length; i++) sorted[j][i] = x[i][j];
            Arrays.sort(sorted[j]);
        }
        Arrays.sort(order, (a, b) -> {
            for (int i = 0; i < x.length; i++) {
                int comparison = Double.compare(sorted[a][i], sorted[b][i]);
                if (comparison != 0) return comparison;
            }
            // Equal marginal samples can still have different row associations. Identical columns
            // are observational aliases and need no arbitrary positional preference.
            for (var row : x) {
                int comparison = Double.compare(row[a], row[b]);
                if (comparison != 0) return comparison;
            }
            return 0;
        });
        return order;
    }

    private static void fillPilotAxisValues(double[][] x, Integer[] order, double[][] axisValues, int count) {
        for (int axis : order) {
            double magnitude = 0;
            for (var row : x) magnitude = Math.max(magnitude, Math.abs(row[axis]));
            if (magnitude == 0) continue;
            for (int i = 0; i < count; i++) axisValues[axis][i] = x[i * (x.length - 1) / (count - 1)][axis] / magnitude;
        }
    }

    private static List<PilotColumn> pilotColumns(double[][] axisValues, Integer[] order, int count) {
        var columns = new ArrayList<PilotColumn>();
        for (int axis : order) {
            columns.add(new PilotColumn(axisValues[axis], axis, axis));
            var square = new double[count];
            for (int i = 0; i < count; i++) square[i] = axisValues[axis][i] * axisValues[axis][i];
            columns.add(new PilotColumn(square, axis, axis));
        }
        for (int j = 1; j < order.length; j++) for (int i = 0; i < j; i++) {
            var product = new double[count];
            for (int row = 0; row < count; row++) product[row] = axisValues[order[i]][row] * axisValues[order[j]][row];
            columns.add(new PilotColumn(product, order[i], order[j]));
        }
        return columns;
    }

    private static double pilotError(List<PilotColumn> columns, double[] y,
                                     SearchControl control, SearchDiagnostics.Recorder trace) {
        if (!control.tryRefit()) return Double.NaN;
        trace.proposed();
        trace.refit();
        var fit = ResidualSpectrumSearch.profile(columns.stream().map(PilotColumn::values).toArray(double[][]::new), y, new double[0]);
        if (!Double.isFinite(fit.sse())) trace.fitFailed();
        return fit.sse();
    }

    /** Broad first pass over every axis pair, followed by deeper work in fitting-data priority order. */
    private static List<Coordinate> coordinates(int[] axes, int cap, double[][] probes,
                                                SearchControl control, SearchDiagnostics.Recorder trace) {
        int width = axes.length;
        var streams = coordinateStreams(axes);
        int[] offsets = new int[streams.size()];
        int[] schedule = {0, 2, 2, 1, 2, 2, 3, 2, 2};
        Set<Expr> seen = new HashSet<>();
        var result = new ArrayList<Coordinate>();
        int proposed = 0;
        boolean remaining = true;
        while (proposed < cap && remaining && !control.stopped()) {
            remaining = false;
            for (int source : schedule) {
                var stream = streams.get(source);
                if (offsets[source] >= stream.size()) continue;
                remaining = true;
                var formula = stream.get(offsets[source]++);
                if (!seen.add(formula.tree())) continue;
                proposed++;
                trace.proposed();
                var coordinate = probeCoordinate(formula, probes, width, proposed - 1, trace);
                if (coordinate != null) result.add(coordinate);
                if (proposed == cap || control.stopped()) break;
            }
        }
        return result;
    }

    private static List<List<ScientificFormula>> coordinateStreams(int[] axes) {
        int width = axes.length;
        var primitive = new ArrayList<ScientificFormula>();
        var arithmetic = new ArrayList<ScientificFormula>();
        var composed = new ArrayList<ScientificFormula>();
        var nested = new ArrayList<ScientificFormula>();
        for (int axis : axes) primitive.add(input(axis));
        for (var link : LINKS) for (int axis : axes) primitive.add(input(axis).unary(link));
        for (int axis : axes) primitive.add(input(axis).multiply(input(axis)));
        // The small operator grammar is independent of targets, task names and reference formulas.
        // Its ordering may depend on the fitting-only priority, while this first round reserves
        // a proposal for every pair and distributes both arithmetic and unary operator groups.
        var broadPairs = broadAxisPairs(width);
        for (int i = 0; i < broadPairs.size(); i++) {
            var pair = broadPairs.get(i);
            var terms = arithmetic(input(axes[pair.left()]), input(axes[pair.right()]));
            var term = terms.get((i / LINKS.size()) % terms.size());
            composed.add(term.unary(LINKS.get(i % LINKS.size())));
        }
        for (int j = 1; j < width; j++) {
            for (int i = 0; i < j; i++) {
                arithmetic.addAll(arithmetic(input(axes[i]), input(axes[j])));
            }
        }
        for (var term : arithmetic) for (var link : LINKS) composed.add(term.unary(link));
        for (var inner : LINKS) for (var outer : LINKS) {
            for (int axis : axes) nested.add(input(axis).unary(inner).unary(outer));
        }
        return List.of(primitive, arithmetic, composed, nested);
    }

    private static List<AxisPair> broadAxisPairs(int width) {
        var broadPairs = new ArrayList<AxisPair>();
        var seenPairs = new HashSet<AxisPair>();
        for (int distance = 1; distance < width; distance++) for (int i = 0; i < width; i++) {
            int j = (i + distance) % width;
            var pair = new AxisPair(Math.min(i, j), Math.max(i, j));
            if (seenPairs.add(pair)) broadPairs.add(pair);
        }
        return broadPairs;
    }

    private static Coordinate probeCoordinate(ScientificFormula formula, double[][] probes, int width, int ordinal,
                                               SearchDiagnostics.Recorder trace) {
        var values = CoordinateDictionary.values(formula, probes);
        if (values == null) {
            trace.nonfiniteRejected();
            return null;
        }
        if (!CoordinateDictionary.unitDirection(values.clone())) {
            trace.screenRejected();
            return null;
        }
        ScientificFormula.Op link = null;
        ScientificFormula argument = null;
        if (formula.tree() instanceof FunctionExpr f && f.arguments().size() == 1
                && LINKS.contains(ScientificFormula.operation(f))) {
            link = ScientificFormula.operation(f);
            argument = ScientificFormula.fromPortableTree(f.argument(), width);
        }
        return new Coordinate(formula, argument, link, values, ordinal);
    }

    private static List<ScientificFormula> arithmetic(ScientificFormula a, ScientificFormula b) {
        return List.of(a.add(b), a.subtract(b), a.multiply(b), a.divide(b), b.divide(a));
    }

    /** Fit the pair together, including its interaction, before considering either marginal score. */
    private static List<Pair> screen(List<Coordinate> coordinates, double[] y, int level,
                                      SearchControl control, SearchDiagnostics.Recorder trace) {
        int limit = 6 + 2 * level;
        var plain = new ArrayList<Pair>();
        var rational = new ArrayList<Pair>();
        var diverse = new LinkedHashMap<String, Pair>();
        var shortlist = new PairShortlist(limit, plain, rational, diverse);
        int eligible = 0;
        for (int j = 1; j < coordinates.size() && !control.stopped(); j++) {
            for (int i = 0; i < j && !control.stopped(); i++) {
                eligible += screenPair(coordinates, i, j, y, level, shortlist, control, trace);
            }
        }
        var result = rankedPairs(shortlist, level);
        for (int i = result.size(); i < eligible; i++) trace.screenRejected();
        return result;
    }

    private static int screenPair(List<Coordinate> coordinates, int i, int j, double[] y, int level,
                                  PairShortlist shortlist, SearchControl control, SearchDiagnostics.Recorder trace) {
        var a = coordinates.get(i);
        var b = coordinates.get(j);
        // Earlier levels have already had their chance to shortlist this pair and start.
        // Later levels reserve their full fits for a newly admitted grammar coordinate.
        int previousCap = level == 0 ? 0 : level == 1 ? 32 : 96;
        if (Math.max(a.ordinal(), b.ordinal()) < previousCap) return 0;
        double[][] columns = terms(a.probeValues(), b.probeValues());
        if (columns == null) {
            trace.proposed();
            trace.nonfiniteRejected();
            return 0;
        }
        int eligible = 0;
        for (boolean quotient : new boolean[]{false, true}) {
            if (control.stopped()) break;
            trace.proposed();
            var fit = SeparableCoordinateFit.profileColumns(columns, y, quotient);
            if (fit == null || !usesBoth(fit.slopes())) {
                trace.screenRejected();
                continue;
            }
            eligible++;
            var pair = new Pair(a, b, i, j, fit.sse(), quotient);
            retainPair(shortlist, pair);
        }
        return eligible;
    }

    private record PairShortlist(int limit, List<Pair> plain, List<Pair> rational, LinkedHashMap<String, Pair> diverse) {}

    private static void retainPair(PairShortlist shortlist, Pair pair) {
        var diverse = shortlist.diverse();
        var previous = diverse.get(pair.kind());
        if (previous == null || ORDER.compare(pair, previous) < 0) diverse.put(pair.kind(), pair);
        var best = pair.quotient() ? shortlist.rational() : shortlist.plain();
        int position = 0;
        while (position < best.size() && ORDER.compare(best.get(position), pair) <= 0) position++;
        if (position < shortlist.limit()) {
            best.add(position, pair);
            if (best.size() > shortlist.limit()) best.removeLast();
        }
    }

    private static List<Pair> rankedPairs(PairShortlist shortlist, int level) {
        var plain = shortlist.plain();
        var rational = shortlist.rational();
        // Reserve additional starts for distinct operator pairs, even if neither coordinate has a
        // high marginal correlation. This is a fixed quota, not an outcome-dependent budget increase.
        for (var best : List.of(plain, rational)) {
            boolean quotient = best == rational;
            var remaining = shortlist.diverse().values().stream().filter(p -> p.quotient() == quotient && !best.contains(p))
                    .sorted(ORDER).limit(2 + level).toList();
            best.addAll(remaining);
        }
        // Alternate the two production paths so a deadline cannot reserve all full fits for one.
        var result = new ArrayList<Pair>();
        for (int i = 0; i < Math.max(plain.size(), rational.size()); i++) {
            if (i < plain.size()) result.add(plain.get(i));
            if (i < rational.size()) result.add(rational.get(i));
        }
        return result;
    }

    private static Variable variable(Coordinate coordinate, double[][] x, int offset) {
        var source = CoordinateDictionary.values(coordinate.parameters() == 0 ? coordinate.formula() : coordinate.argument(), x);
        if (source == null) return null;
        double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        for (double value : source) {
            low = Math.min(low, value);
            high = Math.max(high, value);
        }
        double span = high - low;
        return new Variable(coordinate, source, Double.isFinite(span) && span > 0 ? span : 1, offset);
    }

    private static void initialize(Variable variable, double[] parameters) {
        if (variable.coordinate().parameters() > 0 && variable.coordinate().link() != ScientificFormula.Op.LOG
                && variable.coordinate().link() != ScientificFormula.Op.SQRT) parameters[variable.offset()] = 1;
    }

    /** All arithmetic terms of degree one and two in the two coordinates, excluding the intercept. */
    private static double[][] terms(double[] a, double[] b) {
        if (a == null || b == null) return null;
        var result = new double[][]{a, b, new double[a.length], new double[a.length], new double[a.length]};
        for (int i = 0; i < a.length; i++) {
            result[2][i] = a[i] * a[i];
            result[3][i] = a[i] * b[i];
            result[4][i] = b[i] * b[i];
            if (!Double.isFinite(result[2][i]) || !Double.isFinite(result[3][i]) || !Double.isFinite(result[4][i])) return null;
        }
        return result;
    }

    private static boolean usesBoth(double[] slopes) {
        return (slopes[0] != 0 || slopes[2] != 0 || slopes[3] != 0 || slopes.length > 5 && slopes[5] != 0)
                && (slopes[1] != 0 || slopes[3] != 0 || slopes[4] != 0 || slopes.length > 6 && slopes[6] != 0);
    }

    private static ScientificFormula formula(ScientificFormula a, ScientificFormula b,
                                              ResidualSpectrumSearch.Fit fit, double scale, boolean quotient) {
        var terms = List.of(a, b, a.multiply(a), a.multiply(b), b.multiply(b));
        var result = literal(fit.intercept() * scale);
        for (int j = 0; j < terms.size(); j++) {
            double coefficient = fit.slopes()[j] * scale;
            if (coefficient != 0) result = result.add(literal(coefficient).multiply(terms.get(j)));
        }
        if (!quotient) return result;
        var denominator = literal(1);
        if (fit.slopes()[5] != 0) denominator = denominator.add(literal(fit.slopes()[5]).multiply(a));
        if (fit.slopes()[6] != 0) denominator = denominator.add(literal(fit.slopes()[6]).multiply(b));
        return result.divide(denominator);
    }

    private static boolean matches(ScientificFormula formula, double[][] x, double[] y) {
        // A fixed absolute floor would turn independent small-amplitude noise into an "exact" law.
        // Another row's scale must not hide a small contradictory target either. If a local
        // relative allowance underflows, require exact agreement with that representable target.
        for (int i = 0; i < x.length; i++) {
            double value = formula.applyAsDouble(x[i]);
            double relative = 1e-9 * Math.abs(y[i]);
            double rounding = Math.min(64 * Math.ulp(Math.abs(y[i])), relative);
            if (!Double.isFinite(value) || Math.abs(value - y[i]) > rounding + relative) return false;
        }
        return true;
    }
}
