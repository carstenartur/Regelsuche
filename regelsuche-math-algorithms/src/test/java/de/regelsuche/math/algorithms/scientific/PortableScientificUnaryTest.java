package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class PortableScientificUnaryTest {
    private static final double[] VALUES = {0.0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
        Double.MIN_NORMAL, -Double.MIN_NORMAL, .1, -.1, 1, -1, 1e100, -1e100,
        Double.MAX_VALUE, -Double.MAX_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};

    @Test void preservesMathSemanticsInDirectArchiveAndPreparedExecution() {
        assertExecutions(input(0).atan(), Math::atan);
        assertExecutions(input(0).sign(), Math::signum);
    }

    @Test void preservesSignedZeroAndConstantFoldingInsideCompositions() {
        var formula = input(0).sign().multiply(literal(-0.0).atan()).add(input(0).atan());
        assertExecutions(formula, x -> Math.signum(x) * Math.atan(-0.0) + Math.atan(x));
        assertEquals("atan(x0)", input(0).atan().expression());
        assertEquals("sign(x0)", input(0).sign().expression());
    }

    @Test void validatesUnaryArityInPortableArchives() {
        for (String op : List.of("atan", "sign")) {
            var malformed = new FunctionExpr(op, List.of(new VariableExpr("x0"), new VariableExpr("x0")));
            assertThrows(IllegalArgumentException.class, () -> ScientificFormula.fromPortableTree(malformed, 1));
        }
    }

    @Test void enclosesAtanAndSignAcrossZerosAndExtremeFiniteInputs() {
        assertTrue(covers(input(0).atan(), -Double.MAX_VALUE, Double.MAX_VALUE, -2, 2));
        assertFalse(covers(input(0).atan(), -Double.MAX_VALUE, Double.MAX_VALUE, -1, 1));
        assertTrue(covers(input(0).atan(), 1, 2, .7, 1.2));
        assertFalse(covers(input(0).atan(), 1, 2, .9, 1.2));
        assertTrue(covers(input(0).sign(), -Double.MAX_VALUE, Double.MAX_VALUE, -1, 1));
        assertTrue(covers(input(0).sign(), -0.0, 0.0, 0, 0));
        assertTrue(covers(input(0).sign(), Double.MIN_VALUE, Double.MAX_VALUE, 1, 1));
        assertTrue(covers(input(0).sign(), -Double.MAX_VALUE, -Double.MIN_VALUE, -1, -1));
        assertFalse(covers(input(0).sign(), -Double.MIN_VALUE, Double.MIN_VALUE, 0, 1));
    }

    @Test void finiteOuterUnariesDoNotHideUndefinedIntermediatesOrPoles() {
        assertFalse(covers(literal(1).divide(input(0).sign()), -1, 1, -2, 2));
        assertTrue(covers(literal(1).divide(input(0).sign()), -2, -1, -1, -1));
        for (var formula : List.of(literal(1).divide(input(0)).atan(), literal(1).divide(input(0)).sign(),
                input(0).multiply(input(0)).atan(), input(0).multiply(input(0)).sign())) {
            assertFalse(FormulaDomain.finiteOn(formula, new double[]{0}, new double[]{Double.MAX_VALUE}));
        }
        assertFalse(FormulaDomain.finiteOn(input(0).log().atan(), new double[]{-1}, new double[]{1}));
        assertFalse(FormulaDomain.finiteOn(input(0).sqrt().sign(), new double[]{-1}, new double[]{1}));
    }

    @Test void stableRewritesCannotConvertAnUndefinedInputToAFiniteUnaryValue() {
        var logarithm = input(0).exp().multiply(input(1)).log();
        for (var formula : List.of(logarithm.atan(), logarithm.sign())) {
            var model = new EquationModel("unary", formula.expression(), formula.boundedOperationCount() + 1, 0, formula);
            assertTrue(Double.isNaN(model.predict(new double[]{800, 0})));
            assertNull(StableFormulaCandidates.variant(model));
            assertTrue(StableFormulaCandidates.fit(List.of(model), new double[][]{{0, 1}}, new double[]{0}).isEmpty());
        }
    }

    @Test void commonFitterCanReusePortableUnariesWithoutChangingTheirMeanings() {
        double[][] x = {{-3}, {-2}, {-1}, {-.5}, {0}, {.5}, {1}, {2}, {3}};
        for (var proposal : List.of(input(0).atan(), input(0).sign())) {
            var y = new double[x.length];
            for (int i = 0; i < y.length; i++) y[i] = 2.5 - 1.3 * proposal.applyAsDouble(x[i]);
            var fit = ScientificFormulaFit.fit(proposal, x, y, EquationCandidateBudget.standard());
            var model = fit.model().orElseThrow();
            assertEquals(2, fit.parameterCount());
            assertTrue(fit.fittingNmse() < 1e-25);
            assertTrue(model.archiveFormula().orElseThrow().portableTree().isPresent());
            for (double v : new double[]{-8, -.01, 0, .01, 8}) {
                assertEquals(2.5 - 1.3 * proposal.applyAsDouble(new double[]{v}), model.predict(new double[]{v}), 1e-13);
            }
        }
    }

    private static boolean covers(ScientificFormula formula, double low, double high, double min, double max) {
        return FormulaDomain.finiteOn(formula, new double[]{low}, new double[]{high}, min, max);
    }

    private static void assertExecutions(ScientificFormula formula, DoubleUnaryOperator reference) {
        var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 1);
        var plan = ScientificEvaluationPlan.prepare(formula).orElseThrow();
        var reused = plan.newEvaluator();
        for (double x : VALUES) {
            long expected = Double.doubleToLongBits(reference.applyAsDouble(x));
            double[] row = {x};
            assertEquals(expected, Double.doubleToLongBits(formula.applyAsDouble(row)), "direct " + x);
            assertEquals(expected, Double.doubleToLongBits(restored.applyAsDouble(row)), "archive " + x);
            assertEquals(expected, Double.doubleToLongBits(plan.applyAsDouble(row)), "prepared " + x);
            assertEquals(expected, Double.doubleToLongBits(reused.applyAsDouble(row)), "reused " + x);
        }
    }
}
