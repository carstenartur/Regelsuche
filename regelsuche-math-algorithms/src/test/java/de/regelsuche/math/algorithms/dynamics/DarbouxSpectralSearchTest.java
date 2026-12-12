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
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DarbouxSpectralSearchTest {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
        List.of(new PolynomialVariable("x"), new PolynomialVariable("y")), PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
    private static final SparsePolynomial<ExactRational> X = new SparsePolynomial<>(RING, Map.of(Monomial.of(1, 0), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> Y = new SparsePolynomial<>(RING, Map.of(Monomial.of(0, 1), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> ONE = SparsePolynomial.one(RING);
    private static final SparsePolynomial<ExactRational> ZERO = SparsePolynomial.zero(RING);
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 300_000, 30_000);

    @Test void spectralInterpolationDiscoversRationalCofactorsOutsideThePreviousGrid() {
        var field = logistic(ExactRational.parse("3/7"), ExactRational.parse("5/11"));
        var points = squarePoints();
        var grid = List.of(ExactRational.integer(-2), ExactRational.NEGATIVE_ONE, ExactRational.ZERO,
            ExactRational.ONE, ExactRational.integer(2));
        var old = DarbouxPolynomials.search(new DarbouxPolynomials.Search(field, 1, grid, points,
            DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES), LIMITS, () -> false);
        assertTrue(old.certificates().isEmpty());
        var result = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(field, 1, points), LIMITS, () -> false);
        assertEquals(DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS, result.status());
        assertEquals(3, result.cofactorSupportSize());
        assertEquals(3, result.interpolationRank());
        assertEquals(Set.of(X, X.subtract(ONE), Y, Y.subtract(ONE)), polynomials(result));
        for (var certificate : result.certificates()) independentIdentity(certificate);
        assertTrue(result.certificates().stream().anyMatch(c -> c.cofactor().terms().values().stream().anyMatch(q -> !grid.contains(q))));
        System.out.println("DARBOUX_SPECTRAL,rational-logistic,grid-before=" + old.certificates().size()
            + ",spectral-after=" + result.certificates().size() + ",rank=" + result.interpolationRank()
            + ",assignments=" + result.spectralAssignments() + ",work=" + result.work());
    }

    @Test void recoversIndependentlyScaledRationalFieldsWithoutAHandTunedGrid() {
        for (var pair : List.of(List.of("7/13", "11/17"), List.of("-3/2", "19/23"), List.of("101/103", "107/109"))) {
            var field = logistic(ExactRational.parse(pair.get(0)), ExactRational.parse(pair.get(1)));
            var result = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(field, 1, squarePoints()), LIMITS, () -> false);
            assertEquals(DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS, result.status());
            assertEquals(Set.of(X, X.subtract(ONE), Y, Y.subtract(ONE)), polynomials(result));
            for (var certificate : result.certificates()) independentIdentity(certificate);
        }
    }

    @Test void irrationalAndComplexEigenvaluesUseOnlyTheirExactRationalCombinations() {
        var origin = List.of(point(0, 0));
        var hyperbolic = new DarbouxPolynomials.Field(Y, X.scale(ExactRational.integer(2)));
        var irrational = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(hyperbolic, 2, origin), LIMITS, () -> false);
        assertEquals(DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS, irrational.status());
        assertEquals(Set.of(X.pow(2).subtract(Y.pow(2).scale(ExactRational.parse("1/2")))), polynomials(irrational));
        assertEquals(1, irrational.spectralAssignments());
        var oscillator = new DarbouxPolynomials.Field(Y, X.negate());
        var complex = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(oscillator, 2, origin), LIMITS, () -> false);
        assertEquals(Set.of(X.pow(2).add(Y.pow(2))), polynomials(complex));
        assertEquals(1, complex.spectralAssignments());
        for (var certificate : irrational.certificates()) independentIdentity(certificate);
        for (var certificate : complex.certificates()) independentIdentity(certificate);
    }

    @Test void repeatedEigenvaluesRetainTheWholePrescribedPolynomialKernel() {
        var field = new DarbouxPolynomials.Field(X, Y);
        var result = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(field, 2, List.of(point(0, 0))), LIMITS, () -> false);
        assertEquals(Set.of(X, Y, X.pow(2), X.multiply(Y), Y.pow(2)), polynomials(result));
        assertEquals(3, result.spectralAssignments());
    }

    @Test void insufficientRankIsNotAClaimThatNoDarbouxPolynomialExists() {
        var field = new DarbouxPolynomials.Field(X.subtract(X.multiply(Y)), X.multiply(Y).subtract(Y));
        var result = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(field, 2, List.of(point(0, 0), point(1, 1))),
            LIMITS, () -> false);
        assertEquals(DarbouxSpectralSearch.Status.INCONCLUSIVE, result.status());
        assertEquals("INSUFFICIENT_SINGULARITY_RANK", result.reason());
        assertEquals(2, result.interpolationRank());
        assertEquals(3, result.cofactorSupportSize());
        assertEquals(0, result.linearSolves());
        assertFalse(DarbouxPolynomials.inverseIntegratingFactors(field, 2, LIMITS, () -> false).certificates().isEmpty());
    }

    @Test void emptyNewtonSupportRequiresNoArtificialSingularity() {
        var result = DarbouxSpectralSearch.search(new DarbouxSpectralSearch.Request(new DarbouxPolynomials.Field(ONE, ZERO),
            2, List.of()), LIMITS, () -> false);
        assertEquals(DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS, result.status());
        assertEquals(Set.of(Y, Y.pow(2)), polynomials(result));
        assertEquals(0, result.interpolationRank());
    }

    @Test void invalidSingularitiesAndInterruptedEnumerationStayExplicit() {
        var field = logistic(ExactRational.parse("3/7"), ExactRational.parse("5/11"));
        assertThrows(IllegalArgumentException.class, () -> DarbouxSpectralSearch.search(
            new DarbouxSpectralSearch.Request(field, 1, List.of(point(2, 0))), LIMITS, () -> false));
        var request = new DarbouxSpectralSearch.Request(field, 1, squarePoints());
        assertEquals("CANCELLED", DarbouxSpectralSearch.search(request, LIMITS, () -> true).reason());
        var bounded = DarbouxSpectralSearch.search(request, new IterationLimits(1, 300_000, 30_000), () -> false);
        assertEquals(DarbouxSpectralSearch.Status.INCONCLUSIVE, bounded.status());
        assertTrue(bounded.work() <= 1);
        assertEquals("TERM_LIMIT", DarbouxSpectralSearch.search(request, new IterationLimits(20_000_000, 1, 30_000), () -> false).reason());
    }

    private static DarbouxPolynomials.Field logistic(ExactRational first, ExactRational second) {
        return new DarbouxPolynomials.Field(X.subtract(X.pow(2)).scale(first), Y.subtract(Y.pow(2)).scale(second));
    }
    private static List<DarbouxPolynomials.Point> squarePoints() { return List.of(point(0, 0), point(1, 0), point(0, 1), point(1, 1)); }
    private static DarbouxPolynomials.Point point(long x, long y) { return new DarbouxPolynomials.Point(ExactRational.integer(x), ExactRational.integer(y)); }
    private static Set<SparsePolynomial<ExactRational>> polynomials(DarbouxSpectralSearch.Result result) {
        return result.certificates().stream().map(DarbouxPolynomials.Certificate::polynomial).collect(Collectors.toSet());
    }
    private static void independentIdentity(DarbouxPolynomials.Certificate certificate) {
        for (long x = -2; x <= 2; x++) for (long y = -2; y <= 2; y++) {
            var point = point(x, y);
            var dx = evaluate(certificate.source().dx(), point, -1);
            var dy = evaluate(certificate.source().dy(), point, -1);
            var derivative = evaluate(certificate.polynomial(), point, 0).multiply(dx)
                .add(evaluate(certificate.polynomial(), point, 1).multiply(dy));
            assertEquals(evaluate(certificate.cofactor(), point, -1).multiply(evaluate(certificate.polynomial(), point, -1)), derivative);
        }
    }
    private static ExactRational evaluate(SparsePolynomial<ExactRational> polynomial, DarbouxPolynomials.Point point, int derivative) {
        var total = ExactRational.ZERO;
        for (var term : polynomial.terms().entrySet()) {
            int x = term.getKey().exponent(0), y = term.getKey().exponent(1);
            var coefficient = term.getValue();
            if (derivative == 0) { coefficient = coefficient.multiply(ExactRational.integer(x)); x--; }
            if (derivative == 1) { coefficient = coefficient.multiply(ExactRational.integer(y)); y--; }
            if (coefficient.isZero()) continue;
            for (int i = 0; i < x; i++) coefficient = coefficient.multiply(point.x());
            for (int i = 0; i < y; i++) coefficient = coefficient.multiply(point.y());
            total = total.add(coefficient);
        }
        return total;
    }
}
