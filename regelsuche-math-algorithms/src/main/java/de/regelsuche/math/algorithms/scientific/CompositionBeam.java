package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Choose candidates for further composition. This does not change validation or the final ranking. */
final class CompositionBeam {
    record Entry(ScientificFormula formula, double loss) {}

    private CompositionBeam() {}

    /** Stable ties retain the generation order. Keep the best member of each shape, then fill by loss. */
    static List<Entry> select(List<Entry> candidates, int limit, boolean diverse) {
        if (limit < 0) throw new IllegalArgumentException("negative beam width");
        if (limit == 0 || candidates.isEmpty()) return List.of();
        var ranked = new ArrayList<>(candidates);
        ranked.sort(Comparator.comparingDouble(Entry::loss));
        int width = Math.min(limit, ranked.size());
        if (!diverse || width == 1 || width == ranked.size()) return List.copyOf(ranked.subList(0, width));

        var shapes = new HashSet<String>();
        var chosen = new boolean[ranked.size()];
        var key = new StringBuilder();
        int remaining = width;
        for (int i = 0; i < ranked.size() && remaining > 0; i++) {
            var formula = ranked.get(i).formula();
            // Bound recursion and expansion of shared subtrees during selection.
            // Treat opaque and unusually large programs as distinct without expanding them.
            boolean fresh = true;
            if (formula.depth() <= 64 && formula.boundedOperationCount() <= 1024 && formula.portableTree().isPresent()) {
                key.setLength(0);
                appendShape(core(formula.tree()), key);
                fresh = shapes.add(key.toString());
            }
            if (fresh) {
                chosen[i] = true;
                remaining--;
            }
        }
        var result = new ArrayList<Entry>(width);
        for (int i = 0; i < ranked.size() && result.size() < width; i++) {
            if (!chosen[i] && remaining == 0) continue;
            if (!chosen[i]) remaining--;
            result.add(ranked.get(i));
        }
        return List.copyOf(result);
    }

    /** Ignore outer affine calibration for grouping only. A reciprocal is not a scaling. */
    private static Expr core(Expr node) {
        while (node instanceof FunctionExpr fn && fn.arguments().size() == 2) {
            var left = fn.argument();
            var right = fn.arguments().get(1);
            switch (ScientificFormula.operation(fn)) {
                case ADD, SUBTRACT, MULTIPLY -> {
                    if (constant(left)) node = right;
                    else if (constant(right)) node = left;
                    else return node;
                }
                case DIVIDE -> {
                    if (!constant(right)) return node;
                    node = left;
                }
                default -> { return node; }
            }
        }
        return node;
    }

    private static boolean constant(Expr node) {
        return node instanceof FunctionExpr fn && ScientificFormula.isLiteral(fn);
    }

    /** Prefix encoding with fixed operator arities, exact axis names and one token for all numbers. */
    private static void appendShape(Expr node, StringBuilder key) {
        if (node instanceof VariableExpr variable) {
            key.append(variable.name()).append(';');
        } else if (constant(node)) {
            key.append('#');
        } else {
            var fn = (FunctionExpr) node;
            key.append((char) ('A' + ScientificFormula.operation(fn).ordinal()));
            for (var child : fn.arguments()) appendShape(child, key);
        }
    }
}
