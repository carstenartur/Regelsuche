package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialContinuedFraction;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Independent backward rational division versus the general convergence certificate. */
class RamanujanConvergenceTest {
    static final List<BigInteger> A = integers(-42, -301, -484, -220);
    static final List<BigInteger> B = integers(0, 0, -96, -344, -124, 560, 400);

    static List<BigInteger> integers(long... values) {
        return Arrays.stream(values).mapToObj(BigInteger::valueOf).toList();
    }

    // The primary source specifies b in factored form. Neither helper evaluates the SDK inputs.
    static BigInteger partialA(long n) {
        return BigInteger.valueOf(-220 * n * n * n - 484 * n * n - 301 * n - 42);
    }

    static BigInteger partialB(long n) {
        return BigInteger.valueOf(4 * n * n).multiply(BigInteger.valueOf(2 * n + 1).pow(2))
                .multiply(BigInteger.valueOf(5 * n - 4)).multiply(BigInteger.valueOf(5 * n + 6));
    }

    private static ExactRational backward(int depth) {
        var value = ExactRational.integer(partialA(depth));
        for (int j = depth; j > 0; j--) {
            value = ExactRational.integer(partialA(j - 1)).add(ExactRational.integer(partialB(j)).divide(value));
        }
        return value;
    }

    @Test void provesConvergenceAndBoundsEachIndependentConvergent() {
        var result = RegelsucheDiscovery.proveContinuedFractionConvergence(A, B).orElseThrow();
        assertEquals(BigInteger.valueOf(119), result.widthDivisor());
        var previous = result.enclose(1);
        var first = backward(0);
        for (int n = 1; n <= 40; n++) {
            var interval = result.enclose(n);
            var second = backward(n);
            assertEquals(first.compareTo(second) <= 0 ? first : second, interval.lower());
            assertEquals(first.compareTo(second) <= 0 ? second : first, interval.upper());
            assertTrue(interval.lower().compareTo(previous.lower()) >= 0);
            assertTrue(interval.upper().compareTo(previous.upper()) <= 0);
            if (n > 1) assertTrue(interval.width().multiply(ExactRational.integer(result.widthDivisor()))
                    .compareTo(previous.width()) <= 0);
            previous = interval;
            first = second;
        }
        assertTrue(previous.width().compareTo(new ExactRational(BigInteger.ONE, BigInteger.TEN.pow(80))) < 0);
    }

    @Test void enclosesGoldenRatioAndRespectsSingularOrChangingSigns() {
        var ones = integers(1);
        var golden = RegelsucheDiscovery.proveContinuedFractionConvergence(ones, ones).orElseThrow();
        assertEquals(BigInteger.TWO, golden.widthDivisor());
        // For positive t, t*t - t - 1 changes sign at the golden ratio.
        var enclosure = golden.enclose(25);
        assertTrue(goldenResidual(enclosure.lower()).signum() < 0);
        assertTrue(goldenResidual(enclosure.upper()).signum() > 0);
        assertTrue(RegelsucheDiscovery.proveContinuedFractionConvergence(integers(100, -1), ones).isEmpty());
        assertTrue(RegelsucheDiscovery.proveContinuedFractionConvergence(ones, integers(-1, 1)).isEmpty());
        // Positive values alone need not yield this particular sufficient contraction test.
        assertTrue(RegelsucheDiscovery.proveContinuedFractionConvergence(ones, integers(0, 0, 1)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> golden.enclose(0));
        assertThrows(IllegalArgumentException.class, () -> golden.enclose(PolynomialContinuedFraction.MAX_ENCLOSURE_DEPTH + 1));
        assertThrows(IllegalArgumentException.class, () ->
                RegelsucheDiscovery.proveContinuedFractionConvergence(List.of(), ones));
    }

    private static ExactRational goldenResidual(ExactRational value) {
        return value.multiply(value).subtract(value).subtract(ExactRational.ONE);
    }
}
