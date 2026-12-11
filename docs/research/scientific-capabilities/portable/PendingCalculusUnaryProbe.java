package de.regelsuche.math.algorithms.scientific;

import java.util.List;

/** Standalone compatibility check against the separately published, unmerged calculus sources. */
public final class PendingCalculusUnaryProbe {
    private PendingCalculusUnaryProbe() {}

    public static void main(String[] args) {
        for (var formula : List.of(ScientificFormula.input(0).atan(), ScientificFormula.input(0).sign())) {
            for (int order : new int[]{1, 2}) {
                var result = ScientificAntiderivatives.integrate(formula, order);
                if (result.status() != ScientificAntiderivatives.Status.UNSUPPORTED || result.primitive().isPresent()) {
                    throw new AssertionError("Expected an explicit unsupported rule for " + formula.expression());
                }
                System.out.println(formula.expression() + " order " + order + ": " + result.status());
            }
            if (ScalarIntegralDomain.accepts(formula, -2, 2, () -> {})) {
                throw new AssertionError("Pending scalar-domain checker must conservatively reject an unknown unary");
            }
            System.out.println(formula.expression() + " scalar domain: rejected conservatively");
        }
        for (var formula : List.of(ScientificFormula.literal(.75).atan(), ScientificFormula.literal(-1).sign())) {
            var result = ScientificAntiderivatives.integrate(formula, 1);
            if (result.status() != ScientificAntiderivatives.Status.SUPPORTED || result.primitive().isEmpty()) {
                throw new AssertionError("Finite constant unaries should fold before integration");
            }
            System.out.println(formula.expression() + " constant fold: " + result.status());
        }
    }
}
