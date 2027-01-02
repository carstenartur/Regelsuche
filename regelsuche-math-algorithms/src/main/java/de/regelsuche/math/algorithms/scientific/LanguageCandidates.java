package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.List;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

/** Bounded first pass over the requested vocabulary, using only the fitting split.
 * Unmodified operators and affine fits compete under the same validation as the rest. */
final class LanguageCandidates {
    private static final int LIMIT = 128;
    private final FormulaLanguage language;
    private final EquationSearchDeadline deadline;
    private final double[][] x;
    private final double[] y;
    private final List<EquationModel> models = new ArrayList<>();
    private int attempted;

    private LanguageCandidates(FormulaLanguage language, double[][] x, double[] y, EquationSearchDeadline deadline) {
        this.language = language;
        this.deadline = deadline;
        this.x = x;
        this.y = y;
    }

    static List<EquationModel> generate(double[][] x, double[] y, EquationSearchDeadline deadline) {
        return new LanguageCandidates(SearchGrammar.current(), x, y, deadline).generate();
    }

    private boolean done() { return attempted >= LIMIT || deadline.stopRequested(); }

    private List<EquationModel> generate() {
        var axes = new ScientificFormula[x[0].length];
        for (int i = 0; i < axes.length; i++) axes[i] = ScientificFormula.input(i);
        if (language.restricted()) for (var axis : axes) offer(axis);
        for (boolean preferred : new boolean[]{true, false}) {
            if (!preferred && !language.restricted()) break;
            if (!offerUnary(axes, preferred) || !offerBinary(axes, preferred)) return models;
        }
        offerRoots(axes);
        return models;
    }

    private boolean offerUnary(ScientificFormula[] axes, boolean preferred) {
        for (var op : FormulaOperator.values()) {
            if (done()) return false;
            if (!language.allows(op) || language.prefers(op) != preferred || binary(op)) continue;
            for (var axis : axes) offer(axis.unary(ScientificFormula.Op.valueOf(op.name())));
        }
        return true;
    }

    private boolean offerBinary(ScientificFormula[] axes, boolean preferred) {
        for (var op : FormulaOperator.values()) {
            if (!language.allows(op) || language.prefers(op) != preferred || !binary(op)) continue;
            for (int i = 0; i < axes.length; i++) {
                for (int j = 0; j < axes.length; j++) {
                    if (done()) return false;
                    if ((op == ADD || op == MULTIPLY) && i > j || i == j && op != MULTIPLY) continue;
                    offer(axes[i].binary(ScientificFormula.Op.valueOf(op.name()), axes[j]));
                }
            }
        }
        return true;
    }

    private void offerRoots(ScientificFormula[] axes) {
        if (language.restricted() && !language.allows(SQRT) && language.allows(LOG)
                && language.allows(EXP) && language.allows(DIVIDE)) {
            for (int i = 0; i < axes.length && !done(); i++) {
                offerRoot(axes[i]);
                for (int j = i + 1; j < axes.length && !done(); j++) {
                    if (language.allows(ADD)) {
                        var sum = axes[i].add(axes[j]);
                        offerRoot(sum);
                        if (language.allows(SUBTRACT)) offerRoot(literal(0).subtract(sum));
                    }
                    if (language.allows(SUBTRACT)) {
                        offerRoot(axes[i].subtract(axes[j]));
                        offerRoot(axes[j].subtract(axes[i]));
                    }
                }
            }
        }
    }

    private void offerRoot(ScientificFormula term) {
        if (done()) return;
        for (var row : x) if (!(term.applyAsDouble(row) > 0)) return;
        offer(term.log().divide(literal(2)).exp());
    }

    private static boolean binary(FormulaOperator op) {
        return switch (op) {
            case ADD, SUBTRACT, MULTIPLY, DIVIDE, POWER -> true;
            default -> false;
        };
    }

    private void offer(ScientificFormula term) {
        if (done()) return;
        attempted++;
        if (!language.restricted()) {
            if (improvesMean(term)) add(term, 0);
            return;
        }
        double mean = 0, target = 0, variance = 0, covariance = 0;
        for (int i = 0; i < y.length; i++) {
            double value = term.applyAsDouble(x[i]);
            if (!Double.isFinite(value)) return;
            double dx = value - mean;
            mean += dx / (i + 1);
            target += (y[i] - target) / (i + 1);
            variance += dx * (value - mean);
            covariance += dx * (y[i] - target);
        }
        add(term, 0);
        if (!(variance > 0)) return;
        if (!language.allows(MULTIPLY) || !language.allows(ADD)) {
            fitSingleParameter(term, mean, target, covariance, variance);
            return;
        }
        double scale = covariance / variance;
        double offset = target - scale * mean;
        if (!Double.isFinite(scale) || !Double.isFinite(offset) || scale == 0) return;
        if (scale == 1 && offset == 0) return;
        var fitted = scale == 1 ? term : literal(scale).multiply(term);
        if (offset != 0) fitted = literal(offset).add(fitted);
        add(fitted, 2);
    }

    /** A preference alone adds no fitted parameters. Screen raw proposals on fitting rows only. */
    private boolean improvesMean(ScientificFormula term) {
        double mean = 0, total = 0, residual = 0;
        for (int i = 0; i < y.length; i++) {
            double value = term.applyAsDouble(x[i]);
            double difference = value - y[i];
            if (!Double.isFinite(difference)) return false;
            residual += difference * difference;
            double delta = y[i] - mean;
            mean += delta / (i + 1);
            total += delta * (y[i] - mean);
        }
        return Double.isFinite(total) && residual < total;
    }

    private void fitSingleParameter(ScientificFormula term, double mean, double target,
                                    double covariance, double variance) {
        double offset = target - mean;
        if (Double.isFinite(offset) && offset != 0) {
            if (language.allows(ADD)) add(literal(offset).add(term), 1);
            else if (language.allows(SUBTRACT)) add(term.subtract(literal(-offset)), 1);
        }
        if (language.allows(MULTIPLY)) {
            double scale = (covariance + y.length * mean * target) / (variance + y.length * mean * mean);
            if (Double.isFinite(scale) && scale != 0 && scale != 1) add(literal(scale).multiply(term), 1);
        }
    }

    private void add(ScientificFormula formula, int parameters) {
        models.add(new EquationModel("operator_basis", formula.expression(),
                1 + formula.boundedOperationCount() + parameters, parameters, formula));
    }
}
