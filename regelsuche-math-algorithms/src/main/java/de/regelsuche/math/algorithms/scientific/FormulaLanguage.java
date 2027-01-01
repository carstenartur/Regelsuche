package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.EnumSet;
import java.util.Set;

/**
 * Syntax of executable model trees. Preferences influence proposal order only.
 * A named constant in the dictionary uses its existing executable construction,
 * which must also satisfy the operator restrictions. Numeric coefficients remain free.
 */
public record FormulaLanguage(Set<FormulaOperator> allowedOperators, Set<FormulaOperator> preferredOperators,
                              Set<FormulaConstant> allowedConstants) {
    private static final FormulaLanguage ALL = new FormulaLanguage(
            EnumSet.allOf(FormulaOperator.class), Set.of(), EnumSet.allOf(FormulaConstant.class));

    public FormulaLanguage {
        allowedOperators = Set.copyOf(allowedOperators);
        preferredOperators = Set.copyOf(preferredOperators);
        allowedConstants = Set.copyOf(allowedConstants);
        if (!allowedOperators.containsAll(preferredOperators))
            throw new IllegalArgumentException("preferred operators must be allowed");
    }

    public static FormulaLanguage unrestricted() { return ALL; }

    public boolean restricted() {
        return allowedOperators.size() != ALL.allowedOperators.size() || allowedConstants.size() != ALL.allowedConstants.size();
    }

    public boolean allows(FormulaOperator operator) { return allowedOperators.contains(operator); }
    public boolean prefers(FormulaOperator operator) { return preferredOperators.contains(operator); }

    /** With hard limits we require a checkable tree. Never interpret a model's display string. */
    public boolean allows(ScientificFormula formula) {
        if (!restricted()) return true;
        if (formula.portableTree().isEmpty()) return false;
        var seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<Expr,Boolean>());
        var stack = new java.util.ArrayDeque<Expr>();
        stack.push(formula.tree());
        while (!stack.isEmpty()) {
            var node = stack.pop();
            if (!seen.add(node) || !(node instanceof FunctionExpr fn) || ScientificFormula.isLiteral(fn)) continue;
            var op = FormulaOperator.valueOf(ScientificFormula.operation(fn).name());
            if (!allows(op) || excludedConstant(op,fn)) return false;
            fn.arguments().forEach(stack::push);
        }
        return true;
    }

    private boolean excludedConstant(FormulaOperator op, FunctionExpr fn) {
        return switch (op) {
            case EXP -> !allowedConstants.contains(FormulaConstant.E) && is(fn.argument(), 1);
            case SQRT -> !allowedConstants.contains(FormulaConstant.SQRT_TWO) && is(fn.argument(), 2);
            case MULTIPLY -> !allowedConstants.contains(FormulaConstant.PI) && is(fn.argument(), 4)
                    && fn.arguments().get(1) instanceof FunctionExpr right && right.name().equals("atan")
                    && is(right.argument(), 1);
            default -> false;
        };
    }

    private static boolean is(Expr node, double expected) {
        return node instanceof FunctionExpr fn && ScientificFormula.isLiteral(fn)
                && ScientificFormula.literalValue(fn) == expected;
    }
}
