package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.dot;
import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.unitDirection;
import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.values;
import static de.regelsuche.math.algorithms.scientific.ProjectedCoordinateSearch.project;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * Promote a nontrivial expression to a temporary input. Screen multiple uses of this
 * input together, even if none of its uses by itself fits the response. The extra
 * column is private to the fit and is expanded back to a typed tree before export.
 */
final class SharedCoordinateSearch {
    private static final int PROBES = 32;
    private static final int MAX_COORDINATES = 512;
    private static final int MAX_REFITS = 96;
    private static final int MAX_LAWS = 12;
    private static final double DEPENDENCE = 1e-8;
    private static final List<UnaryOperator<ScientificFormula>> TRANSFORMS = List.of(
            ScientificFormula::sqrt, ScientificFormula::log, ScientificFormula::sin,
            ScientificFormula::cos, ScientificFormula::exp, a -> literal(1).divide(a));

    // Compile the fixed templates once. Only nodes depending on the
    // temporary coordinate need refreshing between probe columns.
    private final Map<Expr, Probe> nodes = new HashMap<>();
    private int generation;

    private Probe compile(Expr tree) {
        Probe node = nodes.get(tree);
        if (node == null) {
            node = new Probe(tree);
            nodes.put(tree, node);
        }
        return node;
    }

    private final class Probe {
        private final double[] column = new double[PROBES];
        private final Probe left, right;
        private final ScientificFormula.Op op;
        private final boolean dynamic;
        private int version = -1;

        Probe(Expr tree) {
            if (tree instanceof VariableExpr v) {
                int j = Integer.parseInt(v.name().substring(1));
                dynamic = j == width;
                left = right = null;
                op = null;
                if (!dynamic) for (int i = 0; i < PROBES; i++) column[i] = probes[i][j];
            } else if (tree instanceof FunctionExpr f && ScientificFormula.isLiteral(f)) {
                Arrays.fill(column, ScientificFormula.literalValue(f));
                dynamic = false;
                left = right = null;
                op = null;
            } else {
                var f = (FunctionExpr) tree;
                op = ScientificFormula.operation(f);
                left = compile(f.argument());
                right = f.arguments().size() == 1 ? null : compile(f.arguments().get(1));
                dynamic = left.dynamic || right != null && right.dynamic;
            }
        }

        double[] read() {
            int stamp = dynamic ? generation : 0;
            if (version != stamp) {
                if (op != null) {
                    var a = left.read();
                    var b = right == null ? null : right.read();
                    for (int i = 0; i < PROBES; i++) column[i] = op.evaluate(a[i], b == null ? 0 : b[i]);
                } else if (dynamic) {
                    for (int i = 0; i < PROBES; i++) column[i] = probes[i][width];
                }
                version = stamp;
            }
            return column;
        }
    }

    private record Channel(ScientificFormula formula, boolean denominator, Probe probe) {}

    private void channel(ScientificFormula formula, boolean denominator) {
        channels.add(new Channel(formula, denominator, compile(formula.tree())));
    }
    private record Residual(Channel channel, double[] direction, double slope) {}

    private final double[][] x;
    private final double[] y;
    private final int width;
    private final double[][] probes = new double[PROBES][];
    private final double[] response = new double[PROBES];
    private final List<ScientificFormula> background = new ArrayList<>();
    private final List<Channel> channels = new ArrayList<>();
    private final Map<String, EquationModel> laws = new LinkedHashMap<>();
    private final SearchDiagnostics.Recorder trace;
    private int attempts;

