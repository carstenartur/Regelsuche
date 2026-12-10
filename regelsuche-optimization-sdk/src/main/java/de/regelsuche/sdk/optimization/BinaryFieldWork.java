package de.regelsuche.sdk.optimization;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.search.program.JointComputationPlan;
import java.util.ArrayDeque;

/** Charge expanded transport before structural equality/hash operations, including labels. */
final class BinaryFieldWork {
    private BinaryFieldWork() { }
    private record Visit(Expr expression, int depth) { }
    static void inspect(Expr expression, VerificationWork work, long comparisons) {
        var pending = new ArrayDeque<Visit>(); pending.push(new Visit(expression, 0));
        int visited = 0;
        while (!pending.isEmpty()) {
            var visit = pending.pop(); work.charge(comparisons);
            if (++visited > JointComputationPlan.MAX_NODES || visit.depth() > JointComputationPlan.MAX_DEPTH)
                throw new IllegalArgumentException("BINARY_FIELD_AST_BOUND");
            if (visit.expression() instanceof FunctionExpr function) {
                work.charge(comparisons * function.name().length());
                for (var child : function.arguments()) pending.push(new Visit(child, visit.depth() + 1));
            } else if (visit.expression() instanceof VariableExpr variable) {
                work.charge(comparisons * variable.name().length());
            } else if (visit.expression() instanceof NumberExpr number) {
                work.charge(comparisons * (1L + number.value().numerator().bitLength() / 64L
                    + number.value().denominator().bitLength() / 64L));
            } else throw new IllegalArgumentException("BINARY_FIELD_TYPED_AST_REQUIRED");
        }
    }
}
