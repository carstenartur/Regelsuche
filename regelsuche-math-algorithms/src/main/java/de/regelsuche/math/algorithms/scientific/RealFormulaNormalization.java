package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.DoublePredicate;

/** Local identities on the real domain. These are not identities of complex principal branches. */
public final class RealFormulaNormalization {
    private RealFormulaNormalization() {}

    /**
     * Return at most one projection in preorder, without consulting an expected formula.
     * The caller must intend real arithmetic on the common finite domain. The original
     * numerical predictor remains available. Finite samples cannot certify unseen inputs
     * or identical floating-point rounding under a different order of operations.
     */
    public static Optional<ScientificFormula> propose(ScientificFormula original, double[][] x,
                                                       double[] y, EquationSearchDeadline deadline) {
        if (deadline.stopRequested() || x.length < 10 || x.length != y.length
                || x[0] == null || x[0].length < 1 || x[0].length > MAX_INPUTS
                || original.portableTree().isEmpty() || original.depth() > 48
                || original.boundedOperationCount() > 300) return Optional.empty();
        int columns = x[0].length;
        for (var row : x) {
            if (deadline.stopRequested() || row == null || row.length != columns) return Optional.empty();
        }
        var nodes = FormulaTreeOps.subtrees(original.tree());
        for (int i = 0; i < nodes.size(); i++) {
            if (deadline.stopRequested()) break;
            if (!(nodes.get(i) instanceof FunctionExpr f) || isLiteral(f)) continue;
            Rewrite edit = switch (operation(f)) {
                case SQRT -> radical(f.argument(), columns, nodes);
                case LOG -> oddPower(f.argument(), columns);
                default -> null;
            };
            if (edit == null) continue;
            if (!edit.consistent(f, x, deadline)) return Optional.empty();
            var root = FormulaTreeOps.replace(original.tree(), i, edit.replacement().tree());
            var candidate = fromPortableTree(root, columns);
            return RecoveryDiagnostics.validate(original, candidate, x, y, "real-normalization",
                    RecoveryDiagnostics.Check.DICTIONARY, () -> deadline.stopRequested() ? 1L : 0L, 1L)
                    .map(RecoveryDiagnostics.Proposal::alternative);
        }
        return Optional.empty();
    }

    private record Rewrite(ScientificFormula replacement, ScientificFormula argument,
                           DoublePredicate valid) {
        /** Guard the rewritten subtree even if the outer operations mask a domain error. */
        boolean consistent(Expr subtree, double[][] x, EquationSearchDeadline deadline) {
            var before = fromPortableTree(subtree, x[0].length);
            for (var row : x) {
                if (deadline.stopRequested() || !valid.test(argument.applyAsDouble(row))) return false;
                double a = before.applyAsDouble(row), b = replacement.applyAsDouble(row);
                if (!Double.isFinite(a) || !Double.isFinite(b)
                        || Math.abs(a - b) > 128 * Math.ulp(Math.max(Math.abs(a), Math.abs(b)))) return false;
            }
            return true;
        }
    }

    private static Rewrite radical(Expr argument, int columns, List<Expr> nodes) {
        if (!is(argument, DIVIDE)) return null;
        var fraction = (FunctionExpr) argument;
        // Keep shared divisions available to the rest of the model.
        if (Collections.frequency(nodes, argument) > 1) return null;
        Expr denominator = fraction.arguments().get(1);
        boolean reciprocal = fraction.argument().equals(literalTree(1));
        if (is(denominator, EXP)) {
            // sqrt(u / exp(v)) = sqrt(u) * exp(-v/2), since exp(v) is positive.
            var v = fromPortableTree(((FunctionExpr) denominator).argument(), columns);
            var factor = v.divide(literal(-2)).exp();
            var result = reciprocal ? factor : fromPortableTree(fraction.argument(), columns).sqrt().multiply(factor);
            return new Rewrite(result, v.exp(), z -> z > 0 && Double.isFinite(z));
        }
        if (!reciprocal) return null;
        var z = fromPortableTree(denominator, columns);
        return new Rewrite(literal(1).divide(z.sqrt()), z,
                d -> d > 0 && Double.isFinite(d) && Double.isFinite(1 / d));
    }

    /** log(z * ... * z) and n * log(z) both require z > 0 only for odd n. */
    private static Rewrite oddPower(Expr argument, int columns) {
        if (!is(argument, MULTIPLY)) return null;
        Expr base = argument;
        while (is(base, MULTIPLY)) base = ((FunctionExpr) base).argument();
        int n = multiplicity(argument, base);
        if (n < 3 || n % 2 == 0) return null;
        var z = fromPortableTree(base, columns);
        return new Rewrite(literal(n).multiply(z.log()), z, d -> d > 0 && Double.isFinite(d));
    }

    private static int multiplicity(Expr node, Expr base) {
        if (node.equals(base)) return 1;
        if (!is(node, MULTIPLY)) return 0;
        var product = (FunctionExpr) node;
        int a = multiplicity(product.argument(), base);
        int b = multiplicity(product.arguments().get(1), base);
        return a == 0 || b == 0 ? 0 : a + b;
    }

    private static boolean is(Expr node, Op op) {
        return node instanceof FunctionExpr f && !isLiteral(f) && operation(f) == op;
    }
}
