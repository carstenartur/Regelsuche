package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static de.regelsuche.math.algorithms.scientific.SymbolicCoefficientRecovery.compatible;
import static de.regelsuche.math.algorithms.scientific.SymbolicCoefficientRecovery.variant;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SymbolicCoefficientRecoveryTest {
    private static EquationModel model(ScientificFormula formula) {
        return new EquationModel("example", formula.expression(), formula.boundedOperationCount() + 1, 3, formula);
    }

    @Test
    void reconstructsIntegerRationalAndZeroWithoutMutatingTheRawModel() {
        var formula = literal(3.00000001).multiply(input(0))
                .add(literal(-0.3333333334).multiply(input(1))).add(literal(1e-12));
        var raw = model(formula);
        var recovered = variant(raw);
        assertEquals("(((3.0*x0)+(((-1.0)/3.0)*x1))+0.0)", recovered.expression());
        assertEquals(raw.fittedParameterCount(), recovered.fittedParameterCount());
        assertSame(formula, raw.formula().orElseThrow());
        assertEquals(2.0, recovered.predict(new double[]{1, 3}));
        assertFalse(raw.predict(new double[]{1, 3}) == 2);
    }

    @Test
    void freezesWholeExponentSubtreesAndPreservesUndefinedIntermediateValues() {
        var exponent = literal(2.00000001).add(literal(0.3333333334).multiply(input(1)));
        var raw = model(literal(3.00000001).multiply(input(0).pow(exponent)));
        var recovered = variant(raw);
        assertEquals(literal(3).multiply(input(0).pow(exponent)).expression(), recovered.expression());
        assertTrue(Double.isNaN(recovered.predict(new double[]{-1, 0})));
        var invalid = variant(model(literal(1e-12).multiply(input(0).log())));
        assertTrue(Double.isNaN(invalid.predict(new double[]{-1})));
    }

    @Test
    void doesNotErasePreciselyObservedSmallOrNearRationalCoefficients() {
        for (double coefficient : new double[]{1e-18, Double.MIN_VALUE, 2.00000001}) {
            var raw = model(literal(coefficient).multiply(input(0)));
            var recovered = variant(raw);
            assertFalse(compatible(raw, recovered, new double[][]{{1}, {2}},
                    new double[]{coefficient, 2 * coefficient}, new int[]{0, 1}));
        }
        var raw = model(literal(Math.nextUp(1.0)).subtract(input(0)));
        assertFalse(compatible(raw, variant(raw), new double[][]{{1}},
                new double[]{Math.ulp(1.0)}, new int[]{0}));
    }

    @Test
    void rejectsPolesAndNonfiniteReferencesAndHandlesLargeFiniteResiduals() {
        var raw = model(literal(1).divide(input(0).subtract(literal(2.00000001))));
        assertFalse(compatible(raw, variant(raw), new double[][]{{2}}, new double[]{1}, new int[]{0}));
        var finite = model(literal(Double.MAX_VALUE));
        assertTrue(compatible(finite, finite, new double[][]{{}}, new double[]{-Double.MAX_VALUE}, new int[]{0}));
        assertFalse(compatible(finite, finite, new double[][]{{}}, new double[]{Double.NaN}, new int[]{0}));
        assertFalse(compatible(finite, finite, new double[][]{{}}, new double[]{1}, new int[0]));
    }

    @Test
    void skipsUnfittedOpaqueSignalAndAlreadyDiscreteModels() {
        var formula = literal(3.00000001).multiply(input(0));
        assertNull(variant(new EquationModel("exact", formula.expression(), 2, 0, formula)));
        assertNull(variant(new EquationModel("unknown", formula.expression(), 2, formula)));
        assertNull(variant(new EquationModel("opaque", formula.expression(), 2, 1, formula::applyAsDouble)));
        assertNull(variant(new EquationModel("signal", formula.expression(), 2, 1, formula,
                new SignalComponent.Power(0, 1, 2, 1))));
        assertNull(variant(model(literal(-0.0))));
        assertNull(variant(model(literal(1.234567890123))));
        assertNull(variant(model(literal(1_000_001.000001))));
    }

    @Test
    void prefersOnlyTheQualifiedVariantOfTheExistingChoiceAndKeepsTheOriginal() {
        double[][] x = {{1}, {2}, {3}, {4}, {5}, {6}};
        double[] y = {3, 6, 9, 12, 15, 18};
        int[][] folds = {{0, 1}, {2, 3}, {4, 5}};
        var raw = model(literal(3.00000001).multiply(input(0)));
        var irrelevant = model(literal(4.00000001).multiply(input(0)));
        var ranked = ModelValidation.rank(List.of(raw, irrelevant), x, y, folds[1], folds[2]);
        var chosen = Optional.of(ranked.getFirst());
        var unrestricted = new IdentityHashMap<EquationModel, EquationModel>();
        var result = SymbolicCoefficientRecovery.apply(ranked, chosen, chosen, x, y, folds, unrestricted);
        assertTrue(result.ranked().containsAll(ranked));
        var revised = result.choice().orElseThrow().model();
        assertEquals(3.0, revised.predict(new double[]{1}));
        assertSame(raw, unrestricted.get(revised));
        assertEquals(result.choice(), result.relative());
        y[5] = raw.predict(x[5]);
        var rejected = SymbolicCoefficientRecovery.apply(ranked, chosen, chosen, x, y, folds,
                new IdentityHashMap<>());
        assertSame(raw, rejected.choice().orElseThrow().model());
        assertTrue(rejected.relative().isEmpty());
    }
}
