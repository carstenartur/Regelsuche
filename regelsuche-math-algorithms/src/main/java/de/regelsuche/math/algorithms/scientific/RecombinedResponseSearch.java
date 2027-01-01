package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bounded two-child expression search. Structure selection and coefficient estimation use the fitting fold. */
final class RecombinedResponseSearch {
    private static final int SCREEN_ROWS = 40;
    private static final int REFITS = 8;
    private static final int MAX_PATTERN_STEPS = 64;
    private static final double MAX_RATE = 8;
    private static final double[] START_RATES = {0.5, 1, 2, 4};
    private static final List<ScientificFormula.Op> OPERATORS = List.of(
            ScientificFormula.Op.SIN, ScientificFormula.Op.COS, ScientificFormula.Op.EXP, ScientificFormula.Op.TANH);

    private RecombinedResponseSearch() {}

    private record Atom(int axis, ScientificFormula.Op operator, double scale) {
        double[] evaluate(double rate, double[][] rows) {
            double coefficient = rate / scale;
            if (!Double.isFinite(coefficient)) return null;
            double[] values = new double[rows.length];
            for (int i = 0; i < rows.length; i++) {
                values[i] = operator.evaluate(coefficient * rows[i][axis], 0);
                if (!Double.isFinite(values[i])) return null;
            }
            return values;
        }

        ScientificFormula formula(double rate) {
            return ScientificFormula.literal(rate / scale).multiply(ScientificFormula.input(axis)).unary(operator);
        }
    }

    private record Seed(Atom atom, double rate, double[] values) {}
    private record Structure(Atom left, Atom right, boolean product) {}
    private record Start(Structure structure, double leftRate, double rightRate, double error) {}
    private record Fit(double leftRate, double rightRate, ResidualSpectrumSearch.Fit linear) {}

    static List<EquationModel> fit(double[][] x, double[] y) {
        if (y.length < 24 || x[0].length > 4) return List.of();
        int count = Math.min(SCREEN_ROWS, y.length);
        double[][] rows = new double[count][];
        double[] response = new double[count];
        for (int i = 0; i < count; i++) {
            int index = i * (x.length - 1) / (count - 1);
            rows[i] = x[index];
            response[i] = y[index];
        }
        // Insertion order breaks score ties reproducibly in grammar order.
        Map<Structure, Start> best = new LinkedHashMap<>();
        var previousSeeds = new ArrayList<Seed>();
        for (int axis = 0; axis < x[0].length; axis++) {
            double scale = 0;
            for (double[] row : x) scale = Math.max(scale, Math.abs(row[axis]));
            if (scale == 0) continue;
            for (var operator : OPERATORS) {
                var atom = new Atom(axis, operator, scale);
                var newSeeds = new ArrayList<Seed>();
                for (double initial : START_RATES) {
                    addSeed(newSeeds, atom, initial, rows);
                    if (operator == ScientificFormula.Op.EXP) addSeed(newSeeds, atom, -initial, rows);
                }
                for (var left : previousSeeds) {
                    for (var right : newSeeds) {
                        offer(left, right, false, response, best);
                        offer(left, right, true, response, best);
                    }
                }
                previousSeeds.addAll(newSeeds);
            }
        }
        var result = new ArrayList<EquationModel>();
        for (var start : best.values().stream().sorted(Comparator.comparingDouble(Start::error)).limit(REFITS).toList()) {
            var fit = refine(start, x, y);
            if (fit != null) result.add(model(start.structure(), fit));
        }
        return result;
    }

    private static void addSeed(List<Seed> seeds, Atom atom, double rate, double[][] rows) {
        var values = atom.evaluate(rate, rows);
        if (values != null) seeds.add(new Seed(atom, rate, values));
    }

    private static void offer(Seed left, Seed right, boolean product, double[] y, Map<Structure, Start> best) {
        var fit = profile(left.values(), right.values(), product, y);
        if (fit == null) return;
        var structure = new Structure(left.atom(), right.atom(), product);
        var previous = best.get(structure);
        if (previous == null || fit.sse() < previous.error()) {
            best.put(structure, new Start(structure, left.rate(), right.rate(), fit.sse()));
        }
    }

    private static ResidualSpectrumSearch.Fit profile(double[] left, double[] right, boolean product, double[] y) {
        if (left == null || right == null) return null;
        double[][] terms = {left, right};
        if (product) {
            double[] combined = new double[y.length];
            for (int i = 0; i < combined.length; i++) {
                combined[i] = left[i] * right[i];
                if (!Double.isFinite(combined[i])) return null;
            }
            terms = new double[][]{combined};
        }
        var fit = ResidualSpectrumSearch.profile(terms, y, new double[0]);
        if (!Double.isFinite(fit.sse())) return null;
        for (double slope : fit.slopes()) if (slope == 0 || !Double.isFinite(slope)) return null;
        return fit;
    }

    /** Refit every linear coefficient for each pair of trial rates. Diagonal moves let rates change together. */
    private static Fit refine(Start start, double[][] x, double[] y) {
        var structure = start.structure();
        var best = evaluate(structure, start.leftRate(), start.rightRate(), x, y);
        if (best == null) return null;
        double step = 0.5;
        for (int i = 0; i < MAX_PATTERN_STEPS && step > 1e-8; i++) {
            var anchor = best;
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    var trial = evaluate(structure, anchor.leftRate() + a * step, anchor.rightRate() + b * step, x, y);
                    if (trial != null && trial.linear().sse() < best.linear().sse()) best = trial;
                }
            }
            if (best == anchor) step *= 0.5;
        }
        return best;
    }

    private static Fit evaluate(Structure structure, double a, double b, double[][] x, double[] y) {
        if (a == 0 || b == 0 || Math.abs(a) > MAX_RATE || Math.abs(b) > MAX_RATE) return null;
        var fit = profile(structure.left().evaluate(a, x), structure.right().evaluate(b, x), structure.product(), y);
        return fit == null ? null : new Fit(a, b, fit);
    }

    private static EquationModel model(Structure structure, Fit fit) {
        var left = structure.left().formula(fit.leftRate());
        var right = structure.right().formula(fit.rightRate());
        var response = ScientificFormula.literal(fit.linear().intercept());
        var weight = ScientificFormula.literal(fit.linear().slopes()[0]);
        var formula = structure.product() ? response.add(weight.multiply(left.multiply(right)))
                : response.add(weight.multiply(left)).add(ScientificFormula.literal(fit.linear().slopes()[1]).multiply(right));
        return new EquationModel("recombined_response", formula.expression(), formula.boundedOperationCount() + 1,
                fit.linear().slopes().length + 3, formula);
    }
}
