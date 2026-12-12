package de.regelsuche.math.algorithms.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

class DarbouxIntegralsTest {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
        List.of(new PolynomialVariable("x"), new PolynomialVariable("y")), PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
    private static final SparsePolynomial<ExactRational> X = new SparsePolynomial<>(RING, Map.of(Monomial.of(1, 0), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> Y = new SparsePolynomial<>(RING, Map.of(Monomial.of(0, 1), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> ONE = SparsePolynomial.one(RING);
    private static final SparsePolynomial<ExactRational> ZERO = SparsePolynomial.zero(RING);
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 300_000, 30_000);

    @Test void constructsTheNonpolynomialPredatorPreyIntegralBeyondTheOldPolynomialKernel() {
        var field = predatorPrey();
        var old = DarbouxPolynomials.firstIntegrals(field, 3, LIMITS, () -> false);
        assertTrue(old.certificates().isEmpty());
        var result = DarbouxIntegrals.synthesize(predatorPreyRequest(), LIMITS, () -> false);
        assertEquals(DarbouxIntegrals.Status.COMPLETE_FOR_DECLARED_ANSATZ, result.status());
        var integral = result.certificates().getFirst();
        assertEquals(1, result.certificates().size());
        assertEquals(X.add(Y), integral.polynomialPart());
        assertEquals(List.of(new DarbouxIntegrals.FactorTerm(X, ExactRational.NEGATIVE_ONE),
            new DarbouxIntegrals.FactorTerm(Y, ExactRational.NEGATIVE_ONE)), integral.factors());
        assertTrue(DarbouxIntegralVerifier.verify(field, integral, LIMITS, () -> false).valid());
        // Independent elementary gradient, including negative components of the log-absolute domain.
        for (long x : new long[]{-3, -1, 1, 2, 5}) for (long y : new long[]{-4, -1, 1, 3, 7}) {
            var a = ExactRational.integer(x); var b = ExactRational.integer(y);
            var dx = a.subtract(a.multiply(b)); var dy = a.multiply(b).subtract(b);
            assertEquals(ExactRational.ZERO, ExactRational.ONE.subtract(ExactRational.ONE.divide(a)).multiply(dx)
                .add(ExactRational.ONE.subtract(ExactRational.ONE.divide(b)).multiply(dy)));
        }
        System.out.println("DARBOUX_INTEGRALS,predator-prey,polynomial-before=0,additive-after=1,work=" + result.work());
    }

    @Test void cofactorCancellationProducesAnExactFactoredRationalFirstIntegral() {
        var field = new DarbouxPolynomials.Field(X, Y.scale(ExactRational.integer(2)));
        var request = new DarbouxIntegrals.Request(field, 0, List.of(
            new DarbouxPolynomials.Certificate(field, X, ONE),
            new DarbouxPolynomials.Certificate(field, Y, ONE.scale(ExactRational.integer(2)))));
        var result = DarbouxIntegrals.synthesize(request, LIMITS, () -> false);
        assertEquals(2, result.certificates().size());
        var rational = result.certificates().stream().filter(c -> c.form() == DarbouxIntegrals.Form.RATIONAL_PRODUCT)
            .findFirst().orElseThrow();
        assertEquals(List.of(new DarbouxIntegrals.FactorTerm(X, ExactRational.integer(2)),
            new DarbouxIntegrals.FactorTerm(Y, ExactRational.NEGATIVE_ONE)), rational.factors());
        assertTrue(DarbouxIntegralVerifier.verify(field, rational, LIMITS, () -> false).valid());
        // d(x²/y)/dt = (2*x*x*y - x²*2*y)/y², independently from the log representation.
        for (int x = -4; x <= 4; x++) for (int y = 1; y <= 5; y++) assertEquals(0, 2*x*x*y - x*x*2*y);
    }

    @Test void acceptsExistingPolynomialConservationWithoutAnySuppliedFactors() {
        var field = new DarbouxPolynomials.Field(Y, X.negate());
        var result = DarbouxIntegrals.synthesize(new DarbouxIntegrals.Request(field, 2, List.of()), LIMITS, () -> false);
        assertEquals(1, result.certificates().size());
        assertEquals(X.pow(2).add(Y.pow(2)), result.certificates().getFirst().polynomialPart());
        assertTrue(result.certificates().getFirst().factors().isEmpty());
    }

    @Test void dependentLogFactorsCannotCreateAFalseNonconstantIntegral() {
        var field = new DarbouxPolynomials.Field(X, Y);
        var request = new DarbouxIntegrals.Request(field, 0, List.of(
            new DarbouxPolynomials.Certificate(field, X, ONE),
            new DarbouxPolynomials.Certificate(field, X.pow(2), ONE.scale(ExactRational.integer(2)))));
        var result = DarbouxIntegrals.synthesize(request, LIMITS, () -> false);
        assertEquals(DarbouxIntegrals.Status.COMPLETE_FOR_DECLARED_ANSATZ, result.status());
        assertTrue(result.certificates().isEmpty());
    }

    @Test void rejectsFabricatedInputCofactorsInsteadOfUsingTheirNullspace() {
        var field = predatorPrey();
        var request = new DarbouxIntegrals.Request(field, 1, List.of(new DarbouxPolynomials.Certificate(field, X, ZERO)));
        assertThrows(IllegalArgumentException.class, () -> DarbouxIntegrals.synthesize(request, LIMITS, () -> false));
    }

    @Test void independentCheckerRejectsChangedFormulaSourceDomainAndFractionalRationalPowers() {
        var field = predatorPrey();
        var valid = DarbouxIntegrals.synthesize(predatorPreyRequest(), LIMITS, () -> false).certificates().getFirst();
        var changed = new DarbouxIntegrals.Certificate(field, valid.form(), valid.polynomialPart().add(X), valid.factors());
        assertEquals("NONZERO_INTEGRAL_DERIVATIVE", DarbouxIntegralVerifier.verify(field, changed, LIMITS, () -> false).reason());
        assertEquals("SOURCE_MISMATCH", DarbouxIntegralVerifier.verify(new DarbouxPolynomials.Field(X, Y), valid, LIMITS, () -> false).reason());
        var zero = new DarbouxIntegrals.Certificate(field, valid.form(), ZERO,
            List.of(new DarbouxIntegrals.FactorTerm(ZERO, ExactRational.ONE)));
        assertFalse(DarbouxIntegralVerifier.verify(field, zero, LIMITS, () -> false).valid());
        var fractional = new DarbouxIntegrals.Certificate(field, DarbouxIntegrals.Form.RATIONAL_PRODUCT, ZERO,
            List.of(new DarbouxIntegrals.FactorTerm(X, ExactRational.parse("1/2"))));
        assertFalse(DarbouxIntegralVerifier.verify(field, fractional, LIMITS, () -> false).valid());
        var constant = new DarbouxIntegrals.Certificate(field, valid.form(), ONE, List.of());
        assertEquals("LOCALLY_CONSTANT_INTEGRAL", DarbouxIntegralVerifier.verify(field, constant, LIMITS, () -> false).reason());
    }

    @Test void resourcesAndCancellationNeverBecomeCompletenessClaims() {
        for (var limits : List.of(new IterationLimits(1, 100_000, 30_000), new IterationLimits(1_000_000, 1, 30_000))) {
            var result = DarbouxIntegrals.synthesize(predatorPreyRequest(), limits, () -> false);
            assertEquals(DarbouxIntegrals.Status.INCONCLUSIVE, result.status());
            assertTrue(result.work() <= limits.maximumWork());
        }
        var cancelled = DarbouxIntegrals.synthesize(predatorPreyRequest(), LIMITS, () -> true);
        assertEquals("CANCELLED", cancelled.reason());
        assertEquals(DarbouxIntegrals.Status.INCONCLUSIVE, cancelled.status());
    }

    @Test void emptyAndUnsupportedInputsStayExplicit() {
        var empty = DarbouxIntegrals.synthesize(new DarbouxIntegrals.Request(predatorPrey(), 0, List.of()), LIMITS, () -> false);
        assertEquals("EMPTY_DECLARED_ANSATZ", empty.reason());
        assertTrue(empty.certificates().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new DarbouxIntegrals.Request(predatorPrey(), 9, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DarbouxIntegrals.Request(predatorPrey(), 1,
            List.of(new DarbouxPolynomials.Certificate(predatorPrey(), ONE, ZERO))));
    }

    @Test void derivativeReplayReservesRetainedInputAndPolynomialCopiesTogether() {
        var field = predatorPrey();
        var certificate = DarbouxIntegrals.synthesize(predatorPreyRequest(), LIMITS, () -> false).certificates().getFirst();
        var bounded = DarbouxIntegralVerifier.verify(field, certificate, new IterationLimits(20_000_000, 20, 30_000), () -> false);
        assertTrue(bounded.inconclusive()); assertFalse(bounded.valid());
        assertEquals("TERM_LIMIT", bounded.reason());
        assertTrue(DarbouxIntegralVerifier.verify(field, certificate, LIMITS, () -> false).valid());
    }

    private static DarbouxPolynomials.Field predatorPrey() {
        return new DarbouxPolynomials.Field(X.subtract(X.multiply(Y)), X.multiply(Y).subtract(Y));
    }
    private static DarbouxIntegrals.Request predatorPreyRequest() {
        var field = predatorPrey();
        return new DarbouxIntegrals.Request(field, 1, List.of(new DarbouxPolynomials.Certificate(field, X, ONE.subtract(Y)),
            new DarbouxPolynomials.Certificate(field, Y, X.subtract(ONE))));
    }
}
