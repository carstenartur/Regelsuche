package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static de.regelsuche.math.algorithms.scientific.StableFormulaCandidates.fit;
import static de.regelsuche.math.algorithms.scientific.StableFormulaCandidates.variant;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class StableFormulaCandidatesTest {
    private static final ScientificFormula X = input(0);
    private static final ScientificFormula Y = input(1);

    private static EquationModel model(ScientificFormula formula) {
        return new EquationModel("anonymous", formula.expression(), formula.boundedOperationCount() + 1, 2, formula);
    }

    @Test void repairsExponentialProductOverflowAndUnderflowWhileRetainingTheOriginalModel() {
        var raw = model(Y.exp().multiply(X.sin()).log().divide(Y));
        double[][] rows = {{.5, 5}, {1, 10}, {1.5, 20}, {2, 30}, {.5, -5}, {1, -10}, {1.5, -20}, {2, -30}};
        double[] target = new double[rows.length];
        for (int i = 0; i < rows.length; i++) target[i] = (rows[i][1] + Math.log(Math.sin(rows[i][0]))) / rows[i][1];
        var originals = List.of(raw);
        var additions = fit(originals, rows, target);
        assertEquals(1, additions.size());
        assertSame(raw, originals.getFirst());
        var stable = additions.getFirst();
        assertEquals("stable_anonymous", stable.family());
        assertEquals(raw.fittedParameterCount(), stable.fittedParameterCount());
        assertEquals(stable.formula().orElseThrow().boundedOperationCount() + 1, stable.complexity());
        for (double v : new double[]{800, -800, 1000, -1000}) {
            double[] row = {1, v};
            assertFalse(Double.isFinite(raw.predict(row)));
            assertEquals((v + Math.log(Math.sin(1))) / v, stable.predict(row), 2e-15);
        }
        assertFalse(FormulaDomain.finiteOn(raw.formula().orElseThrow(), new double[]{.5, 750}, new double[]{1.5, 900}));
        assertTrue(FormulaDomain.finiteOn(stable.formula().orElseThrow(), new double[]{.5, 750}, new double[]{1.5, 900}));
    }

    @Test void preservesTheLogarithmDomainAndTheOuterPole() {
        var raw = model(Y.exp().multiply(X.sin()).log().divide(Y));
        var stable = variant(raw);
        for (double[] row : new double[][]{{-1, 2}, {0, 2}, {1, +0.0}, {1, -0.0}, {0, 0}}) {
            assertFalse(Double.isFinite(raw.predict(row)));
            assertFalse(Double.isFinite(stable.predict(row)));
        }
        assertNull(variant(model(X.divide(X))));
        assertNull(variant(model(X.divide(X).subtract(X.divide(X)))));
        assertNull(variant(model(X.log().exp())));
        assertNull(variant(model(X.exp().add(Y).log())));
    }

    @Test void handlesThePositiveExponentialOnEitherSideOfProductsAndQuotients() {
        var sources = List.of(X.exp().multiply(Y).log(), Y.multiply(X.exp()).log(),
                X.exp().divide(Y).log(), Y.divide(X.exp()).log(),
                X.exp().multiply(Y.exp()).log(), X.exp().divide(Y.exp()).log());
        double[][] rows = {{3, 2}, {-3, 2}, {800, 2}, {-800, 2}};
        for (double[] row : rows) {
            double[] expected = {row[0] + Math.log(row[1]), Math.log(row[1]) + row[0],
                    row[0] - Math.log(row[1]), Math.log(row[1]) - row[0],
                    row[0] + row[1], row[0] - row[1]};
            for (int i = 0; i < sources.size(); i++) {
                assertEquals(expected[i], variant(model(sources.get(i))).predict(row), 1e-12);
            }
        }
        for (var source : sources.subList(0, 4)) {
            assertFalse(Double.isFinite(variant(model(source)).predict(new double[]{800, -2})));
            assertFalse(Double.isFinite(variant(model(source)).predict(new double[]{-800, 0})));
        }
        // An arbitrary product can be positive because both factors are negative. Do not split its logarithm.
        var negativeFactors = model(X.multiply(Y).log());
        assertEquals(Math.log(6), negativeFactors.predict(new double[]{-2, -3}));
        assertNull(variant(negativeFactors));
    }

    @Test void keepsAbsoluteDenominatorsAndZeroSingularitiesInRootQuotients() {
        var raw = model(X.log().divide(Y.multiply(Y)).sqrt());
        var stable = variant(raw);
        for (double denominator : new double[]{-2, 2}) {
            double[] row = {Math.E, denominator};
            assertEquals(.5, stable.predict(row), 1e-15);
            assertEquals(raw.predict(row), stable.predict(row), 1e-15);
        }
        assertEquals(1e-200, stable.predict(new double[]{Math.E, 1e200}), 1e-215);
        assertEquals(0, raw.predict(new double[]{Math.E, 1e200}));
        assertEquals(1e200, stable.predict(new double[]{Math.E, -1e-200}), 1e185);
        assertFalse(Double.isFinite(raw.predict(new double[]{Math.E, -1e-200})));
        for (double[] row : new double[][]{{.5, 2}, {0, 2}, {1, 0}, {Math.E, -0.0}}) {
            assertFalse(Double.isFinite(stable.predict(row)));
        }
        var signed = model(X.log().sqrt().divide(Y));
        assertNull(variant(signed));
        assertEquals(-.5, signed.predict(new double[]{Math.E, -2}), 1e-15);
        assertEquals(.5, stable.predict(new double[]{Math.E, -2}), 1e-15);
    }

    @Test void replacesSquaresByAbsoluteValuesWithoutRemovingAnUnderlyingPole() {
        for (var square : List.of(X.multiply(X), X.pow(literal(2)))) {
            var stable = variant(model(square.sqrt()));
            for (double x : new double[]{-3, 3, -1e200, 1e200, -1e-200, 1e-200, -0.0, +0.0}) {
                assertEquals(Double.doubleToLongBits(Math.abs(x)), Double.doubleToLongBits(stable.predict(new double[]{x})));
            }
        }
        var inverse = literal(1).divide(X);
        assertFalse(Double.isFinite(variant(model(inverse.multiply(inverse).sqrt())).predict(new double[]{0})));
        // Moving a root through an arbitrary product can change the domain when its other factor is zero.
        assertNull(variant(model(X.multiply(X).multiply(Y).sqrt())));
        assertNull(variant(model(X.pow(literal(Math.nextUp(2.0))).sqrt())));
    }

    @Test void preservesExponentsOpaqueEvaluatorsAndSignalModels() {
        var exponent = Y.exp().log();
        var power = X.pow(exponent);
        assertNull(variant(model(power)));
        // A general power elsewhere can hide an undefined argument (for example with exponent zero).
        assertNull(variant(model(X.exp().log().add(power))));
        var positivePower = X.pow(literal(2));
        var mixed = variant(model(X.exp().log().add(positivePower)));
        var expected = X.add(literal(+0.0)).add(positivePower);
        assertEquals(expected.tree(), mixed.formula().orElseThrow().tree());
        var opaque = X.exp().log().withDirectEvaluator(row -> 42, 0);
        assertNull(variant(model(opaque)));
        var formula = X.exp().log();
        assertNull(variant(new EquationModel("signal", formula.expression(), 3, 2, formula,
                new SignalComponent.Power(0, 1, 2, 1))));
        assertNull(variant(new EquationModel("opaque", formula.expression(), 3, 2, formula::applyAsDouble)));
    }

    @Test void rejectsAChangeThatIntroducesACancellationResidualAtAnObservedZero() {
        double x = 1e-10;
        var raw = model(X.exp().multiply(literal(Math.exp(-x))).log());
        var proposed = variant(raw);
        assertEquals(0, raw.predict(new double[]{x}));
        assertTrue(Math.abs(proposed.predict(new double[]{x})) > 1e-18);
        assertTrue(fit(List.of(raw), new double[][]{{x}}, new double[]{0}).isEmpty());
    }

    @Test void checksEveryFitRowAndOnlyRecoversAnOverflowWhenTheMeasuredResponseAgrees() {
        var raw = model(X.exp().log());
        assertEquals(1, fit(List.of(raw), new double[][]{{800}, {-800}}, new double[]{800, -800}).size());
        assertTrue(fit(List.of(raw), new double[][]{{800}, {-800}}, new double[]{800, -700}).isEmpty());
        var product = model(X.exp().multiply(Y).log());
        assertTrue(fit(List.of(product), new double[][]{{2, 1}, {2, -1}}, new double[]{2, 2}).isEmpty());
        assertTrue(fit(List.of(raw), new double[][]{{2}}, new double[]{Double.NaN}).isEmpty());
        assertTrue(fit(List.of(raw), new double[][]{{Double.POSITIVE_INFINITY}}, new double[]{2}).isEmpty());
        assertTrue(fit(List.of(raw), new double[0][], new double[0]).isEmpty());
    }

    @Test void deduplicatesPortableProposalsAndRetainsLiteralBitsInRoundTripsAndPreparedPlans() {
        var raw = model(X.exp().log());
        var stable = variant(raw);
        assertNotNull(stable);
        assertEquals(1, fit(List.of(raw, raw), new double[][]{{2}}, new double[]{2}).size());
        assertTrue(fit(List.of(raw, stable), new double[][]{{2}}, new double[]{2}).isEmpty());
        assertNull(variant(stable));
        var formula = stable.formula().orElseThrow();
        var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 1);
        var prepared = ScientificEvaluationPlan.prepare(formula).orElseThrow();
        for (double x : new double[]{-0.0, +0.0, Double.MIN_VALUE, -Double.MIN_VALUE, -800, 800,
                Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            double[] row = {x};
            long bits = Double.doubleToLongBits(stable.predict(row));
            assertEquals(bits, Double.doubleToLongBits(restored.applyAsDouble(row)));
            assertEquals(bits, Double.doubleToLongBits(prepared.applyAsDouble(row)));
        }
        assertEquals(Double.doubleToRawLongBits(+0.0), Double.doubleToRawLongBits(stable.predict(new double[]{-0.0})));
    }

    @Test void rejectsParentsThatCouldTurnARewrittenLogarithmPoleIntoAFiniteValue() {
        var quotient = model(X.exp().divide(Y).log().tanh());
        var product = model(X.exp().multiply(Y).log().tanh());
        var exponential = model(X.exp().multiply(Y).log().exp());
        assertTrue(Double.isNaN(quotient.predict(new double[]{0, -0.0})));
        assertTrue(Double.isNaN(product.predict(new double[]{800, +0.0})));
        assertTrue(Double.isNaN(exponential.predict(new double[]{800, +0.0})));
        assertAll(
                () -> assertTrue(fit(List.of(quotient), new double[][]{{0, 1}}, new double[]{0}).isEmpty()),
                () -> assertTrue(fit(List.of(product), new double[][]{{0, 1}}, new double[]{0}).isEmpty()),
                () -> assertTrue(fit(List.of(exponential), new double[][]{{0, 1}}, new double[]{1}).isEmpty()));
    }

    @Test void alsoRejectsAnUnmodifiedDenominatorThatCanHideItsOwnPole() {
        var raw = model(X.exp().log().divide(literal(1).divide(Y)));
        assertTrue(Double.isNaN(raw.predict(new double[]{800, 0})));
        // Merely forbidding rewrites inside the denominator is insufficient: after repairing the
        // unrelated numerator, a division by an infinite 1/y would return a finite zero at y=0.
        assertTrue(fit(List.of(raw), new double[][]{{0, 1}}, new double[]{0}).isEmpty());
        var logDenominator = model(literal(1).divide(X.exp().multiply(Y).log()));
        assertTrue(fit(List.of(logDenominator), new double[][]{{1, 1}}, new double[]{1}).isEmpty());
    }

    @Test void preservesTheExactPortableDepthBoundaryForSourcesAndOutputs() {
        var factor = Y;
        for (int i = 0; i < 61; i++) factor = factor.abs();
        var below = model(X.exp().multiply(factor).log());
        var boundary = fit(List.of(below), new double[][]{{0, 1}}, new double[]{0}).getFirst();
        var boundaryFormula = boundary.formula().orElseThrow();
        assertEquals(64, boundaryFormula.depth());
        assertEquals(0, ScientificFormula.fromPortableTree(boundaryFormula.portableTree().orElseThrow(), 2)
                .applyAsDouble(new double[]{0, 1}));

        var sourceAtLimit = X.exp().multiply(factor.abs()).log();
        assertEquals(64, sourceAtLimit.depth());
        assertEquals(0, ScientificFormula.fromPortableTree(sourceAtLimit.portableTree().orElseThrow(), 2)
                .applyAsDouble(new double[]{0, 1}));
        assertTrue(fit(List.of(model(sourceAtLimit)), new double[][]{{0, 1}}, new double[]{0}).isEmpty());
    }

    @Test void countsLeavesAsWellAsOperationsAtThePortableNodeBoundary() {
        var logarithm = X.exp().multiply(Y).log();
        var below = model(balancedSum(508).abs().abs().add(logarithm));
        var boundary = fit(List.of(below), new double[][]{{0, 1}}, new double[]{0}).getFirst();
        var boundaryTree = boundary.formula().orElseThrow().portableTree().orElseThrow();
        assertEquals(1024, nodes(boundaryTree));
        assertEquals(0, ScientificFormula.fromPortableTree(boundaryTree, 2).applyAsDouble(new double[]{0, 1}));

        var sourceAtLimit = balancedSum(509).abs().add(logarithm);
        assertEquals(1024, nodes(sourceAtLimit.portableTree().orElseThrow()));
        assertEquals(0, ScientificFormula.fromPortableTree(sourceAtLimit.portableTree().orElseThrow(), 2)
                .applyAsDouble(new double[]{0, 1}));
        assertTrue(fit(List.of(model(sourceAtLimit)), new double[][]{{0, 1}}, new double[]{0}).isEmpty());
    }

    @Test void skipsExcessivelyDeepSourcesBeforeHashingTheirTrees() {
        var deep = X;
        for (int i = 0; i < 12_000; i++) deep = deep.abs();
        // Rendering the deliberately excessive tree would itself recurse, so supply a fixed display.
        var oversized = new EquationModel("oversized", "oversized", deep.boundedOperationCount() + 1, 0, deep);
        var eligible = model(X.exp().log());
        var accepted = fit(List.of(oversized, eligible), new double[][]{{2}}, new double[]{2});
        assertEquals(1, accepted.size());
        assertEquals(2, accepted.getFirst().predict(new double[]{2}));
    }

    @Test void boundsTheRoundingAllowanceRelativeToASubnormalResponse() {
        var raw = model(X.exp().log());
        double x = 64 * Double.MIN_VALUE;
        assertEquals(0, raw.predict(new double[]{x}));
        assertEquals(x, variant(raw).predict(new double[]{x}));
        assertTrue(fit(List.of(raw), new double[][]{{x}}, new double[]{Double.MIN_VALUE}).isEmpty());
        assertEquals(1, fit(List.of(raw), new double[][]{{x}}, new double[]{x}).size());
    }

    @Test void keepsFiniteReassociationFromChangingTheSignOfATinyRootArgument() {
        double c = .75 * Math.ulp(1.0);
        double z = .875 * Math.ulp(1.0);
        var exactRadicand = new java.math.BigDecimal(c).subtract(new java.math.BigDecimal(z));
        assertTrue(exactRadicand.signum() < 0);
        assertEquals(-2.7755575615628914e-17, exactRadicand.doubleValue());
        assertTrue((1 + c) - 1 - z > 0);
        var raw = model(cancellationArgument(c).sqrt());
        assertTrue(Double.isNaN(raw.predict(new double[]{1, z})));
        assertTrue(fit(List.of(raw), new double[][]{{0, -1}}, new double[]{1}).isEmpty());
    }

    @Test void preservesANegativeRealRootArgumentAfterLargeCancellation() {
        double x = 9_007_199_254_740_994d;
        double z = 1.5;
        assertEquals(-.5, 1 - z);
        assertEquals(.5, (x + 1) - x - z);
        var raw = model(cancellationArgument(1).sqrt());
        assertEquals(Double.POSITIVE_INFINITY, raw.predict(new double[]{x, z}));
        assertTrue(fit(List.of(raw), new double[][]{{0, 0}}, new double[]{1}).isEmpty());
    }

    @Test void alsoFreezesGenericLogarithmArgumentsAndNonintegerPowerBases() {
        var argument = cancellationArgument(1);
        var logarithm = model(argument.log());
        var power = model(argument.pow(literal(.5)));
        double[] row = {9_007_199_254_740_994d, 1.5};
        assertEquals(Double.POSITIVE_INFINITY, logarithm.predict(row));
        assertEquals(Double.POSITIVE_INFINITY, power.predict(row));
        assertAll(
                () -> assertTrue(fit(List.of(logarithm), new double[][]{{0, 0}}, new double[]{0}).isEmpty()),
                () -> assertTrue(fit(List.of(power), new double[][]{{0, 0}}, new double[]{1}).isEmpty()));
    }

    @Test void keepsOrdinaryDenominatorsUnchangedBeforeRecursiveRewriting() {
        // Denominator rewriting requires a local proof about its zero condition. The local
        // sqrt(b/(a*a)) rule has that proof; an arbitrary enclosing quotient does not request it.
        var raw = model(literal(1).divide(X.multiply(X).sqrt()));
        assertNull(variant(raw));
        assertTrue(fit(List.of(raw), new double[][]{{2}}, new double[]{.5}).isEmpty());
    }

    @Test void stillRewritesIndependentBranchesAndBasesOfPositiveIntegerPowers() {
        var predicate = X.add(literal(1)).sqrt();
        var mixed = variant(model(predicate.add(Y.exp().log())));
        assertNotNull(mixed);
        assertEquals(predicate.add(Y.add(literal(+0.0))).tree(), mixed.formula().orElseThrow().tree());
        assertTrue(Double.isNaN(mixed.predict(new double[]{-2, 800})));
        var logarithm = X.log();
        var withLog = variant(model(logarithm.add(Y.exp().log())));
        assertNotNull(withLog);
        assertEquals(logarithm.add(Y.add(literal(+0.0))).tree(), withLog.formula().orElseThrow().tree());
        var integerPower = variant(model(cancellationArgument(1).pow(literal(2))));
        assertNotNull(integerPower);
        assertEquals(.25, integerPower.predict(new double[]{9_007_199_254_740_994d, 1.5}));
    }

    private static ScientificFormula cancellationArgument(double constant) {
        return X.exp().multiply(literal(constant).exp()).log().subtract(X).subtract(Y);
    }

    private static ScientificFormula balancedSum(int count) {
        return count == 1 ? X : balancedSum(count / 2).add(balancedSum(count - count / 2));
    }

    private static int nodes(de.regelsuche.ast.Expr tree) {
        return 1 + (tree instanceof de.regelsuche.ast.FunctionExpr function
                ? function.arguments().stream().mapToInt(StableFormulaCandidatesTest::nodes).sum() : 0);
    }
}
