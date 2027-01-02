package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Cheap second-stage AUTO routing using the actual expression and fitting observations only. */
record RefinementPlan(Set<SearchCapability> enabled, Map<SearchCapability, String> skipped) {
    private static final class Shape {
        private int columns;
        private int fractions;
        private boolean uncertain, log, radical, exp, division;
        private void inspect(Expr node) {
            if (node instanceof VariableExpr v) {
                columns |= 1 << Integer.parseInt(v.name().substring(1));
                return;
            }
            var f = (FunctionExpr) node;
            if (isLiteral(f)) {
                double d = Math.abs(literalValue(f));
                if (Math.rint(d) != d) {
                    fractions++;
                    uncertain |= Double.toString(d).length() >= 10;
                }
                return;
            }
            switch (operation(f)) {
                case LOG -> log = true;
                case SQRT -> radical = true;
                case EXP -> exp = true;
                case DIVIDE -> division = true;
                default -> { }
            }
            for (var child : f.arguments()) inspect(child);
        }

        private String skipAutomatic(SearchCapability c, boolean product, ScientificFormula original,
                                     double[][] x, boolean plausible) {
            String reason = skip(c, product, x[0].length);
            if (reason != null) return reason;
            if (c == SearchCapability.INVERSE_RESIDUALS
                    && (x[0].length > 8 || original.boundedOperationCount() > 32 || x.length < 15))
                return "inverse search requires 15 rows, up to 8 columns and 32 operations";
            if (!plausible && c != SearchCapability.MISSING_VARIABLES && c != SearchCapability.INVERSE_RESIDUALS
                    && c != SearchCapability.HIGH_PRECISION && c != SearchCapability.JOINT_SCALE)
                return "fitting error exceeds equivalence tolerance";
            if (plausible && c == SearchCapability.MISSING_VARIABLES)
                return "no resolvable fitting residual";
            return null;
        }

        private String skip(SearchCapability c, boolean product, int width) {
            return switch (c) {
                case RATIONAL_REFINEMENT, COMPOSITE_CONSTANTS -> !uncertain ? "no long coefficient" : null;
                case SYMBOLIC_CONSTANTS -> !uncertain && !exp ? "no long coefficient or exponential" : null;
                case JOINT_SCALE -> !product || !division ? "no outer product with a quotient" : null;
                case COMMON_FACTORS -> !product || !radical || !division ? "no divided radical factor" : null;
                case REAL_NORMALIZATION -> !log && !radical ? "no logarithm or radical" : null;
                case RECIPROCAL_LOGS -> !log || !division ? "no logarithm with a quotient" : null;
                case INTEGER_RELATIONS -> !uncertain || fractions > 2 ? "requires one or two fitted coefficients" : null;
                case INVERSE_RESIDUALS -> columns == 0 || Integer.bitCount(columns) == width
                        ? "no omitted input with a varying base expression" : null;
                case MISSING_VARIABLES -> Integer.bitCount(columns) == width ? "all input columns used" : null;
                default -> null;
            };
        }
    }

    static RefinementPlan create(ScientificFormula original, double[][] x, double[] y, Set<SearchCapability> active,
                                 Map<SearchCapability, ActivationMode> modes, EquationSearchDeadline deadline) {
        var enabled = EnumSet.noneOf(SearchCapability.class);
        var skipped = new EnumMap<SearchCapability, String>(SearchCapability.class);
        if (deadline.stopRequested()) return new RefinementPlan(enabled, skipped);
        if (active.isEmpty()) return new RefinementPlan(enabled, skipped);
        var tree = original.portableTree();
        if (tree.isEmpty() || original.depth() > 64 || original.boundedOperationCount() > 500) {
            return new RefinementPlan(active, skipped);
        }
        var shape = new Shape();
        shape.inspect(tree.get());
        boolean product = tree.get() instanceof FunctionExpr f && !isLiteral(f) && operation(f) == MULTIPLY;
        Fit fit = assessFit(original, x, y, deadline);
        if (fit == Fit.STOPPED) return new RefinementPlan(enabled, skipped);
        for (var c : active) {
            if (c.phase() != SearchPhase.REFINEMENT) continue;
            String why = null;
            if (modes.get(c) == ActivationMode.AUTO) {
                why = shape.skipAutomatic(c, product, original, x, fit == Fit.PLAUSIBLE);
                if (why == null) why = RefinementPolicy.skip(c, active, deadline);
            }
            if (why == null) enabled.add(c);
            else skipped.put(c, why);
        }
        return new RefinementPlan(enabled, skipped);
    }

    private enum Fit { PLAUSIBLE, MISMATCH, STOPPED }

    private static Fit assessFit(ScientificFormula original, double[][] x, double[] y, EquationSearchDeadline deadline) {
        // Hold every fifth observation back, including from decisions about running diagnostics.
        for (int i = 0; i < y.length; i++) {
            if (i % 8 == 0 && deadline.stopRequested()) return Fit.STOPPED;
            if (i % 5 == 4) continue;
            double error = Math.abs(original.applyAsDouble(x[i]) - y[i]);
            if (!(error <= 1e-8 + 1e-6 * Math.abs(y[i]))) return Fit.MISMATCH;
        }
        return Fit.PLAUSIBLE;
    }
}
