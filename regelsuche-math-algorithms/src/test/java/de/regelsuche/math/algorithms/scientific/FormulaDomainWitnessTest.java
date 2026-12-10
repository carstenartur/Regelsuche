package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FormulaDomainWitnessTest {
    @Test void findsNarrowUndefinedRegionsAndReplaysEveryWitness() {
        var offset = input(0).subtract(literal(.123456789));
        for (var formula : new ScientificFormula[] {
                offset.multiply(offset).subtract(literal(1e-20)).sqrt(),
                literal(1).divide(offset)}) {
            var witness = FormulaDomainWitness.find(formula, new double[] {0}, new double[] {1}).orElseThrow();
            assertTrue(witness[0] >= 0 && witness[0] <= 1);
            assertFalse(Double.isFinite(formula.applyAsDouble(witness)));
        }
    }

    @Test void unresolvedEnclosuresDoNotFabricateARejection() {
        var x = input(0);
        var offset = x.subtract(literal(.123456789));
        for (var formula : new ScientificFormula[] {
                offset.multiply(offset).sqrt(),
                offset.multiply(offset).add(literal(1e-20)).sqrt(),
                x.multiply(literal(1).subtract(x)).sqrt(),
                x.exp()}) {
            assertTrue(FormulaDomainWitness.find(formula, new double[] {0}, new double[] {1}).isEmpty());
        }
    }

    @Test void handlesExtremeFiniteRangesAndFixedAxesWithoutMutatingInputs() {
        var formula = input(1).log();
        double[] lower = {-Double.MAX_VALUE, -1};
        double[] upper = {Double.MAX_VALUE, -1};
        var witness = FormulaDomainWitness.find(formula, lower, upper).orElseThrow();
        assertTrue(java.util.Arrays.stream(witness).allMatch(Double::isFinite));
        assertFalse(Double.isFinite(formula.applyAsDouble(witness)));
        assertTrue(lower[0] == -Double.MAX_VALUE && upper[0] == Double.MAX_VALUE);
        assertTrue(FormulaDomainWitness.find(input(0), new double[] {Double.MIN_VALUE},
                new double[] {Math.nextUp(Double.MIN_VALUE)}).isEmpty());
        assertTrue(FormulaDomainWitness.find(literal(2), new double[0], new double[0]).isEmpty());
    }

    @Test void usesOnlyPortableFormulaEvaluators() {
        var custom = input(0).withDirectEvaluator(row -> Double.NaN, 1);
        assertTrue(FormulaDomainWitness.find(custom, new double[] {0}, new double[] {1}).isEmpty());
    }
}
