package de.regelsuche.math.algorithms.dynamics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.junit.jupiter.api.Test;

class DarbouxRationalSingularitiesTest {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
        List.of(new PolynomialVariable("x"), new PolynomialVariable("y")), PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
    private static final SparsePolynomial<ExactRational> X = new SparsePolynomial<>(RING, Map.of(Monomial.of(1, 0), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> Y = new SparsePolynomial<>(RING, Map.of(Monomial.of(0, 1), ExactRational.ONE));
    private static final SparsePolynomial<ExactRational> ONE = SparsePolynomial.one(RING);
    private static final SparsePolynomial<ExactRational> ZERO = SparsePolynomial.zero(RING);
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 300_000, 30_000);

    @Test void separatedQuadraticsProduceAllRationalIntersectionsWithoutSuppliedPoints() {
        var first = X.subtract(constant("1/3")).multiply(X.add(constant("2/5"))).scale(ExactRational.parse("3/7"));
        var second = Y.subtract(constant("4/9")).multiply(Y.add(constant("7/11"))).scale(ExactRational.parse("5/13"));
        var result = DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(first, second), LIMITS, () -> false);
        assertEquals(DarbouxRationalSingularities.Status.COMPLETE_RATIONAL_POINTS, result.status());
        assertEquals(Set.of(point("1/3", "4/9"), point("1/3", "-7/11"), point("-2/5", "4/9"), point("-2/5", "-7/11")),
            Set.copyOf(result.points()));
        assertPointsIndependently(result);
    }

    @Test void bilinearEliminationFindsTranslatedRationalIntersectionsAndChecksTheOriginalField() {
        var first = X.subtract(constant("2/3")).multiply(ONE.subtract(Y.scale(ExactRational.parse("2/3"))));
        var second = Y.add(constant("11/13")).multiply(X.add(constant("5/7")));
        var result = DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(first, second), LIMITS, () -> false);
        assertEquals(Set.of(point("2/3", "-11/13"), point("-5/7", "3/2")), Set.copyOf(result.points()));
        assertEquals(DarbouxRationalSingularities.Status.COMPLETE_RATIONAL_POINTS, result.status());
        assertPointsIndependently(result);
    }

    @Test void affineAndRepeatedRootCasesRetainExactMultiplicityIndependentPoints() {
        var affine = new DarbouxPolynomials.Field(X.scale(ExactRational.integer(2)).add(Y.scale(ExactRational.integer(3))).subtract(ONE),
            X.scale(ExactRational.integer(5)).subtract(Y).add(constant("2")));
        assertEquals(List.of(point("-5/17", "9/17")), DarbouxRationalSingularities.discover(affine, LIMITS, () -> false).points());
        var repeated = new DarbouxPolynomials.Field(X.subtract(ONE).pow(2), Y.add(constant("2")).pow(2));
        assertEquals(List.of(point("1", "-2")), DarbouxRationalSingularities.discover(repeated, LIMITS, () -> false).points());
    }

    @Test void irrationalPointsAreOutsideTheExplicitRationalCompletenessClaim() {
        var irrational = DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(X.pow(2).subtract(constant("2")), Y), LIMITS, () -> false);
        assertEquals(DarbouxRationalSingularities.Status.COMPLETE_RATIONAL_POINTS, irrational.status());
        assertTrue(irrational.points().isEmpty());
        var none = DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(ONE, ZERO), LIMITS, () -> false);
        assertEquals(DarbouxRationalSingularities.Status.COMPLETE_RATIONAL_POINTS, none.status());
        assertTrue(none.points().isEmpty());
    }

    @Test void unsupportedAndNonisolatedSystemsDoNotBecomeFalseEmptyProofs() {
        var positiveDimension = DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(X, ZERO), LIMITS, () -> false);
        assertEquals(DarbouxRationalSingularities.Status.INCONCLUSIVE, positiveDimension.status());
        assertEquals("NONISOLATED_RATIONAL_SINGULARITIES", positiveDimension.reason());
        var nonlinear = DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(X.pow(3).add(Y), X.add(Y.pow(2))), LIMITS, () -> false);
        assertEquals("UNSUPPORTED_RATIONAL_SINGULARITY_FIELD", nonlinear.reason());
        assertEquals(DarbouxRationalSingularities.Status.INCONCLUSIVE, nonlinear.status());
        assertEquals("CANCELLED", DarbouxRationalSingularities.discover(new DarbouxPolynomials.Field(X, Y), LIMITS, () -> true).reason());
        assertEquals(DarbouxRationalSingularities.Status.INCONCLUSIVE, DarbouxRationalSingularities.discover(
            new DarbouxPolynomials.Field(X, Y), new IterationLimits(1, 1000, 30_000), () -> false).status());
    }

    @Test void automaticPointsReachC1ButDoNotRemoveItsRankRequirement() {
        var field = new DarbouxPolynomials.Field(X.subtract(X.pow(2)).scale(ExactRational.parse("3/7")),
            Y.subtract(Y.pow(2)).scale(ExactRational.parse("5/11")));
        var automatic = DarbouxSpectralSearch.searchAutomatically(field, 1, LIMITS, () -> false);
        assertEquals(DarbouxSpectralSearch.Status.COMPLETE_FOR_RATIONAL_COFACTORS, automatic.status());
        assertEquals(4, automatic.certificates().size()); assertEquals(3, automatic.interpolationRank());
        var predatorPrey = new DarbouxPolynomials.Field(X.subtract(X.multiply(Y)), X.multiply(Y).subtract(Y));
        assertEquals("INSUFFICIENT_SINGULARITY_RANK", DarbouxSpectralSearch.searchAutomatically(predatorPrey, 2, LIMITS, () -> false).reason());
        assertFalse(DarbouxRationalSingularities.discover(predatorPrey, LIMITS, () -> false).points().isEmpty());
        System.out.println("DARBOUX_AUTOMATIC,rational-logistic,caller-points=0,factors=" + automatic.certificates().size()
            + ",work=" + automatic.work());
    }

    private static SparsePolynomial<ExactRational> constant(String value) { return ONE.scale(ExactRational.parse(value)); }
    private static DarbouxPolynomials.Point point(String x, String y) { return new DarbouxPolynomials.Point(ExactRational.parse(x), ExactRational.parse(y)); }
    private static void assertPointsIndependently(DarbouxRationalSingularities.Result result) {
        for (var point : result.points()) for (var polynomial : List.of(result.source().dx(), result.source().dy())) {
            var value = ExactRational.ZERO;
            for (var term : polynomial.terms().entrySet()) {
                var product = term.getValue();
                for (int i = 0; i < term.getKey().exponent(0); i++) product = product.multiply(point.x());
                for (int i = 0; i < term.getKey().exponent(1); i++) product = product.multiply(point.y());
                value = value.add(product);
            }
            assertEquals(ExactRational.ZERO, value);
        }
    }
}
