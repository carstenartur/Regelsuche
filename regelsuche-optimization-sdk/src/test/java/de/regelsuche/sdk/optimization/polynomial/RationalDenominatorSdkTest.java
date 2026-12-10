package de.regelsuche.sdk.optimization.polynomial;

import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Invert;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Multiply;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan.Square;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch.Request;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RationalDenominatorSdkTest {
    @Test
    void exposesTheInferredModulusAsAnExactRuntimeGuard() {
        var result = RationalDenominatorSdk.inferAndSearch(real(9, 6, 1), real(5, 5, 9, 1),
            OptimizationBudget.DEFAULT, () -> false);
        var verified = result.verified().orElseThrow();
        assertEquals(BigInteger.valueOf(22), verified.certificate().source().modulus());
        assertEquals(real(3, 1), verified.certificate().commonBase().denominator());
        assertTrue(RationalDenominatorSdk.verify(verified.certificate().source(), verified.certificate(),
            OptimizationBudget.DEFAULT, () -> false).verified().isPresent());
    }

    @Test
    void exposesCheckedPolynomialAndExecutableSlotsWithTheDefaultBudget() {
        Request source = new Request(real(4, 4, 1), real(8, 12, 6, 1), BigInteger.valueOf(11));
        var result = RationalDenominatorSdk.search(source, OptimizationBudget.DEFAULT, () -> false);
        var verified = result.verified().orElseThrow();
        assertEquals(real(2, 1), verified.certificate().commonBase().denominator());
        assertEquals(List.of(new Invert(0), new Square(1), new Multiply(1, 2)), verified.certificate().steps());
        assertEquals(List.of(2, 3), verified.certificate().outputs());
        assertTrue(RationalDenominatorSdk.verify(source, verified.certificate(), OptimizationBudget.DEFAULT,
            () -> false).verified().isPresent());
        assertEquals(real(5, 9), RationalDenominatorSdk.evaluate(verified, real(1).getFirst(),
            OptimizationBudget.DEFAULT, () -> false).values().orElseThrow());
        assertEquals("CANCELLED", RationalDenominatorSdk.search(source, OptimizationBudget.DEFAULT, () -> true).reason());
        assertEquals("CANCELLED", RationalDenominatorSdk.evaluate(verified, real(1).getFirst(),
            OptimizationBudget.DEFAULT, () -> true).reason());
    }

    private static List<Coefficient> real(long... values) {
        return java.util.Arrays.stream(values)
            .mapToObj(value -> new Coefficient(BigInteger.valueOf(value), BigInteger.ZERO)).toList();
    }
}
