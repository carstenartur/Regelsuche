package de.regelsuche.validation;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.assumption.AssumptionContext;
import de.regelsuche.assumption.AssumptionSignature;
import de.regelsuche.assumption.ExpressionDefinedness;
import de.regelsuche.ast.Expr;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/** Original predicates for testing assignments and comparable restrictions for equality. */
record RealExpressionDomain(Set<String> predicates, Set<String> restrictions) {
    static Optional<RealExpressionDomain> of(Expr expression, ExactScalarWitnessSearch arithmetic) {
        var context = new AssumptionContext();
        if (!ExpressionDefinedness.canElideWithoutDomainLoss(expression, context)) return Optional.empty();
        var predicates = new LinkedHashSet<String>();
        var restrictions = new LinkedHashSet<String>();
        for (Assumption assumption : context.snapshot()) {
            String predicate = AssumptionSignature.normalizeExpression(assumption.expression());
            String restriction = "predicate:" + predicate;
            if (assumption.kind() == Assumption.Kind.NON_ZERO) {
                var polynomial = arithmetic.polynomial(assumption.symbols().getFirst());
                if (polynomial.isPresent()) {
                    var factor = polynomial.orElseThrow();
                    if (factor.isZero()) return Optional.empty();
                    if (factor.isConstant()) continue;
                    // Multiplication by a nonzero rational preserves precisely the same excluded roots.
                    restriction = "nonzero:" + factor.scale(factor.leadingCoefficient().reciprocal()).canonicalMaterial();
                }
            }
            if (arithmetic.isGroundTruth(predicate)) continue;
            predicates.add(predicate);
            restrictions.add(restriction);
        }
        return Optional.of(new RealExpressionDomain(Set.copyOf(predicates), Set.copyOf(restrictions)));
    }
}
