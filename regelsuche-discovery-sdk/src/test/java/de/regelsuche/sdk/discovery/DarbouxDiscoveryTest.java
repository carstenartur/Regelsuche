package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DarbouxDiscoveryTest {
    @Test
    void sdkDelegatesExactKernelAndVerifierWithoutReimplementingMathematics() {
        var ring = new PolynomialRing<>(ExactRationalField.INSTANCE,
            List.of(new PolynomialVariable("prey"), new PolynomialVariable("predator")),
            PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
        var x = new SparsePolynomial<>(ring, Map.of(Monomial.of(1, 0), ExactRational.ONE));
        var y = new SparsePolynomial<>(ring, Map.of(Monomial.of(0, 1), ExactRational.ONE));
        var field = new DarbouxPolynomials.Field(x.subtract(x.multiply(y)), x.multiply(y).subtract(y));
        var limits = new IterationLimits(1_000_000, 100_000, 30_000);
        var factors = DarbouxDiscovery.inverseIntegratingFactors(field, 2, limits, () -> false);
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_PRESCRIPTION, factors.status());
        assertEquals(x.multiply(y), factors.certificates().getFirst().polynomial());
        assertTrue(DarbouxDiscovery.verify(field, factors.certificates().getFirst(), limits, () -> false).valid());
        var q = new DarbouxPolynomials.Prescription(field, x.subtract(y), 2);
        assertEquals(factors.certificates(), DarbouxDiscovery.solve(q, limits, () -> false).certificates());
        assertTrue(DarbouxDiscovery.firstIntegrals(field, 2, limits, () -> false).certificates().isEmpty());
        var search = new DarbouxPolynomials.Search(field, 2, List.of(ExactRational.ZERO), List.of(),
            DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES);
        assertEquals(DarbouxPolynomials.Status.COMPLETE_FOR_GRID,
            DarbouxDiscovery.search(search, limits, () -> false).status());
    }
}
