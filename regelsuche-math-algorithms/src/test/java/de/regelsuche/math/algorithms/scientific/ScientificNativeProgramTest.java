package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScientificNativeProgramTest {
    private static final double[] PROBES = {0.0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
        Double.MIN_NORMAL, -Double.MIN_NORMAL, 0.1, -0.1, 1, -1, 1e-200, -1e-200,
        1e200, -1e200, Double.MAX_VALUE, -Double.MAX_VALUE,
        Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};

    @Test void preservesCbrtLog1pAndSignedZeroThroughNativeTransportAndTrace() {
        var input = ScientificNativeProgram.input(0);
        for (double value : PROBES) {
            assertExecutions(input.abs().cbrt(), new double[] {value}, Math.cbrt(Math.abs(value)));
            assertExecutions(input.abs().log1p(), new double[] {value}, Math.log1p(Math.abs(value)));
            assertExecutions(input.negate(), new double[] {value}, -value);
            assertExecutions(input.requireFinite(), new double[] {value}, Double.isFinite(value) ? value : Double.NaN);
        }
        double tiny = Math.scalb(1.0, -54);
        assertEquals(0.0, Math.log(1 + tiny));
        assertEquals(tiny, input.log1p().applyAsDouble(new double[] {tiny}));
    }

    @Test void nativeFiniteGuardsRetainOuterUnderflowAndRejectInvalidInnerValues() {
        var inner = ScientificNativeProgram.input(0).requireFinite();
        var positive = inner.exp().requireFinite();
        var negative = inner.exp().negate().requireFinite();
        for (double value : new double[] {-1000, -745, -744, -0.0, 0, 709, 710,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN}) {
            double result = Double.isFinite(value) ? Math.exp(value) : Double.NaN;
            result = Double.isFinite(result) ? result : Double.NaN;
            assertExecutions(positive, new double[] {value}, result);
            assertExecutions(negative, new double[] {value}, -result);
        }
        assertBits(-0.0, negative.applyAsDouble(new double[] {-1000}));
        assertExecutions(ScientificNativeProgram.input(0).exp(), new double[] {Double.NEGATIVE_INFINITY}, 0.0);
        var quotient = ScientificNativeProgram.literal(-1).divide(ScientificNativeProgram.input(0));
        assertExecutions(quotient.requireFinite().exp(), new double[] {0}, Double.NaN);
        assertExecutions(quotient.exp(), new double[] {0}, 0.0);
    }

    @Test void expm1RetainsTinyArgumentsAndSignedZeroThroughNativeTransport() {
        var program = ScientificNativeProgram.input(0).expm1();
        for (double value : PROBES) assertExecutions(program, new double[] {value}, Math.expm1(value));
        double tiny = Math.scalb(1.0, -54);
        assertBits(0, Math.exp(tiny) - 1);
        assertBits(tiny, program.applyAsDouble(new double[] {tiny}));
        assertTrue(program.expressionExport().limitations().contains(ScientificExpressionExport.Limitation.EXPM1));
        assertTrue(program.expressionExport().orderedFormula().isEmpty());
        assertEquals("expm1", program.trace(new double[] {tiny}, 10).events().getLast().operation());
    }

    @Test void inputRemappingRetainsAllNativeOperationsGuardsAndBounds() {
        var x = ScientificNativeProgram.input(0);
        var y = ScientificNativeProgram.input(1);
        var denominator = ScientificNativeProgram.guardedDenominator(x.requireFinite(), y.abs(), true);
        var program = denominator.expm1().add(ScientificNativeProgram.signedLogProduct(-2,
                List.of(new ScientificNativeProgram.PowerFactor(y, .5, -1))));
        int[] mapping = {2, 0};
        var mapped = program.remapColumns(mapping);
        mapping[0] = 1;
        for (double a : PROBES) for (double b : PROBES) {
            double[] row = {b, 999, a};
            assertExecutions(mapped, row, program.applyAsDouble(new double[] {a, b}));
        }
        assertThrows(IllegalArgumentException.class, () -> program.remapColumns(0));
        assertThrows(IllegalArgumentException.class, () -> program.remapColumns());
        assertThrows(IllegalArgumentException.class, () -> program.remapColumns(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> program.remapColumns(64, 0));
    }

    @Test void signedLogProductsPreserveNativeDomainParityAndEvaluationOrder() {
        var x = ScientificNativeProgram.input(0);
        var y = ScientificNativeProgram.input(1);
        var product = ScientificNativeProgram.signedLogProduct(-2.5, List.of(
                new ScientificNativeProgram.PowerFactor(x, 1, 1),
                new ScientificNativeProgram.PowerFactor(y, 1.0 / 3, 1)));
        for (double a : PROBES) for (double b : new double[] {0, -0.0, -8, 8, 1e-200, 1e200, Double.POSITIVE_INFINITY}) {
            double expected = oldProduct(-2.5, new double[] {a, b}, new double[] {1, 1.0 / 3}, new int[] {1, 1});
            assertExecutions(product, new double[] {a, b}, expected);
        }
        var first = ScientificNativeProgram.signedLogProduct(-1, List.of(new ScientificNativeProgram.PowerFactor(x, 1, 1)));
        assertBits(-0.0, first.applyAsDouble(new double[] {-0.0}));
        var fractional = ScientificNativeProgram.signedLogProduct(1, List.of(new ScientificNativeProgram.PowerFactor(x, 0.5, -1)));
        assertExecutions(fractional, new double[] {-1}, Double.NaN);
        var inverseExp = ScientificNativeProgram.signedLogProduct(1,
                List.of(new ScientificNativeProgram.PowerFactor(x.exp(), -1, 1)));
        assertExecutions(inverseExp, new double[] {1000}, Double.NaN);
        var shortCircuit = ScientificNativeProgram.signedLogProduct(1, List.of(
                new ScientificNativeProgram.PowerFactor(x, -1, 1),
                new ScientificNativeProgram.PowerFactor(ScientificNativeProgram.input(1), 1, 1)));
        assertTrue(Double.isNaN(shortCircuit.applyAsDouble(new double[] {0})));
        assertTrue(shortCircuit.trace(new double[] {0}, 20).events().stream().anyMatch(ScientificNativeProgram.Event::rejected));
    }

    @Test void logProductsRetainFiniteCancellationAndTheirOwnUnderflowPolicy() {
        var x = ScientificNativeProgram.input(0);
        var y = ScientificNativeProgram.input(1);
        var ratio = ScientificNativeProgram.signedLogProduct(1, List.of(
                new ScientificNativeProgram.PowerFactor(x, 2, 0), new ScientificNativeProgram.PowerFactor(y, -2, 0)));
        assertExecutions(ratio, new double[] {1e200, 1e200}, 1);
        assertTrue(Double.isNaN((1e200 * 1e200) / (1e200 * 1e200)));
        var square = ScientificNativeProgram.signedLogProduct(-1,
                List.of(new ScientificNativeProgram.PowerFactor(x, 2, 0)));
        assertExecutions(square, new double[] {1e-300}, -0.0);
        assertExecutions(square, new double[] {1e300}, Double.NEGATIVE_INFINITY);
    }

    @Test void bothRationalCancellationGuardsKeepFiniteNearPolesAndNonfiniteNormRules() {
        var sum = ScientificNativeProgram.input(0);
        var norm = ScientificNativeProgram.input(1);
        double threshold = 32 * Math.ulp(1.0);
        for (boolean finite : new boolean[] {false, true}) {
            var denominator = ScientificNativeProgram.guardedDenominator(sum, norm, finite);
            for (double value : new double[] {-0.0, 0, Math.nextDown(threshold), threshold, Math.nextUp(threshold),
                    -threshold, -Math.nextUp(threshold), Double.POSITIVE_INFINITY, Double.NaN}) {
                for (double magnitude : new double[] {1, Double.POSITIVE_INFINITY, Double.NaN}) {
                    boolean rejected = finite && !Double.isFinite(value) || Math.abs(value) <= 32 * Math.ulp(magnitude);
                    assertExecutions(denominator, new double[] {value, magnitude}, rejected ? Double.NaN : value);
                }
            }
        }
        var linked = ScientificNativeProgram.guardedDenominator(sum, norm, false);
        assertExecutions(ScientificNativeProgram.literal(1).divide(linked), new double[] {Double.POSITIVE_INFINITY, Double.NaN}, 0);
        assertTrue(linked.trace(new double[] {threshold, 1}, 10).events().getLast().rejected());
    }

    @Test void tracesRetainInvalidIntermediatesWithoutMisclassifyingFiniteOutputs() {
        var overflowing = ScientificNativeProgram.input(0).exp();
        var finiteLimit = ScientificNativeProgram.literal(1).divide(overflowing);
        var trace = finiteLimit.trace(new double[] {1000}, 100);
        assertBits(0.0, trace.prediction());
        assertTrue(trace.events().stream().anyMatch(event -> event.operation().equals("exp") && Double.isInfinite(event.result())));
        assertFalse(trace.events().stream().anyMatch(ScientificNativeProgram.Event::rejected));
        var zeroCoefficient = ScientificNativeProgram.literal(0).multiply(ScientificNativeProgram.input(0).sqrt());
        assertExecutions(zeroCoefficient, new double[] {-1}, Double.NaN);
        assertThrows(UnsupportedOperationException.class, () -> trace.events().clear());
        assertThrows(UnsupportedOperationException.class, () -> trace.events().getLast().operandBits().clear());
        for (int limit : new int[] {0, 1, 2}) {
            var bounded = finiteLimit.trace(new double[] {1000}, limit);
            assertBits(trace.prediction(), bounded.prediction());
            assertEquals(trace.evaluatedEvents(), bounded.evaluatedEvents());
            assertEquals(limit, bounded.events().size());
            assertTrue(bounded.truncated());
        }
    }

    @Test void nativeMetadataDoesNotCreateAlgebraicSeedsOrTrustOpaqueFormulaTrees() {
        var program = ScientificNativeProgram.input(0).requireFinite().exp();
        var model = new EquationModel("native", "exp(x0)", 2, 1, program);
        assertTrue(model.formula().isEmpty());
        assertTrue(model.archiveFormula().isEmpty());
        assertSame(program, model.nativeProgram().orElseThrow());
        var wrapped = SimpleConstantSearch.withVariant(model, () -> null);
        assertSame(program, wrapped.nativeProgram().orElseThrow());
        assertTrue(wrapped.archiveFormula().isEmpty());
        var formula = ScientificFormula.input(0).exp();
        var regular = new EquationModel("formula", formula.expression(), 2, formula);
        assertTrue(regular.nativeProgram().isPresent());
        assertTrue(ScientificNativeProgram.fromFormula(formula.withDirectEvaluator(row -> 42, 0)).isEmpty());
        assertTrue(new EquationModel("opaque", "x0", 1, row -> 42).nativeProgram().isEmpty());
    }

    @Test void nativeDecoderEnforcesLanguageArityCanonicalLiteralsAndBounds() {
        Expr x = new VariableExpr("x0");
        for (var bad : List.of(new FunctionExpr("exp", x), new FunctionExpr("native_finite", List.of()),
                new FunctionExpr("native_exp", List.of(x, x)), new FunctionExpr("native_Exp", x),
                new FunctionExpr("binary64_00", List.of()), new FunctionExpr("native_factor_odd", List.of(x, x)),
                new VariableExpr("x01"), new VariableExpr("x1"))) {
            assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgram.fromTree(bad, 1));
        }
        Expr deep = x;
        for (int i = 0; i <= ScientificNativeProgram.MAX_DEPTH; i++) deep = new FunctionExpr("native_exp", deep);
        Expr excessiveDepth = deep;
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgram.fromTree(excessiveDepth, 1));
        Expr wide = x;
        for (int i = 0; i < 13; i++) wide = new FunctionExpr("native_add", List.of(wide, wide));
        Expr excessiveNodes = wide;
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgram.fromTree(excessiveNodes, 1));
        assertThrows(IllegalArgumentException.class, () -> new ScientificNativeProgram.PowerFactor(ScientificNativeProgram.input(0), 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new ScientificNativeProgram.PowerFactor(ScientificNativeProgram.input(0), 1, 2));
        assertThrows(IllegalArgumentException.class, () -> ScientificNativeProgram.input(0).trace(new double[] {1}, -1));
    }

    private static double oldProduct(double coefficient, double[] bases, double[] powers, int[] parity) {
        int sign = coefficient < 0 ? -1 : 1;
        double log = Math.log(Math.abs(coefficient));
        for (int i = 0; i < bases.length; i++) {
            double base = bases[i];
            if (!Double.isFinite(base) || base == 0 && powers[i] < 0 || base < 0 && parity[i] < 0) return Double.NaN;
            if (base < 0 && parity[i] == 1) sign = -sign;
            log += powers[i] * Math.log(Math.abs(base));
        }
        return sign * Math.exp(log);
    }

    private static void assertExecutions(ScientificNativeProgram program, double[] row, double expected) {
        assertBits(expected, program.applyAsDouble(row));
        var restored = ScientificNativeProgram.fromTree(program.tree(), row.length);
        assertEquals(program.tree(), restored.tree());
        assertBits(expected, restored.applyAsDouble(row));
        assertBits(expected, program.trace(row, 200).prediction());
        assertBits(expected, restored.trace(row, 0).prediction());
    }

    static void assertBits(double expected, double actual) {
        assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(actual), () -> expected + " != " + actual);
    }
}
