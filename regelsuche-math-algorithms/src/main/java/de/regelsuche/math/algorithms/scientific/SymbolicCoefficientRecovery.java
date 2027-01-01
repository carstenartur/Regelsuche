package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;

/** Bounded discrete coefficient hypotheses; never fits coefficients on validation rows. */
final class SymbolicCoefficientRecovery {
    private static final double PARAMETER_TOLERANCE = 1e-6;
    private static final double MAXIMUM_COEFFICIENT = 1e6;
    private static final double RELATIVE_LOSS_ALLOWANCE = 0.001;
    private static final double ROUNDING_ALLOWANCE = 128 * Math.ulp(1.0);
    private static final int MAXIMUM_DENOMINATOR = 16;

    private SymbolicCoefficientRecovery() {}

    record Recovery(List<RankedEquation> ranked, Optional<RankedEquation> choice,
                    Optional<RankedEquation> relative) {}

    static Recovery apply(List<RankedEquation> ranked, Optional<RankedEquation> choice,
                          Optional<RankedEquation> relative, double[][] x, double[] y, int[][] folds,
                          IdentityHashMap<EquationModel, EquationModel> unrestricted) {
        var proposals = new ArrayList<EquationModel>();
        for (var entry : ranked) {
            var raw = entry.model();
            var variant = variant(raw);
            if (variant != null && Arrays.stream(folds).allMatch(rows -> compatible(raw, variant, x, y, rows))) {
                proposals.add(variant);
                unrestricted.put(variant, raw);
            }
        }
        if (proposals.isEmpty()) return new Recovery(ranked, choice, Optional.empty());
        var additions = ModelValidation.rank(proposals, x, y, folds[1], folds[2]);
        var combined = new ArrayList<>(ranked);
        combined.addAll(additions);
        combined.sort(ModelValidation.ORDER);
        return new Recovery(List.copyOf(combined), preferred(choice, additions, unrestricted).or(() -> choice),
                preferred(relative, additions, unrestricted));
    }

    private static Optional<RankedEquation> preferred(Optional<RankedEquation> original,
            List<RankedEquation> additions, IdentityHashMap<EquationModel, EquationModel> unrestricted) {
        return original.flatMap(selected -> additions.stream()
                .filter(peer -> unrestricted.get(peer.model()) == selected.model()).findFirst());
    }

    static EquationModel variant(EquationModel raw) {
        if (raw.fittedParameterCount() < 1 || raw.signalComponent().isPresent()) return null;
        var formula = raw.formula().orElse(null);
        if (formula == null || formula.portableTree().isEmpty()) return null;
        var candidate = rebuild(formula.tree(), false);
        if (candidate.tree().equals(formula.tree())) return null;
        return new EquationModel("symbolic_coefficients_" + raw.family(), candidate.expression(),
                candidate.boundedOperationCount() + 1, raw.fittedParameterCount(), candidate);
    }

    private static ScientificFormula rebuild(Expr node, boolean exponent) {
        if (node instanceof VariableExpr variable) {
            return ScientificFormula.input(Integer.parseInt(variable.name().substring(1)));
        }
        var function = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(function)) {
            double value = ScientificFormula.literalValue(function);
            return exponent ? ScientificFormula.literal(value) : simple(value);
        }
        var op = ScientificFormula.operation(function);
        var left = rebuild(function.argument(), exponent);
        if (function.arguments().size() == 1) return left.unary(op);
        // Changing any part of an exponent can change the real domain of a power.
        var right = rebuild(function.arguments().get(1), exponent || op == ScientificFormula.Op.POWER);
        return left.binary(op, right);
    }

    private static ScientificFormula simple(double value) {
        if (!Double.isFinite(value) || Math.abs(value) > MAXIMUM_COEFFICIENT || value == Math.rint(value)) {
            return ScientificFormula.literal(value);
        }
        double tolerance = PARAMETER_TOLERANCE * Math.max(1, Math.abs(value));
        for (int denominator = 1; denominator <= MAXIMUM_DENOMINATOR; denominator++) {
            long numerator = Math.round(value * denominator);
            double rational = (double) numerator / denominator;
            if (Math.abs(value - rational) <= tolerance) {
                var result = ScientificFormula.literal(numerator);
                return denominator == 1 ? result : result.divide(ScientificFormula.literal(denominator));
            }
        }
        return ScientificFormula.literal(value);
    }

    /** Each observation keeps its resolved precision; scaling precedes subtraction to avoid overflow. */
    static boolean compatible(EquationModel raw, EquationModel variant, double[][] x, double[] y, int[] rows) {
        if (rows.length == 0) return false;
        for (int row : rows) {
            double reference = y[row];
            double original = raw.predict(x[row]);
            double revised = variant.predict(x[row]);
            if (!Double.isFinite(reference) || !Double.isFinite(original) || !Double.isFinite(revised)) return false;
            double magnitude = Math.max(Math.abs(reference), Math.max(Math.abs(original), Math.abs(revised)));
            if (magnitude == 0) continue;
            double before = Math.abs(original / magnitude - reference / magnitude);
            double after = Math.abs(revised / magnitude - reference / magnitude);
            if (after > before + Math.max(ROUNDING_ALLOWANCE, RELATIVE_LOSS_ALLOWANCE * before)) return false;
        }
        return true;
    }
}
