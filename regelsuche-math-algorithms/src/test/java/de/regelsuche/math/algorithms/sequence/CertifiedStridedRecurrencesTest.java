package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CertifiedStridedRecurrencesTest {
    private static final SequenceGenerators.Limits LIMITS = SequenceGenerators.Limits.standard();

    private static List<BigInteger> weights(long... coefficients) {
        return java.util.Arrays.stream(coefficients).mapToObj(BigInteger::valueOf).toList();
    }
    private static SparseLagRecurrences.Relation relation(long constant) {
        return new SparseLagRecurrences.Relation(List.of(new SparseLagRecurrences.Monomial(0,4),
                new SparseLagRecurrences.Monomial(-2,2), new SparseLagRecurrences.Monomial(1,3)), weights(1,-constant,-1));
    }
    private static List<BigInteger> observations() {
        var values = new ArrayList<>(weights(1,1,1,1,2,3,5,13,22));
        for (int n=9; n<25; n++) values.add(values.get(n-9).add(BigInteger.TEN.multiply(values.get(n-3).subtract(values.get(n-6)))));
        return values;
    }

    @Test void certifiesStridedLawAndRejectsChangedSourceAndSeed() {
        var observed=observations();
        var proof=CertifiedStridedRecurrences.discover(relation(1), observed, LIMITS).orElseThrow();
        assertEquals(3,proof.stride());
        assertEquals(weights(1,-10,10),proof.weights());
        assertEquals(weights(0,7,8),proof.lastDifferenceRow());
        assertEquals(59,proof.residualsChecked());
        assertTrue(CertifiedStridedRecurrences.discover(relation(2), observed, LIMITS).isEmpty());
        observed.set(0,BigInteger.ZERO);
        assertTrue(CertifiedStridedRecurrences.discover(relation(1), observed, LIMITS).isEmpty());
    }

    @Test void rejectsMixedTargetSignsAndExhaustedProofBudget() {
        var mixed = new SparseLagRecurrences.Relation(List.of(new SparseLagRecurrences.Monomial(0,1),
                new SparseLagRecurrences.Monomial(0,2),new SparseLagRecurrences.Monomial(-2,3)),weights(1,-1,1));
        assertTrue(CertifiedStridedRecurrences.discover(mixed, observations(), LIMITS).isEmpty());
        assertTrue(CertifiedStridedRecurrences.discover(relation(1), observations(), new SequenceGenerators.Limits(20,32,4)).isEmpty());
        assertTrue(CertifiedStridedRecurrences.discover(relation(1), observations(), new SequenceGenerators.Limits(100000,4,4)).isEmpty());
    }
}
