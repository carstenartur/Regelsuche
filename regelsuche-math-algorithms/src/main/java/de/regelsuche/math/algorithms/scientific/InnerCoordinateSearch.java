package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.dot;
import static de.regelsuche.math.algorithms.scientific.CoordinateDictionary.unitDirection;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Separable nonlinear regression of scales, phase and domain shifts inside a composed function. */
final class InnerCoordinateSearch {
    private static final int SCREEN = 32;
    private static final int REFITS_PER_LINK = 6;
    private static final double[] RATES = {0.5, 1, 2, 3, 4, 5, 6, 8, 10, 12, 16, 20, 24};
    private static final double[] MIXED_RATES = {0.5, 1.5, 3, 5, 8};
    private static final double[] DISTANCES = {0.0001, 0.003, 0.03, 0.15, 0.5, 1.5, 5, 20};
    private enum Link { WAVE, EXP, LOG, ROOT }
    private record Axis(ScientificFormula term, double[] values, double low, double high) {
        double span() { return high - low; }
    }
    private record Shape(Link link, Axis x, Axis z, int sign, Axis factor) {
        double argument(int i, double a, double b) {
            double u = x.values[i];
            return switch (link) {
                case LOG, ROOT -> sign * u + a;
                case EXP, WAVE -> z == null ? a * u : a * u + b * z.values[i];
            };
        }

        double value(int i, double t) {
            double v = switch (link) {
                case LOG -> Math.log(t);
                case ROOT -> Math.sqrt(t);
                case EXP -> Math.exp(t);
                case WAVE -> Math.sin(t);
            };
            return factor == null ? v : v * factor.values[i];
        }
    }

    private record Start(Shape shape, double a, double b, double score) {}
    private record Trial(double a, double b, double[][] columns, ResidualSpectrumSearch.Fit fit) {}
    private final double[][] rows;
    private final double[] y;
    private final int[] probes = new int[SCREEN];
    private final double[] target = new double[SCREEN];
    private final double[] first = new double[SCREEN];
    private final double[] second = new double[SCREEN];
    private final Map<String, EquationModel> found = new LinkedHashMap<>();
    private final List<Start> starts = new ArrayList<>();
    private final SearchDiagnostics.Recorder trace;

