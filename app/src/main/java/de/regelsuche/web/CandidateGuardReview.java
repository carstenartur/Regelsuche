package de.regelsuche.web;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import de.regelsuche.assumption.*;
import de.regelsuche.solver.ir.TypedPremiseWitness;
import java.util.List;
import java.util.stream.Stream;

/** Exact typed premise and complement witnesses. Conflicting decisive observations use the core portfolio's fail-closed aggregation. */
final class CandidateGuardReview {
    private static final JsonMapper JSON = new JsonMapper();
    private static final AssumptionEvaluatorPortfolio PORTFOLIO = new AssumptionEvaluatorPortfolio(
        List.of(new PremiseWitness(new TypedPremiseWitness(false)), new PremiseWitness(new TypedPremiseWitness(true))));

    static ObjectNode evaluate(Assumption required, List<String> historical, List<String> supplemental) {
        var premises = Stream.concat(historical.stream(), supplemental.stream()).distinct().sorted()
            .map(s -> Assumption.customPredicate(s, List.of())).toList();
        var checked = PORTFOLIO.evaluate(required, premises);
        var output = JSON.createObjectNode().put("requirement", required.expression()).put("result", checked.result().name())
            .put("conflicting", checked.conflicting()).put("evaluatorProfileHash", checked.evaluatorProfileHash());
        output.set("runPremises", JSON.valueToTree(historical));
        output.set("reviewPremises", JSON.valueToTree(supplemental));
        output.set("evidence", JSON.valueToTree(checked.evidence()));
        return output;
    }

    // The v1 review profile hashes the implementation class name. Keep this
    // adapter's historical identity while sharing the actual witness logic.
    private record PremiseWitness(TypedPremiseWitness witness) implements AssumptionEvaluator {
        public String id() { return witness.id(); }
        public String revision() { return witness.revision(); }
        public AssumptionEvaluationEvidence evaluate(Assumption requirement, List<Assumption> context) {
            return witness.evaluate(requirement, context);
        }
    }
}
