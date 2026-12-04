package de.regelsuche.math.algorithms.trees;

import static de.regelsuche.scalar.ExactRational.ONE;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecursiveTreeCapacityTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 10_000, 20_000);
    private static ExactRational r(String value) { return ExactRational.parse(value); }

    @Test void certifiesAllDepthsAndIndependentPartialSums() {
        var source = new RecursiveTreeCapacity.Family(4, 2, 2, r("1/2"), ONE);
        var result = RecursiveTreeCapacity.certify(source, LIMITS, () -> false);
        var evidence = result.certificate().orElseThrow();
        assertEquals(r("1/2"), evidence.potentialUpperBound());
        assertTrue(RecursiveTreeCapacityVerifier.verify(source, evidence, LIMITS, () -> false).valid());
        var partial = ExactRational.ZERO;
        for (int n = 1; n <= 127; n++) {
            int promotions = 32 - Integer.numberOfLeadingZeros(n);
            partial = partial.add(new ExactRational(java.math.BigInteger.ONE,
                java.math.BigInteger.valueOf(4).pow(promotions)));
        }
        assertEquals(r("127/256"), partial);
        assertTrue(partial.compareTo(evidence.potentialUpperBound()) < 0);
    }

    @Test void synthesizesFromDifferentGrammarsWithoutPresetTree() {
        var request = new RecursiveTreeCapacity.Request(List.of(3, 4), List.of(1, 2, 3),
            List.of(2, 3), r("1/2"), ONE, 12);
        var result = RecursiveTreeCapacity.search(request, 100, LIMITS, () -> false);
        assertTrue(result.complete());
        assertEquals(12, result.candidatesChecked());
        assertEquals(8, result.certificate().orElseThrow().source().maximumBranching());
        var other = new RecursiveTreeCapacity.Family(9, 3, 4, r("1/3"), ONE);
        assertEquals(r("3/5"), RecursiveTreeCapacity.certify(other, LIMITS, () -> false)
            .certificate().orElseThrow().potentialUpperBound());
        var supercritical = new RecursiveTreeCapacity.Family(5, 1, 7, r("1/2"), r("1/2"));
        assertEquals(r("4/9"), RecursiveTreeCapacity.certify(supercritical, LIMITS, () -> false)
            .certificate().orElseThrow().potentialUpperBound());
    }

    @Test void rejectsDivergenceAndMutatedClaimsWithoutFiniteExtrapolation() {
        var source = new RecursiveTreeCapacity.Family(4, 2, 2, r("1/2"), ONE);
        var certificate = RecursiveTreeCapacity.certify(source, LIMITS, () -> false).certificate().orElseThrow();
        var regular = new RecursiveTreeCapacity.Family(4, 1, 2, r("1/2"), ONE);
        assertTrue(RecursiveTreeCapacity.certify(regular, LIMITS, () -> false).certificate().isEmpty());
        assertFalse(RecursiveTreeCapacityVerifier.verify(regular, certificate, LIMITS, () -> false).valid());
        var falseBound = new RecursiveTreeCapacity.Certificate(source, certificate.kind(), r("1/4"));
        assertFalse(RecursiveTreeCapacityVerifier.verify(source, falseBound, LIMITS, () -> false).valid());
        assertTrue(RecursiveTreeCapacity.certify(source, LIMITS, () -> true).certificate().isEmpty());
        assertTrue(RecursiveTreeCapacity.certify(source, new IterationLimits(1, 10_000, 1000), () -> false)
            .certificate().isEmpty());
        var request = new RecursiveTreeCapacity.Request(List.of(4, 5), List.of(2), List.of(2),
            r("1/2"), ONE, 20);
        assertFalse(RecursiveTreeCapacity.search(request, 1, LIMITS, () -> false).complete());
    }
}