    private InnerCoordinateSearch(double[][] rows, double[] y, SearchDiagnostics.Recorder trace) {
        this.rows = rows;
        this.y = y;
        this.trace = trace;
        for (int i = 0; i < SCREEN; i++) {
            probes[i] = i * (y.length - 1) / (SCREEN - 1);
            target[i] = y[probes[i]];
        }
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, new SearchDiagnostics(false).stage("inner_coordinate", 0));
    }

    static List<EquationModel> fit(double[][] x, double[] y, SearchDiagnostics.Recorder trace) {
        if (x.length < 36 || x[0].length > 8 || !Arrays.stream(y).allMatch(Double::isFinite)) return List.of();
        var result = new ArrayList<>(InnerFactorSearch.fit(x, y, trace));
        var search = new InnerCoordinateSearch(x, y, trace);
        if (unitDirection(search.target)) {
            search.search();
            result.addAll(search.found.values());
        }
        return result;
    }

    private void search() {
        var raw = new ArrayList<Axis>();
        for (int i = 0; i < rows[0].length; i++) add(raw, ScientificFormula.input(i));
        var leaves = new ArrayList<>(raw);
        for (var v : raw) {
            add(leaves, v.term.sqrt());
            add(leaves, v.term.log());
            add(leaves, v.term.sin());
            add(leaves, v.term.cos());
            add(leaves, literal(1).divide(v.term));
        }
        var factors = products(raw, leaves);
        for (var axis : arguments(raw, leaves)) screenSingle(axis);
        for (var x : raw) {
            for (var z : leaves) if (x != z) screenMixed(x, z);
            for (var f : factors) {
                for (int sign : new int[]{1, -1}) {
                    shifted(new Shape(Link.LOG, x, null, sign, f));
                    shifted(new Shape(Link.ROOT, x, null, sign, f));
                }
            }
        }
        for (var link : Link.values()) {
            starts.stream().filter(s -> s.shape.link == link)
                    .sorted(Comparator.comparingDouble(Start::score).reversed())
                    .limit(REFITS_PER_LINK).forEach(this::refine);
        }
    }

    private List<Axis> arguments(List<Axis> raw, List<Axis> leaves) {
        var result = new ArrayList<>(leaves);
        for (int i = 0; i < raw.size(); i++) {
            var v = raw.get(i).term;
            add(result, v.multiply(v));
            for (int j = 0; j < i; j++) {
                var w = raw.get(j).term;
                for (var t : List.of(w.add(v), w.subtract(v), w.multiply(v), w.divide(v), v.divide(w))) add(result, t);
            }
        }
        return result;
    }

    private List<Axis> products(List<Axis> raw, List<Axis> leaves) {
        var result = new ArrayList<>(raw);
        for (int i = 0; i < leaves.size(); i++) {
            for (int j = 0; j < raw.size() && j <= i; j++) {
                if (result.size() >= 48) return result;
                add(result, raw.get(j).term.multiply(leaves.get(i).term));
            }
        }
        return result;
    }

    private void add(List<Axis> axes, ScientificFormula term) {
        double[] values = CoordinateDictionary.values(term, rows);
        if (values == null) return;
        double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        for (double v : values) {
            low = Math.min(low, v);
            high = Math.max(high, v);
        }
        if (high > low && Double.isFinite(high - low)) axes.add(new Axis(term, values, low, high));
    }

    private void screenSingle(Axis x) {
        for (var link : List.of(Link.WAVE, Link.EXP)) {
            var shape = new Shape(link, x, null, 1, null);
            Start best = null;
            for (double rate : RATES) {
                best = offer(best, shape, rate / x.span(), 0);
                if (link == Link.EXP) best = offer(best, shape, -rate / x.span(), 0);
            }
            if (best != null) starts.add(best);
        }
        for (var link : List.of(Link.LOG, Link.ROOT)) {
            for (int sign : new int[]{1, -1}) shifted(new Shape(link, x, null, sign, null));
        }
    }

    private void shifted(Shape shape) {
        Start best = null;
        double boundary = shape.sign > 0 ? -shape.x.low : shape.x.high;
        // The derivative of a square root at the boundary is singular. Score that endpoint explicitly.
        if (shape.link == Link.ROOT) {
            var endpoint = offer(null, shape, boundary, 0);
            if (endpoint != null && endpoint.score >= 1 - 1e-12) starts.add(endpoint);
        }
        for (double distance : DISTANCES) {
            best = offer(best, shape, boundary + distance * shape.x.span(), 0);
        }
        if (best == null) return;
        // A coarse domain shift can be indistinguishable from choosing the wrong multiplier.
        // Narrow its logarithmic interval on the probes before comparing different structures.
        for (double ratio = 2; ratio > 1.05; ratio = Math.sqrt(ratio)) {
            double gap = best.a - boundary;
            best = offer(best, shape, boundary + gap / ratio, 0);
            best = offer(best, shape, boundary + gap * ratio, 0);
        }
        starts.add(best);
    }

    private void screenMixed(Axis x, Axis z) {
        var shape = new Shape(Link.WAVE, x, z, 1, null);
        Start best = null;
        for (double u : MIXED_RATES) {
            for (double v : MIXED_RATES) {
                best = offer(best, shape, u / x.span(), v / z.span());
                best = offer(best, shape, u / x.span(), -v / z.span());
            }
        }
        if (best != null) starts.add(best);
    }

    /** The squared projection onto sine and cosine eliminates phase and amplitude during screening. */
    private Start offer(Start best, Shape shape, double a, double b) {
        trace.proposed();
        boolean wave = shape.link == Link.WAVE;
        for (int j = 0; j < SCREEN; j++) {
            int i = probes[j];
            double t = shape.argument(i, a, b);
            first[j] = shape.value(i, t);
            if (!Double.isFinite(first[j])) { trace.nonfiniteRejected(); return best; }
            if (wave) second[j] = Math.cos(t);
        }
        if (!unitDirection(first)) { trace.screenRejected(); return best; }
        double u = dot(first, target);
        double score = u * u;
        if (wave && unitDirection(second)) {
            double v = dot(second, target), c = dot(first, second);
            double scale = 1 - c * c;
            if (scale > 1e-10) score += (v - c * u) * (v - c * u) / scale;
        }
        if (!Double.isFinite(score) || score < 0.85 || best != null && score <= best.score) {
            trace.screenRejected();
            return best;
        }
        return new Start(shape, a, b, score);
    }

    private Trial trial(Shape shape, double a, double b) {
        if (!Double.isFinite(a) || !Double.isFinite(b)) return null;
        double[][] columns = new double[shape.link == Link.WAVE ? 2 : 1][y.length];
        for (int i = 0; i < y.length; i++) {
            double t = shape.argument(i, a, b);
            columns[0][i] = shape.value(i, t);
            if (!Double.isFinite(columns[0][i])) return null;
            if (columns.length == 2) columns[1][i] = Math.cos(t);
        }
        var fit = ResidualSpectrumSearch.profile(columns, y, new double[0]);
        return Double.isFinite(fit.sse()) ? new Trial(a, b, columns, fit) : null;
    }

    /** Joint Gauss-Newton step for the inner parameters, with the linear parameters re-estimated at every trial. */
    private void refine(Start start) {
        trace.refit();
        var shape = start.shape;
        var current = trial(shape, start.a, start.b);
        if (current == null) { trace.fitFailed(); return; }
        for (int step = 0; step < 24 && current.fit.sse() > 0; step++) {
            var delta = step(shape, current);
            if (delta == null) break;
            var next = descend(shape, current, delta);
            if (next == null) break;
            current = next;
        }
        if (!emit(shape, current, true)) emit(shape, current, false);
    }

    private Trial descend(Shape shape, Trial current, double[] delta) {
        double da = delta[0], db = shape.z == null ? 0 : delta[1];
        for (double scale = 1; scale >= 1.0 / 64; scale *= 0.5) {
            double a = current.a + scale * da, b = current.b + scale * db;
            if (a == current.a && b == current.b) break;
            var candidate = trial(shape, a, b);
            if (candidate != null && candidate.fit.sse() < current.fit.sse()) return candidate;
        }
        return null;
    }

    private double[] step(Shape shape, Trial trial) {
        int n = shape.z == null ? 1 : 2;
        double[][] jacobian = new double[n + 1 + trial.columns.length][y.length];
        var slopes = trial.fit.slopes();
        Arrays.fill(jacobian[n], 1);
        for (int i = 0; i < y.length; i++) {
            double t = shape.argument(i, trial.a, trial.b);
            double derivative = switch (shape.link) {
                case WAVE -> slopes[0] * trial.columns[1][i] - slopes[1] * trial.columns[0][i];
                case EXP -> slopes[0] * trial.columns[0][i];
                case LOG -> slopes[0] / t;
                case ROOT -> slopes[0] / (2 * Math.sqrt(t));
            };
            if (shape.factor != null) derivative *= shape.factor.values[i];
            if (!Double.isFinite(derivative)) return null;
            boolean rate = shape.link == Link.WAVE || shape.link == Link.EXP;
            jacobian[0][i] = rate ? derivative * shape.x.values[i] : derivative;
            if (n == 2) jacobian[1][i] = derivative * shape.z.values[i];
            if (!Double.isFinite(jacobian[0][i]) || n == 2 && !Double.isFinite(jacobian[1][i])) return null;
        }
        for (int i = 0; i < trial.columns.length; i++) jacobian[n + 1 + i] = trial.columns[i].clone();
        return CenteredLeastSquares.solveUncenteredFullRank(jacobian, trial.fit.residual().clone());
    }

    private boolean emit(Shape shape, Trial fit, boolean simplify) {
        var weights = new Weights(simplify);
        ScientificFormula term = switch (shape.link) {
            case EXP -> weights.scale(fit.a, shape.x.term).exp();
            case WAVE -> wave(shape, fit, weights);
            case LOG, ROOT -> {
                var base = shape.sign > 0 ? shape.x.term : literal(-1).multiply(shape.x.term);
                // Even a tiny nonzero shift may determine the real domain.
                var argument = fit.a == 0 ? base : weights.weight(fit.a, 3e-15).add(base);
                yield shape.link == Link.LOG ? argument.log() : argument.sqrt();
            }
        };
        if (shape.factor != null) term = shape.factor.term.multiply(term);
        if (shape.link != Link.WAVE) term = weights.scale(fit.fit.slopes()[0], term);
        var formula = weights.shift(fit.fit.intercept(), term);
        if (!matches(formula)) { trace.fitRejected(); return false; }
        var model = new EquationModel("inner_coordinate", formula.expression(),
                formula.boundedOperationCount() + 1, weights.parameters, formula);
        if (found.putIfAbsent(model.expression(), model) == null) trace.accepted();
        else trace.duplicate();
        return true;
    }

    private boolean matches(ScientificFormula formula) {
        double spread = 0;
        for (double v : y) spread = Math.max(spread, Math.abs(v - y[0]));
        for (int i = 0; i < y.length; i++) {
            double value = formula.applyAsDouble(rows[i]);
            double tolerance = 1e-9 * Math.min(spread, Math.abs(y[i])) + 64 * Math.ulp(y[i]);
            if (!Double.isFinite(value) || Math.abs(value - y[i]) > tolerance) return false;
        }
        return true;
    }

    private static ScientificFormula wave(Shape shape, Trial fit, Weights weights) {
        var t = weights.scale(fit.a, shape.x.term);
        if (shape.z != null) t = t.add(weights.scale(fit.b, shape.z.term));
        double s = fit.fit.slopes()[0], c = fit.fit.slopes()[1];
        if (!weights.simplify) return weights.scale(s, t.sin()).add(weights.scale(c, t.cos()));
        if (Math.abs(s) < 1e-10 * Math.abs(c)) return weights.scale(c, t.cos());
        if (Math.abs(c) < 1e-10 * Math.abs(s)) return weights.scale(s, t.sin());
        return weights.scale(Math.hypot(s, c), weights.shift(Math.atan2(c, s), t).sin());
    }

    private static final class Weights {
        private final boolean simplify;
        private int parameters;

        Weights(boolean simplify) {
            this.simplify = simplify;
        }

        ScientificFormula scale(double value, ScientificFormula term) {
            if (value == 1 || simplify && Math.abs(value - 1) < 1e-10) return term;
            return weight(value, 1e-8).multiply(term);
        }

        ScientificFormula shift(double value, ScientificFormula term) {
            return value == 0 || simplify && Math.abs(value) < 1e-10 ? term : weight(value, 1e-8).add(term);
        }

        private ScientificFormula weight(double value, double tolerance) {
            var ratio = simplify ? SmallRatio.near(value, tolerance) : null;
            if (ratio != null) return RationalCoordinateFit.fraction(ratio);
            parameters++;
            return literal(value);
        }
    }
}
