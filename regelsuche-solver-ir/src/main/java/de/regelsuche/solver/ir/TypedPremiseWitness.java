package de.regelsuche.solver.ir;

import de.regelsuche.assumption.*;
import java.util.List;
import java.util.Objects;

/**
 * Bounded typed premise/complement witnesses shared by native discovery and
 * retained occurrence review. This is not a general implication prover:
 * unsupported predicates and absent witnesses remain UNKNOWN.
 */
public record TypedPremiseWitness(boolean complement) implements AssumptionEvaluator {
    private static final AssumptionEvaluatorPortfolio PORTFOLIO = new AssumptionEvaluatorPortfolio(
        List.of(new TypedPremiseWitness(false), new TypedPremiseWitness(true)));

    /** Checks the exact supplied premises without promoting derived obligations to premises. */
    public static AssumptionEvaluation evaluateAgainstPremises(Assumption requirement, List<String> premises) {
        var context = premises.stream().distinct().sorted()
            .map(s -> Assumption.customPredicate(s, List.of())).toList();
        return PORTFOLIO.evaluate(requirement, context);
    }

    public String id() { return complement ? "typed-complement-premise" : "typed-identical-premise"; }
    public String revision() { return "1"; }

    public AssumptionEvaluationEvidence evaluate(Assumption requirement, List<Assumption> context) {
        var parser = new StructuredAssumptionParser();
        SolverIr.Predicate expected;
        try { expected = parser.parse(List.of(requirement.expression())).getFirst(); }
        catch (IllegalArgumentException unsupported) {
            return result(AssumptionTruthValue.UNKNOWN, "Requirement outside the typed predicate fragment", "");
        }
        for (Assumption item : context) {
            SolverIr.Predicate given;
            try { given = parser.parse(List.of(item.expression())).getFirst(); }
            catch (IllegalArgumentException unsupported) { continue; }
            if (expected.left().equals(given.left()) && Objects.equals(expected.right(), given.right())
                    && given.relation() == (complement ? opposite(expected.relation()) : expected.relation())) {
                return result(complement ? AssumptionTruthValue.FALSE : AssumptionTruthValue.TRUE, item.expression(),
                    SolverIr.sha256(item.expression()));
            }
        }
        return result(AssumptionTruthValue.UNKNOWN, "No matching typed premise in this context", "");
    }

    private AssumptionEvaluationEvidence result(AssumptionTruthValue value, String detail, String source) {
        return AssumptionEvaluationEvidence.evaluated(id(), revision(), value, detail, source);
    }

    private SolverIr.Relation opposite(SolverIr.Relation relation) {
        return switch (relation) {
            case EQUALS -> SolverIr.Relation.NOT_EQUALS;
            case NOT_EQUALS -> SolverIr.Relation.EQUALS;
            case LESS_THAN -> SolverIr.Relation.GREATER_OR_EQUAL;
            case LESS_OR_EQUAL -> SolverIr.Relation.GREATER_THAN;
            case GREATER_THAN -> SolverIr.Relation.LESS_OR_EQUAL;
            case GREATER_OR_EQUAL -> SolverIr.Relation.LESS_THAN;
            case IS_INTEGER, HOLDS -> null;
        };
    }
}