    private SharedCoordinateSearch(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        this.x = x;
        this.y = y;
        this.trace = trace;
        width = x[0].length;
        for (int i = 0; i < PROBES; i++) {
            int row = (int) ((long) i * (x.length - 1) / (PROBES - 1));
            probes[i] = Arrays.copyOf(x[row], width + 1);
            response[i] = y[row];
        }
        templates(input(width));
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, new SearchDiagnostics(false).stage("shared_coordinate", 0));
    }

    static List<EquationModel> fit(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        if (x.length < 36 || x[0].length > 8 || !unitDirection(y.clone())) return List.of();
        var search = new SharedCoordinateSearch(x, y, trace);
        for (var coordinate : coordinates(search.width)) {
            search.screen(coordinate);
            if (search.attempts >= MAX_REFITS || search.laws.size() >= MAX_LAWS) break;
        }
        return List.copyOf(search.laws.values());
    }

    private static List<ScientificFormula> coordinates(int width) {
        var axes = new ScientificFormula[width];
        Arrays.setAll(axes, ScientificFormula::input);
        var terms = new ArrayList<ScientificFormula>();
        for (int i = 0; i < width; i++) {
            for (var op : TRANSFORMS) terms.add(op.apply(axes[i]));
            terms.add(axes[i].multiply(axes[i]));
            var negative = literal(-1).multiply(axes[i]);
            terms.add(negative.sqrt());
            terms.add(negative.log());
            for (int j = 0; j < i; j++) combine(terms, axes[j], axes[i]);
        }
        // Round-robin across operators and axes. At maximum width even the
        // last input gets a chance to participate in both sums and products.
        for (int level = 0; level < TRANSFORMS.size() + 6 * width; level++) {
            for (var op : TRANSFORMS) {
                for (int i = 0; i < width; i++) {
                    if (terms.size() == MAX_COORDINATES) return terms;
                    terms.add(deepen(axes, i, op.apply(axes[i]), level));
                }
            }
        }
        return terms;
    }

    private static ScientificFormula deepen(ScientificFormula[] axes, int i, ScientificFormula inner, int level) {
        if (level < 2 * TRANSFORMS.size() && level % 2 == 1) return TRANSFORMS.get(level / 2).apply(inner);
        int slot = level < 2 * TRANSFORMS.size() ? level / 2 : level - TRANSFORMS.size();
        var other = axes[(i + 1 + slot / 6) % axes.length];
        return switch (slot % 6) {
            case 0 -> other.add(inner);
            case 1 -> other.multiply(inner);
            case 2 -> other.subtract(inner);
            case 3 -> inner.subtract(other);
            case 4 -> other.divide(inner);
            default -> inner.divide(other);
        };
    }

    private static void combine(List<ScientificFormula> terms, ScientificFormula a, ScientificFormula b) {
        terms.addAll(List.of(a.add(b), a.subtract(b), b.subtract(a), a.multiply(b), a.divide(b), b.divide(a)));
    }

    private void templates(ScientificFormula z) {
        var square = z.multiply(z);
        background.add(z);
        background.add(square);
        channel(z, true);
        for (var op : TRANSFORMS) {
            var f = op.apply(z);
            offer(f, z.multiply(f), square.multiply(f), f.divide(z));
            channel(f, true);
        }
        for (int i = 0; i < width; i++) {
            var axis = input(i);
            background.add(axis);
            channel(axis, true);
            var product = z.multiply(axis);
            offer(axis.multiply(axis), product, z.divide(axis), axis.divide(z), z.divide(axis.add(z)), z.divide(axis.subtract(z)),
                    square.multiply(axis), square.divide(axis), product.multiply(axis), product.sin(), product.cos());
            for (var op : TRANSFORMS) {
                var f = op.apply(axis);
                offer(f, z.multiply(f), f.divide(z));
                // Two nonlinear branches can share the same inner argument.
                var outer = op.apply(z);
                offer(outer.multiply(product.sin()), outer.multiply(product.cos()));
            }
        }
    }

    private void offer(ScientificFormula... terms) {
        for (var term : terms) channel(term, false);
    }

    private void screen(ScientificFormula coordinate) {
        trace.proposed();
        var column = values(coordinate, probes);
        if (column == null) { trace.nonfiniteRejected(); return; }
        for (int i = 0; i < PROBES; i++) probes[i][width] = column[i];
        generation++;
        var basis = new ArrayList<double[]>();
        var support = new ArrayList<ScientificFormula>();
        for (var term : background) addDirection(term, basis, support);
        if (!support.contains(background.getFirst())) { trace.screenRejected(); return; }
        match(coordinate, basis, support);
        if (attempts >= MAX_REFITS || laws.size() >= MAX_LAWS) return;
        int originalSize = support.size();
        // Keep the immediate building blocks of z available as independent
        // terms. A nested coordinate may reuse a child outside its parent.
        for (var child : ((FunctionExpr) coordinate.tree()).arguments()) {
            if (child instanceof FunctionExpr f && !ScientificFormula.isLiteral(f)) {
                addDirection(expand(child, coordinate, new HashSet<>()), basis, support);
            }
        }
        if (support.size() > originalSize) match(coordinate, basis, support);
    }

    private void addDirection(ScientificFormula term, List<double[]> basis, List<ScientificFormula> support) {
        var direction = values(term, probes);
        if (direction != null && unitDirection(direction) && project(direction, basis) >= DEPENDENCE) {
            basis.add(direction);
            support.add(term);
        }
    }

    private void match(ScientificFormula coordinate, List<double[]> basis, List<ScientificFormula> support) {
        var target = response.clone();
        if (!unitDirection(target)) return;
        if (project(target, basis) < DEPENDENCE) {
            refit(coordinate, support);
            return;
        }
        int limit = Math.min(MAX_REFITS, attempts + 4);
        var buckets = new HashMap<Long, List<Residual>>();
        for (var channel : channels) {
            var direction = residual(channel, basis);
            if (direction == null) continue;
            double correlation = dot(direction, target);
            double norm = project(direction, List.of(target));
            if (norm < DEPENDENCE) {
                if (refit(coordinate, support, channel)) return;
            } else if (pair(coordinate, support, new Residual(channel, direction, correlation / norm), buckets)) return;
            if (attempts >= limit) return;
        }
    }

    private double[] residual(Channel channel, List<double[]> basis) {
        var raw = channel.probe().read();
        for (double v : raw) if (!Double.isFinite(v)) { trace.nonfiniteRejected(); return null; }
        var direction = raw.clone();
        // Move a denominator contribution to the left: N = y (1 + D).
        if (channel.denominator()) {
            for (int i = 0; i < PROBES; i++) direction[i] *= response[i];
        }
        if (!unitDirection(direction) || project(direction, basis) < DEPENDENCE) {
            trace.screenRejected();
            return null;
        }
        return direction;
    }

    // After removing the background and y, two complementary terms point along
    // the same line. A sign-independent hash only shortlists pairs for a full check.
    private boolean pair(ScientificFormula coordinate, List<ScientificFormula> support,
                         Residual item, Map<Long, List<Residual>> buckets) {
        long key = 0;
        for (int i = 0; i < 4; i++) key = (key << 14) | Math.round(10000 * Math.abs(item.direction()[i]));
        var bucket = buckets.computeIfAbsent(key, k -> new ArrayList<>(2));
        for (var other : bucket) {
            double alignment = dot(item.direction(), other.direction());
            if (Math.abs(alignment) < 1 - 1e-12) continue;
            if (!complementary(item, other, Math.signum(alignment))) continue;
            if (refit(coordinate, support, item.channel(), other.channel())) return true;
        }
        if (bucket.size() < 4) bucket.add(item);
        return false;
    }

    // Scale each channel to unit length perpendicular to y. Subtracting the
    // aligned channels must leave y, not a nearly cancelling pair of columns.
    private static boolean complementary(Residual a, Residual b, double sign) {
        double signal = Math.abs(a.slope() - sign * b.slope());
        if (signal < 1e-9) return false;
        double error = 0;
        for (int i = 0; i < PROBES; i++) {
            double diff = a.direction()[i] - sign * b.direction()[i];
            error += diff * diff;
        }
        return Math.sqrt(error) <= 1e-7 * signal;
    }

    private boolean refit(ScientificFormula coordinate, List<ScientificFormula> support, Channel... extra) {
        if (attempts >= MAX_REFITS) return false;
        attempts++;
        var augmented = new double[x.length][];
        for (int i = 0; i < x.length; i++) {
            augmented[i] = Arrays.copyOf(x[i], width + 1);
            augmented[i][width] = coordinate.applyAsDouble(x[i]);
            if (!Double.isFinite(augmented[i][width])) { trace.fitRejected(); return false; }
        }
        var plain = new ArrayList<>(support);
        var denominator = new ArrayList<ScientificFormula>();
        for (var channel : extra) (channel.denominator() ? denominator : plain).add(channel.formula());
        var model = ProjectedCoordinateSearch.fitShared(augmented, y, plain, denominator, trace);
        if (model == null) return false;
        // A sparse refit can discard the shared coordinate or leave only its square.
        var consumers = new HashSet<FunctionExpr>();
        var formula = expand(model.formula().orElseThrow().tree(), coordinate, consumers);
        if (consumers.size() < 2) { trace.screenRejected(); return false; }
        // Guard each point separately, even next to much larger responses.
        for (int i = 0; i < x.length; i++) {
            double value = formula.applyAsDouble(x[i]);
            if (!Double.isFinite(value) || Math.abs(value - y[i]) > 1e-10 + 1e-9 * Math.abs(y[i])) {
                trace.fitRejected();
                return false;
            }
        }
        var law = new EquationModel(model.family(), formula.expression(), formula.boundedOperationCount() + 1,
                model.fittedParameterCount(), formula);
        if (laws.putIfAbsent(law.expression(), law) == null) trace.accepted();
        else trace.duplicate();
        return true;
    }

    private ScientificFormula expand(Expr node, ScientificFormula coordinate, Set<FunctionExpr> consumers) {
        if (node instanceof VariableExpr variable) {
            int index = Integer.parseInt(variable.name().substring(1));
            return index == width ? coordinate : input(index);
        }
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) return literal(ScientificFormula.literalValue(function));
        if (function.arguments().contains(background.getFirst().tree())) consumers.add(function);
        var op = ScientificFormula.operation(function);
        var left = expand(function.argument(), coordinate, consumers);
        if (function.arguments().size() == 1) return left.unary(op);
        return left.binary(op, expand(function.arguments().get(1), coordinate, consumers));
    }
}
