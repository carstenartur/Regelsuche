package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialSequencePortfolioTest {
    @Test void newRelationIsReachableThroughTheSdkAndSuppliesACompleteForecast() {
        var terms = new ArrayList<BigInteger>(Collections.nCopies(5, BigInteger.ONE));
        while (terms.size() < 45) {
            int n = terms.size();
            terms.add(terms.get(n - 1).multiply(terms.get(n - 4)).add(terms.get(n - 2).multiply(terms.get(n - 3)))
                    .divide(terms.get(n - 5)));
        }
        var recurrences = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
        var generators = new SequenceGenerators.Limits(2_000_000, 4096, 4)
                .withStepDifferenceProducts().withSparseImplicitRecurrences().withRadixValues();
        var baseline = SequenceDiscovery.discover(0, terms.subList(0, 30), recurrences, generators).forecast(15);
        var extended = SequenceDiscovery.discover(0, terms.subList(0, 30), recurrences, generators.withPolynomialRelations());
        assertTrue(baseline.values().isEmpty());
        assertEquals(SequenceDiscovery.Decision.POLYNOMIAL_RELATION, extended.forecast(15).decision());
        assertEquals(terms.subList(30, 45), extended.forecast(15).values());
        assertFalse(extended.lodaProgramForForecast(15).isPresent());
    }

    @Test void previousForecastsAndExplicitConflictsRetainPriority() {
        var old = new SequenceDiscovery.Alternative("RADIX_VALUE", "prior", "FOUND", List.of(BigInteger.ONE));
        var proposed = new SequenceDiscovery.Alternative("POLYNOMIAL_RELATION", "new", "FOUND", List.of(BigInteger.TWO));
        var chosen = SequenceDiscovery.Result.chooseGenerators(List.of(old, proposed), 1);
        assertEquals(SequenceDiscovery.Decision.RADIX_VALUE, chosen.decision());
        assertEquals(List.of(BigInteger.ONE), chosen.values());
        var conflicting = new SequenceDiscovery.Alternative("RADIX_VALUE", "other prior", "FOUND", List.of(BigInteger.ZERO));
        assertEquals(SequenceDiscovery.Decision.AMBIGUOUS,
                SequenceDiscovery.Result.chooseGenerators(List.of(old, conflicting, proposed), 1).decision());
        var conflictingNew = new SequenceDiscovery.Alternative("POLYNOMIAL_RELATION", "other new", "FOUND", List.of(BigInteger.ZERO));
        assertEquals(SequenceDiscovery.Decision.AMBIGUOUS,
                SequenceDiscovery.Result.chooseGenerators(List.of(proposed, conflictingNew), 1).decision());
    }
}
