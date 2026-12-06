package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SparseLagCompetitionTest {
    private static final PolynomialRecurrences.Limits RECURRENCES = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
    private static final SequenceGenerators.Limits GENERATORS = SequenceGenerators.Limits.standard().withStepDifferenceProducts();

    @Test void recoversBilinearIntegerLawFromUnlabelledValues() {
        var terms = somos(35, BigInteger.ONE);
        var fit = fit(terms.subList(0, 25));
        assertEquals(SequenceDiscovery.Decision.SPARSE_IMPLICIT_RECURRENCE, fit.forecast(10).decision());
        assertEquals(terms.subList(25, 35), fit.forecast(10).values());
        var relation = fit.generators().attempts().getLast().models().getFirst().sparseImplicitRecurrence().orElseThrow();
        assertEquals(3, relation.monomials().size());
        assertFalse(SequenceDiscovery.discover(-11, terms.subList(0, 25), RECURRENCES, GENERATORS).generators().attempts()
                .stream().anyMatch(a -> a.family() == SequenceGenerators.Family.SPARSE_IMPLICIT));
    }

    @Test void replayRejectsCorruptionAndSurvivesAnUnluckyModularFilter() {
        var scaled = somos(26, BigInteger.valueOf(65_521));
        assertEquals(scaled.get(25), fit(scaled.subList(0, 25)).forecast(1).values().getFirst());
        var damaged = new ArrayList<>(somos(25, BigInteger.ONE));
        damaged.set(23, damaged.get(23).add(BigInteger.ONE));
        assertTrue(fit(damaged).generators().attempts().getLast().models().isEmpty());
        assertTrue(fit(damaged.subList(0, 24)).generators().attempts().getLast().models().isEmpty());
    }

    private static SequenceDiscovery.Result fit(List<BigInteger> prefix) {
        return SequenceDiscovery.discover(-11, prefix, RECURRENCES, GENERATORS.withSparseImplicitRecurrences());
    }

    private static List<BigInteger> somos(int count, BigInteger scale) {
        var terms = new ArrayList<>(List.of(scale, scale, scale, scale));
        for (int i = 4; i < count; i++) {
            terms.add(terms.get(i-1).multiply(terms.get(i-3)).add(terms.get(i-2).pow(2)).divide(terms.get(i-4)));
        }
        return terms;
    }
}
