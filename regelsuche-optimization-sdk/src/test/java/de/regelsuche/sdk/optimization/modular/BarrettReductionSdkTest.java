package de.regelsuche.sdk.optimization.modular;

import static org.junit.jupiter.api.Assertions.*;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.modular.BarrettReduction;
import de.regelsuche.sdk.optimization.JavaExpressions;
import de.regelsuche.sdk.optimization.NumericKind;
import de.regelsuche.sdk.optimization.NumericOperation;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.search.program.ComputationBackend;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class BarrettReductionSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(100_000, 4096, 8, 10_000);
    private static final Map<String, ComputationBackend.Type> INPUTS = Map.of("x", NumericKind.BIG_INTEGER.type(), "y", NumericKind.BIG_INTEGER.type());

    @Test void sourceNormalizedSumsProductsAndInverseResultsHaveDerivedBounds() {
        for (int p : new int[] {43, 45, 59, 64}) {
            Expr a = mod(new VariableExpr("x"), p), b = mod(new VariableExpr("y"), p);
            for (Expr argument : List.of(a, op(NumericOperation.ADD, a, b), op(NumericOperation.MULTIPLY, a, b),
                    op(NumericOperation.ADD, op(NumericOperation.MULTIPLY, a, a), op(NumericOperation.MULTIPLY, b, b)),
                    op(NumericOperation.SUBTRACT, op(NumericOperation.ADD, op(NumericOperation.MULTIPLY, a, b), lit((long)p * p)),
                        op(NumericOperation.MULTIPLY, b, a)),
                    op(NumericOperation.MOD_INVERSE, new VariableExpr("x"), lit(p)))) {
                var result = BarrettReductionSdk.project(parameters(p), argument, INPUTS, BUDGET, () -> false);
                assertTrue(result.verified().isPresent(), result::toString);
                var range = result.verified().orElseThrow().request().input();
                assertTrue(range.minimum().signum() >= 0); assertTrue(range.maximum().compareTo(BigInteger.valueOf(2L * p * p)) < 0);
            }
        }
    }

    @Test void unknownNegativeOverlargeWrongKindAndUndefinedModuloBoundsAreRejected() {
        Expr a = mod(new VariableExpr("x"), 43), b = mod(new VariableExpr("y"), 43);
        for (Expr argument : List.of(new VariableExpr("x"), op(NumericOperation.MULTIPLY, new VariableExpr("x"), b),
                op(NumericOperation.SUBTRACT, a, b), lit(-1), lit(2L * 43 * 43),
                op(NumericOperation.MOD, a, lit(0)), op(NumericOperation.MOD, a, new VariableExpr("y")),
                op(NumericOperation.DIVIDE, a, lit(1)), JavaExpressions.literal(1))) {
            assertTrue(BarrettReductionSdk.project(parameters(43), argument, INPUTS, BUDGET, () -> false).verified().isEmpty());
        }
        assertTrue(BarrettReductionSdk.project(parameters(43), mod(new VariableExpr("missing"), 43), INPUTS, BUDGET, () -> false).verified().isEmpty());
        assertTrue(BarrettReductionSdk.project(parameters(43), a, Map.of("x", NumericKind.INT.type()), BUDGET, () -> false).verified().isEmpty());
    }

    @Test void intervalAndArithmeticCheckerShareEveryWorkAndCancellationBoundary() {
        Expr x = mod(new VariableExpr("x"), 57); Expr argument = op(NumericOperation.MULTIPLY, x, x);
        var completed = BarrettReductionSdk.project(parameters(57), argument, INPUTS, BUDGET, () -> false);
        assertTrue(completed.verified().isPresent());
        for (long limit = 1; limit < completed.work(); limit++) {
            var result = BarrettReductionSdk.project(parameters(57), argument, INPUTS,
                new OptimizationBudget(limit, 4096, 8, 10_000), () -> false);
            assertTrue(result.verified().isEmpty()); assertTrue(result.work() <= limit);
        }
        var count = new AtomicInteger();
        assertTrue(BarrettReductionSdk.project(parameters(57), argument, INPUTS, BUDGET,
            () -> { count.incrementAndGet(); return false; }).verified().isPresent());
        for (int i = 1; i <= count.get(); i++) {
            final int stop = i; var current = new AtomicInteger();
            var result = BarrettReductionSdk.project(parameters(57), argument, INPUTS, BUDGET, () -> current.incrementAndGet() >= stop);
            assertTrue(result.verified().isEmpty()); assertEquals("CANCELLED", result.reason());
        }
        assertEquals("TERM_LIMIT", BarrettReductionSdk.project(parameters(57), argument, INPUTS,
            new OptimizationBudget(100_000, 16, 8, 10_000), () -> false).reason());
    }

    @Test void literalPayloadsAreExactBeforeAnyDenominatorObservation() {
        var denominator = new MutableInteger("1");
        var number = new NumberExpr(new ExactRational(BigInteger.valueOf(8), denominator));
        denominator.armed = true;
        for (Expr input : List.of(number, new FunctionExpr("j_big_integer_literal", List.of(number)))) {
            var result = BarrettReductionSdk.project(parameters(43), input, Map.of(), BUDGET, () -> false);
            assertTrue(result.verified().isEmpty()); assertEquals("BARRETT_BOUND_BITS", result.reason());
        }
        assertEquals(0, denominator.reads);
    }

    @Test void namesAndPendingAncestorsAreBoundedBeforeCopyingOrRetainingThem() {
        String excessive = "x".repeat(257);
        var names = BarrettReductionSdk.project(parameters(43), lit(1), Map.of(excessive, NumericKind.BIG_INTEGER.type()), BUDGET, () -> false);
        assertEquals("BARRETT_INPUT_NAME", names.reason()); assertTrue(names.work() >= excessive.length());
        var variable = BarrettReductionSdk.project(parameters(43), mod(new VariableExpr(excessive), 43), INPUTS, BUDGET, () -> false);
        assertEquals("BARRETT_INPUT_NAME", variable.reason());
        Expr expression = tree(2030); // 4059 distinct nodes followed by 40 still-pending ancestors.
        for (int i = 0; i < 40; i++) expression = op(NumericOperation.NEGATE, expression);
        var result = BarrettReductionSdk.project(parameters(43), expression, Map.of(),
            new OptimizationBudget(1_000_000, 10_000, 8, 10_000), () -> false);
        assertEquals("BARRETT_EXPRESSION_SIZE", result.reason()); assertTrue(result.verified().isEmpty());
    }

    private static Expr tree(int leaves) {
        return leaves == 1 ? lit(0) : op(NumericOperation.ADD, tree(leaves / 2), tree(leaves - leaves / 2));
    }
    private static final class MutableInteger extends BigInteger {
        private static final long serialVersionUID = 1L;
        boolean armed; int reads;
        MutableInteger(String value) { super(value); }
        @Override public BigInteger divide(BigInteger divisor) { return this; }
        @Override public boolean equals(Object other) { if (armed) reads++; return super.equals(other); }
    }

    private static BarrettReduction.Parameters parameters(int p) {
        BigInteger modulus = BigInteger.valueOf(p); int shift = 2 * modulus.bitLength();
        return new BarrettReduction.Parameters(modulus, shift, BigInteger.ONE.shiftLeft(shift).divide(modulus), 2);
    }
    private static Expr mod(Expr value, int p) { return op(NumericOperation.MOD, value, lit(p)); }
    private static Expr lit(long value) { return JavaExpressions.literal(BigInteger.valueOf(value)); }
    private static Expr op(NumericOperation operation, Expr... values) { return JavaExpressions.operation(NumericKind.BIG_INTEGER, operation, values); }
}
