package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;

/** Screens nonlinear responses after constructing inner coordinates. An inner difference or
 * quotient need not predict the response on its own. All shortlisting uses fitting rows. */
final class NestedArgumentSearch {
    private static final int SCREEN_ROWS = 48;
    private static final int FINALISTS = 12;
    private static final ScientificFormula ONE = ScientificFormula.literal(1);

    private record Link(DoubleUnaryOperator value, UnaryOperator<ScientificFormula> bind) {}
    private static final List<Link> LINKS = List.of(
            new Link(Math::sin, ScientificFormula::sin), new Link(Math::cos, ScientificFormula::cos),
            new Link(Math::exp, ScientificFormula::exp), new Link(Math::log, ScientificFormula::log),
            new Link(Math::sqrt, ScientificFormula::sqrt));
    private static final List<Link> SHIFTED_LINKS = LINKS.stream().flatMap(link -> java.util.stream.Stream.of(
            new Link(v -> 1 + link.value.applyAsDouble(v), f -> ONE.add(link.bind.apply(f))),
            new Link(v -> 1 - link.value.applyAsDouble(v), f -> ONE.subtract(link.bind.apply(f))))).toList();


    private NestedArgumentSearch() {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, true, false);
    }

    static List<EquationModel> fit(double[][] x, double[] y, boolean nested, boolean modulated) {
        int width = x[0].length;
        if (width > 8 || y.length < 20 || width == 1 && !modulated) return List.of();
        int n = Math.min(SCREEN_ROWS, y.length);
        var rows = new double[n][];
        var sample = new double[n];
        for (int i = 0; i < n; i++) {
            int index = i * y.length / n;
            rows[i] = x[index];
            sample[i] = y[index];
        }
        var linear = Projection.target(sample);
        if (linear == null) return List.of();
        var factors = nested ? Projection.target(logMagnitude(sample)) : null;
        var axes = new ScientificFormula[width];
        for (int i = 0; i < width; i++) {
            axes[i] = ScientificFormula.input(i);
            if (factors != null) factors = factors.with(logMagnitude(values(axes[i], rows)));
        }
        var waves = modulated ? ModulatedHarmonicSearch.screen(rows, sample) : null;
        var screen = new Screen(rows, linear, waves, nested);
        if (waves != null) for (var axis : axes) waves.consider(axis, values(axis, rows));
        screen.considerCoordinates(axes, factors);
        var models = new ArrayList<EquationModel>();
        for (var proposal : screen.additive.entries) {
            var formula = proposal.link.bind.apply(proposal.argument);
            var column = values(formula, x);
            if (Arrays.stream(column).anyMatch(v -> !Double.isFinite(v))) continue;
            double slope = CenteredLeastSquares.solve(new double[][] {column.clone()}, y.clone())[0];
            if (!Double.isFinite(slope) || slope == 0) continue;
            double intercept = 0;
            for (int i = 0; i < y.length; i++) intercept += (y[i] - slope * column[i]) / y.length;
            if (!Double.isFinite(intercept)) continue;
            var term = ScientificFormula.literal(slope).multiply(formula);
            double originSlope = CenteredLeastSquares.solve(new double[][] {column}, y.clone(), false)[0];
            if (Double.isFinite(originSlope) && originSlope != 0) {
                add(models, ScientificFormula.literal(originSlope).multiply(formula), 1);
            }
            add(models, ScientificFormula.literal(intercept).add(term), 2);
        }
        for (var proposal : screen.multiplicative.entries) {
            var factor = proposal.link.bind.apply(proposal.argument);
            PowerProductSearch.fitNestedFactor(x, y, proposal.base, factor, models);
        }
        screen.phases.fit(x, y, models);
        if (waves != null) waves.fit(x, y, models);
        return models;
    }

    static void add(List<EquationModel> list, ScientificFormula formula, int parameters) {
        list.add(new EquationModel("nested_argument", formula.expression(), 1 + formula.boundedOperationCount(),
                parameters, formula));
    }

    private static double[] values(ScientificFormula formula, double[][] x) {
        var result = new double[x.length];
        for (int i = 0; i < x.length; i++) result[i] = formula.applyAsDouble(x[i]);
        return result;
    }

    private static double[] logMagnitude(double[] values) {
        return Arrays.stream(values).map(v -> Math.log(Math.abs(v))).toArray();
    }

    private static final class Screen {
        final Shortlist additive = new Shortlist();
        final Shortlist multiplicative = new Shortlist();
        final double[][] rows;
        final Projection target;
        final NestedPhaseSearch phases;
        final double[] linked;
        final double[] work;

        final ModulatedHarmonicSearch waves;
        final boolean nested;

        Screen(double[][] rows, Projection target, ModulatedHarmonicSearch waves, boolean nested) {
            this.waves = waves;
            this.nested = nested;
            this.rows = rows;
            this.target = target;
            phases = new NestedPhaseSearch(target.target);
            linked = new double[rows.length];
            work = new double[rows.length];
        }

        void considerCoordinates(ScientificFormula[] axes, Projection factors) {
            for (int i = 0; i < axes.length; i++) {
                for (int j = i + 1; j < axes.length; j++) {
                    var a = axes[i];
                    var b = axes[j];
                    for (var base : List.of(a.add(b), a.subtract(b), b.subtract(a), a.multiply(b), a.divide(b), b.divide(a))) {
                        var projected = factors == null ? null : factors.with(logMagnitude(values(base, rows)));
                        test(base, base, projected);
                        considerThirdAxis(axes, i, j, base, projected);
                    }
                }
            }
        }

        private void considerThirdAxis(ScientificFormula[] axes, int first, int second,
                                       ScientificFormula base, Projection projected) {
            for (int k = 0; k < axes.length; k++) {
                if (k == first || k == second) continue;
                var c = axes[k];
                test(base, base.multiply(c), projected);
                test(base, base.divide(c), projected);
                test(base, c.divide(base), projected);
                test(base, base.add(c), projected);
                test(base, base.subtract(c), projected);
                test(base, c.subtract(base), projected);
            }
        }

        void test(ScientificFormula base, ScientificFormula argument, Projection projected) {
            double[] coordinates = values(argument, rows);
            if (waves != null) waves.consider(argument, coordinates);
            if (!nested) return;
            phases.consider(argument, coordinates);
            for (var link : LINKS) {
                for (int i = 0; i < rows.length; i++) linked[i] = link.value.applyAsDouble(coordinates[i]);
                var loss = target.loss(linked, work);
                additive.offer(loss, base, argument, link);
                if (projected != null) multiplicative(base, argument, link, projected);
            }
            if (projected != null) {
                // A background inside a varying envelope cannot be absorbed by an output intercept.
                for (var link : SHIFTED_LINKS) {
                    for (int i = 0; i < rows.length; i++) linked[i] = link.value.applyAsDouble(coordinates[i]);
                    multiplicative(base, argument, link, projected);
                }
            }
        }

        private void multiplicative(ScientificFormula base, ScientificFormula argument, Link link, Projection projected) {
            for (int i = 0; i < linked.length; i++) linked[i] = Math.log(Math.abs(linked[i]));
            multiplicative.offer(projected.loss(linked, work), base, argument, link);
        }
    }

    private record Proposal(double loss, ScientificFormula base, ScientificFormula argument, Link link) {}
    private static final class Shortlist {
        final List<Proposal> entries = new ArrayList<>();

        void offer(double loss, ScientificFormula base, ScientificFormula argument, Link link) {
            if (!Double.isFinite(loss)) return;
            int index = entries.size();
            while (index > 0 && loss < entries.get(index - 1).loss) index--;
            if (index >= FINALISTS) return;
            entries.add(index, new Proposal(loss, base, argument, link));
            if (entries.size() > FINALISTS) entries.removeLast();
        }
    }

    /** Remove the shared linear directions before screening one additional factor. This
     * avoids refitting powers of all raw columns separately for every elementary function. */
    private record Projection(double[] target, List<double[]> basis) {
        static Projection target(double[] values) {
            var centered = new double[values.length];
            if (!center(values, centered)) return null;
            double norm = dot(centered, centered);
            return norm > 0 ? new Projection(centered, List.of()) : null;
        }

        Projection with(double[] values) {
            var direction = new double[values.length];
            double norm = independent(values, direction);
            if (!(norm > 1e-18)) return this;
            double length = Math.sqrt(norm);
            for (int i = 0; i < direction.length; i++) direction[i] /= length;
            var next = target.clone();
            remove(next, direction);
            var expanded = new ArrayList<>(basis);
            expanded.add(direction);
            return new Projection(next, expanded);
        }

        double loss(double[] values, double[] direction) {
            double norm = independent(values, direction);
            if (!(norm > 1e-18)) return Double.POSITIVE_INFINITY;
            double projection = dot(target, direction) / norm;
            // Explicit residuals distinguish near-exact forms below the cancellation limit of SSE - gain.
            double error = 0;
            for (int i = 0; i < target.length; i++) {
                double residual = target[i] - projection * direction[i];
                error += residual * residual;
            }
            return error;
        }

        private double independent(double[] values, double[] centered) {
            if (!center(values, centered)) return 0;
            for (var direction : basis) remove(centered, direction);
            return dot(centered, centered);
        }

        private static boolean center(double[] values, double[] centered) {
            double scale = 0;
            for (double v : values) scale = Math.max(scale, Math.abs(v));
            if (!(scale > 0 && Double.isFinite(scale))) return false;
            double origin = values[0] / scale;
            double mean = 0;
            for (int i = 0; i < values.length; i++) {
                centered[i] = values[i] / scale - origin;
                mean += centered[i] / values.length;
            }
            for (int i = 0; i < values.length; i++) centered[i] -= mean;
            return true;
        }

        private static void remove(double[] values, double[] direction) {
            double coefficient = dot(values, direction);
            for (int i = 0; i < values.length; i++) values[i] -= coefficient * direction[i];
        }

        private static double dot(double[] a, double[] b) {
            double result = 0;
            for (int i = 0; i < a.length; i++) result += a[i] * b[i];
            return result;
        }
    }
}
