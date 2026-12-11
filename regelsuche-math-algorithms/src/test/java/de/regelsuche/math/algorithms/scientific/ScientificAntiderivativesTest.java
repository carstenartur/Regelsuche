package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScientificAntiderivativesTest {
    private static final ScientificFormula X = ScientificFormula.input(0);
    private static ScientificFormula c(double value) { return ScientificFormula.literal(value); }

    @Test void affineElementaryRulesRecoverFirstAndSecondDerivatives() {
        var u = c(1.7).multiply(X).add(c(2.4));
        for (var source : List.of(u.sin(), u.cos(), u.exp(), u.log(), u.sqrt(), u.abs(),
                u.pow(c(2.5)), u.pow(c(-1)), u.pow(c(-2)), c(1).divide(u), c(3))) {
            for (int order = 1; order <= 2; order++) {
                var result = ScientificAntiderivatives.integrate(source, order);
                assertEquals(ScientificAntiderivatives.Status.SUPPORTED, result.status(), source.expression());
                var primitive = result.primitive().orElseThrow().particular();
                for (double point : new double[]{-0.7, 0.1, 0.9}) {
                    assertEquals(value(source, point), numericalDerivative(primitive, point, order),
                            order == 1 ? 2e-6 : 8e-5, source.expression());
                }
                assertTrue(result.nodeVisits() > 0);
            }
        }
    }

    @Test void linearityAndCompleteIntegrationFreedomsSurvivePortability() {
        var source = c(2.5).multiply(X.sin()).subtract(c(3).multiply(X)).add(c(4));
        var primitive = ScientificAntiderivatives.integrate(source, 2).primitive().orElseThrow();
        assertEquals(2, primitive.freedoms().size());
        var zero = primitive.formula(0, 0);
        var shifted = primitive.formula(7, -2.25);
        var replay = ScientificFormula.fromPortableTree(shifted.portableTree().orElseThrow(), 1);
        for (double point : new double[]{-2, -0.5, 0, 1.3, 3}) {
            assertEquals(7 - 2.25 * point, value(shifted, point) - value(zero, point), 2e-14);
            assertEquals(value(shifted, point), value(replay, point), 0);
            assertEquals(value(source, point), numericalDerivative(shifted, point, 2), 8e-5);
        }
        assertThrows(IllegalArgumentException.class, () -> primitive.formula(1));
    }

    @Test void sourceDomainsAndReciprocalBranchesRemainExplicit() {
        var reciprocal = ScientificAntiderivatives.integrate(c(1).divide(X), 1).primitive().orElseThrow().particular();
        assertEquals(Math.log(4), value(reciprocal, 4), 0);
        assertEquals(Math.log(4), value(reciprocal, -4), 0);
        assertFalse(Double.isFinite(value(reciprocal, 0)));
        var logarithm = ScientificAntiderivatives.integrate(X.log(), 2).primitive().orElseThrow().particular();
        assertFalse(Double.isFinite(value(logarithm, -1)));
        assertFalse(Double.isFinite(value(logarithm, 0)));
        var fractionalPole = ScientificAntiderivatives.integrate(X.pow(c(-0.5)), 2).primitive().orElseThrow().particular();
        assertFalse(Double.isFinite(value(fractionalPole, 0)), "a positive primitive exponent must not erase the source pole");
        assertFalse(Double.isFinite(value(fractionalPole, -1)));
        var zeroTimesPole = ScientificAntiderivatives.integrate(c(0).multiply(c(1).divide(X)), 1).primitive().orElseThrow().particular();
        assertFalse(Double.isFinite(value(zeroTimesPole, 0)));
    }

    @Test void naturalLogPortableSemanticsAreNotCoreBaseTenLog() {
        var primitive = ScientificAntiderivatives.integrate(c(1).divide(X), 1).primitive().orElseThrow().particular();
        var replay = ScientificFormula.fromPortableTree(primitive.portableTree().orElseThrow(), 1);
        assertEquals(1, value(replay, Math.E), 1e-15);
        assertEquals(Math.log(10), value(replay, 10), 1e-15);
    }

    @Test void unsupportedAndBoundedCasesNeverPretendToBePrimitives() {
        assertEquals(ScientificAntiderivatives.Status.UNSUPPORTED, ScientificAntiderivatives.integrate(X.sin().exp(), 1).status());
        assertEquals(ScientificAntiderivatives.Status.UNSUPPORTED, ScientificAntiderivatives.integrate(X.multiply(X.sin()), 1).status());
        assertEquals(ScientificAntiderivatives.Status.INVALID_FORMULA, ScientificAntiderivatives.integrate(ScientificFormula.input(1), 1).status());
        assertEquals(ScientificAntiderivatives.Status.INVALID_FORMULA, ScientificAntiderivatives.integrate(c(Double.NaN), 1).status());
        assertEquals(ScientificAntiderivatives.Status.UNSUPPORTED, ScientificAntiderivatives.integrate(c(Double.MIN_VALUE), 2).status());
        var disabled = ScientificAntiderivatives.integrate(X, 1, new ScientificAntiderivatives.Limits(16, 32, 8, 0));
        assertEquals(ScientificAntiderivatives.Status.LIMIT_EXCEEDED, disabled.status());
        assertEquals(0, disabled.nodeVisits());
        var tooSmall = ScientificAntiderivatives.integrate(X, 1, new ScientificAntiderivatives.Limits(16, 1, 8, 200));
        assertEquals(ScientificAntiderivatives.Status.LIMIT_EXCEEDED, tooSmall.status());
        assertTrue(tooSmall.primitive().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> ScientificAntiderivatives.integrate(X, 3));
    }

    @Test void outputLimitCountsTheParticularAndFreedomsAddAnExplicitBound() {
        var result = ScientificAntiderivatives.integrate(X, 2, new ScientificAntiderivatives.Limits(1, 5, 8, 100));
        assertEquals(ScientificAntiderivatives.Status.SUPPORTED, result.status());
        var primitive = result.primitive().orElseThrow();
        assertEquals(5, FormulaTreeOps.nodes(primitive.particular().tree()));
        assertEquals(13, FormulaTreeOps.nodes(primitive.formula(3, -2).tree()));
    }

    @Test void ordinaryPrimitivesAvoidGuardParametersAndGuardedPolesReplayThroughCommonFit() {
        var x = new double[21][1];
        var quadratic = new double[x.length];
        var fractional = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = 0.3 + i / 10.0;
            quadratic[i] = 3 + x[i][0] * x[i][0];
            fractional[i] = 3 + 2 * Math.sqrt(x[i][0]);
        }
        var budget = new EquationCandidateBudget(4, 95, 16, 20, 12, 100_000, 4, 0, 7);
        var polynomial = ScientificAntiderivatives.integrate(X, 1).primitive().orElseThrow().particular();
        var simpleFit = ScientificFormulaFit.fit(polynomial, x, quadratic, budget);
        assertTrue(simpleFit.model().isPresent());
        assertEquals(2, simpleFit.parameterCount(), "no guard literals are introduced for an everywhere-defined polynomial");
        var guarded = ScientificAntiderivatives.integrate(X.pow(c(-0.5)), 1).primitive().orElseThrow().particular();
        var exactFit = ScientificFormulaFit.fit(guarded, x, fractional, budget);
        assertTrue(exactFit.model().isPresent());
        assertTrue(exactFit.fittingNmse() < 1e-24);
        assertFalse(Double.isFinite(exactFit.model().orElseThrow().predict(new double[]{0})),
                "the initially exact common fit retains the pole; arbitrary future refits are not differential certificates");
    }

    private static double value(ScientificFormula formula, double x) { return formula.applyAsDouble(new double[]{x}); }
    private static double numericalDerivative(ScientificFormula formula, double x, int order) {
        double h = order == 1 ? 1e-5 : 2e-4;
        if (order == 1) return (value(formula, x + h) - value(formula, x - h)) / (2 * h);
        return (value(formula, x + h) - 2 * value(formula, x) + value(formula, x - h)) / (h * h);
    }
}
