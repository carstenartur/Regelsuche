package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.polynomial.FactorizationVerifier;
import de.regelsuche.polynomial.UnivariatePolynomialView;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class ExactSequenceSpectrumTest {
    @Test
    void separatesPolynomialGeometricAndPeriodicTermsAndPredictsEighteenUnseenIntegers() {
        var prefix = new ArrayList<>(LongStream.range(0, 12).map(ExactSequenceSpectrumTest::law).boxed().toList());
        assertTrue(RegelsucheDiscovery.discoverSequenceSpectrum(prefix, 5).isEmpty());
        var result = RegelsucheDiscovery.discoverSequenceSpectrum(prefix, 8).orElseThrow();
        assertEquals(6, result.recurrence().order());
        assertEquals(FactorizationVerifier.ClaimStrength.INDEPENDENTLY_CERTIFIED_COMPLETE,
                result.factorization().claimStrength(), result.factorization().detailCode());
        var factors = new HashMap<List<ExactRational>, Integer>();
        for (var factor : result.factorization().candidates().getFirst().factors()) {
            factors.put(UnivariatePolynomialView.from(factor.polynomial()).coefficients(), factor.multiplicity());
        }
        assertEquals(Map.of(
                List.of(ExactRational.NEGATIVE_ONE, ExactRational.ONE), 3,
                List.of(ExactRational.integer(-2), ExactRational.ONE), 1,
                List.of(ExactRational.ONE, ExactRational.ZERO, ExactRational.ONE), 1), factors);
        for (int n = 12; n < 30; n++) {
            long predicted = result.recurrence().predictNext(prefix).longValueExact();
            assertEquals(law(n), predicted);
            prefix.add(predicted);
        }
    }

    private static long law(long n) {
        // Exact samples of cos(pi*n/2), avoiding floating trigonometry.
        long periodic = switch ((int) (n % 4)) { case 0 -> 1; case 2 -> -1; default -> 0; };
        return n * n + (1L << n) + periodic;
    }

    @Test
    void retainsFractionalRatesAndCannotInferFromOneObservation() {
        assertTrue(RegelsucheDiscovery.discoverSequenceSpectrum(List.of(7L), 8).isEmpty());
        var result = RegelsucheDiscovery.discoverSequenceSpectrum(List.of(64L, 32L, 16L, 8L, 4L, 2L, 1L), 4)
                .orElseThrow();
        var half = ExactRational.ONE.divide(ExactRational.integer(2));
        assertEquals(List.of(half.negate(), ExactRational.ONE),
                UnivariatePolynomialView.from(result.characteristic()).coefficients());
        assertEquals(FactorizationVerifier.Status.IRREDUCIBLE, result.factorization().status());
        assertEquals(FactorizationVerifier.ClaimStrength.INDEPENDENTLY_CERTIFIED_IRREDUCIBLE,
                result.factorization().claimStrength());
    }
}
