package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.List;

/** Bounded structural operations on the existing portable AST; no display parsing or task routing. */
final class FormulaTreeOps {
    private FormulaTreeOps() {}

    static boolean withinBounds(ScientificFormula formula, int columns, EquationCandidateBudget budget) {
        if (formula == null || formula.portableTree().isEmpty() || formula.depth() > budget.maxDepth()) return false;
        return withinBounds(formula.tree(), columns, budget);
    }

    static boolean withinBounds(Expr tree, int columns, EquationCandidateBudget budget) {
        int[] left = {budget.maxNodes()};
        return check(tree, columns, budget.maxDepth(), left);
    }

    private static boolean check(Expr tree, int columns, int depth, int[] left) {
        if (depth < 0 || --left[0] < 0) return false;
        if (tree instanceof VariableExpr variable) {
            var name = variable.name();
            return ScientificFormula.validInput(name, columns);
        }
        if (!(tree instanceof FunctionExpr function)) return false;
        if (ScientificFormula.isLiteral(function)) {
            try {
                double value = ScientificFormula.literalValue(function);
                return Double.isFinite(value) && ScientificFormula.literalTree(value).equals(function);
            } catch (IllegalArgumentException ex) { return false; }
        }
        ScientificFormula.Op op;
        try { op = ScientificFormula.operation(function); }
        catch (IllegalArgumentException ex) { return false; }
        int arity = switch (op) {
            case ADD, SUBTRACT, MULTIPLY, DIVIDE, POWER -> 2;
            default -> 1;
        };
        if (function.arguments().size() != arity) return false;
        for (var child : function.arguments()) if (!check(child, columns, depth - 1, left)) return false;
        return true;
    }

    static int nodes(Expr tree) {
        var sizes = new java.util.IdentityHashMap<Expr,Integer>();
        var pending = new java.util.ArrayDeque<Expr>();
        pending.push(tree);
        while (!pending.isEmpty()) {
            var node = pending.peek();
            long count = 1;
            if (node instanceof FunctionExpr fn) {
                for (var child : fn.arguments()) {
                    Integer n = sizes.get(child);
                    if (n == null) {
                        pending.push(child);
                        break;
                    }
                    count += n;
                }
            }
            if (pending.peek() == node) sizes.put(pending.pop(),(int)Math.min(count,Integer.MAX_VALUE));
        }
        return sizes.get(tree);
    }

    static List<Expr> subtrees(Expr tree) {
        var result = new ArrayList<Expr>();
        collect(tree, result);
        return result;
    }

    private static void collect(Expr tree, List<Expr> result) {
        result.add(tree);
        if (tree instanceof FunctionExpr function) for (var child : function.arguments()) collect(child, result);
    }

    /** Preorder occurrence replacement preserves the remainder of the typed expression. */
    static Expr replace(Expr tree, int position, Expr replacement) {
        return replace(tree, new int[]{position}, replacement);
    }

    private static Expr replace(Expr tree, int[] position, Expr replacement) {
        if (position[0]-- == 0) return replacement;
        if (!(tree instanceof FunctionExpr function) || function.arguments().isEmpty()) return tree;
        var children = new ArrayList<Expr>(function.arguments().size());
        for (var child : function.arguments()) children.add(replace(child, position, replacement));
        return new FunctionExpr(function.name(), children);
    }

    static boolean literal(Expr tree) {
        return tree instanceof FunctionExpr function && ScientificFormula.isLiteral(function);
    }

    static String shape(Expr tree) {
        if (tree instanceof VariableExpr variable) return variable.name();
        var function = (FunctionExpr) tree;
        if (ScientificFormula.isLiteral(function)) return "c";
        var result = new StringBuilder(function.name()).append('(');
        for (int i = 0; i < function.arguments().size(); i++) {
            var child = function.arguments().get(i);
            if (function.name().equals("power") && i == 1 && literal(child)) {
                result.append(ScientificFormula.literalValue((FunctionExpr) child));
            } else result.append(shape(child));
            result.append(',');
        }
        return result.append(')').toString();
    }
}
