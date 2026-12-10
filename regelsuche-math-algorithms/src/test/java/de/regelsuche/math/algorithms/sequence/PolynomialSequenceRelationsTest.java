package de.regelsuche.math.algorithms.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PolynomialSequenceRelationsTest {
    private static final SequenceGenerators.Limits LIMITS =
            new SequenceGenerators.Limits(2_000_000, 4096, 4).withPolynomialRelations();

    static List<BigInteger> somosFive(int count) {
        var terms = new ArrayList<>(List.of(BigInteger.ONE, BigInteger.ONE, BigInteger.ONE, BigInteger.ONE, BigInteger.ONE));
        while (terms.size() < count) {
            int n = terms.size();
            var numerator = terms.get(n - 1).multiply(terms.get(n - 4)).add(terms.get(n - 2).multiply(terms.get(n - 3)));
            var quotient = numerator.divideAndRemainder(terms.get(n - 5));
            assertEquals(BigInteger.ZERO, quotient[1]);
            terms.add(quotient[0]);
        }
        return terms;
    }

    static SequenceGenerators.Attempt attempt(int first, List<BigInteger> prefix, SequenceGenerators.Limits limits) {
        return SequenceGenerators.discover(first, prefix, limits).attempts().stream()
                .filter(a -> a.family() == SequenceGenerators.Family.POLYNOMIAL_RELATION).findFirst().orElseThrow();
    }

    @Test void learnsBilinearRelationBeyondPreviousLagLimit() {
        var terms = somosFive(45);
        var fitted = attempt(0, terms.subList(0, 30), LIMITS);
        assertEquals(SequenceGenerators.Status.FOUND, fitted.status());
        assertTrue(fitted.models().stream().anyMatch(m -> m.forecast(15).values().equals(terms.subList(30, 45))));
        assertTrue(fitted.models().stream().anyMatch(m -> m.polynomialRelation().orElseThrow().order() == 5));
        assertEquals(SequenceGenerators.Status.NO_MATCH, attempt(0, terms.subList(0, 25), LIMITS).status());
    }

    @Test void learnsFourTermRelationAndDoesNotUseTheAbsoluteOriginAsASpecialCase() {
        var terms = new ArrayList<>(List.of(BigInteger.ONE, BigInteger.ONE));
        while (terms.size() < 40) {
            var previous = terms.getLast();
            terms.add(previous.multiply(previous).add(previous).add(BigInteger.ONE).divide(terms.get(terms.size() - 2)));
        }
        var fitted = attempt(-11, terms.subList(0, 25), LIMITS);
        assertEquals(SequenceGenerators.Status.FOUND, fitted.status());
        assertTrue(fitted.models().stream().anyMatch(m -> m.forecast(15).values().equals(terms.subList(25, 40))));
    }

    @Test void learnsCubicIndexForcingFromANegativeFirstIndex() {
        int first = -9;
        var terms = new ArrayList<>(List.of(BigInteger.ONE));
        while (terms.size() < 45) {
            var index = BigInteger.valueOf((long) first + terms.size());
            terms.add(terms.getLast().multiply(BigInteger.TWO).add(index.pow(3)));
        }
        var fitted = attempt(first, terms.subList(0, 25), LIMITS);
        assertEquals(SequenceGenerators.Status.FOUND, fitted.status());
        assertTrue(fitted.models().stream().anyMatch(m -> m.forecast(20).values().equals(terms.subList(25, 45))
                && m.polynomialRelation().orElseThrow().monomials().stream()
                        .anyMatch(term -> term.factors().equals(List.of(-1, -1, -1)))));
    }

    @Test void changedReservedObservationRejectsTheTrainingLaw() {
        var terms = new ArrayList<>(somosFive(30));
        terms.set(29, terms.getLast().add(BigInteger.ONE));
        var fitted = attempt(0, terms, LIMITS);
        assertEquals(SequenceGenerators.Status.NO_MATCH, fitted.status());
        assertTrue(fitted.models().isEmpty());
    }

    @Test void secondPrimeRecoversWhenTheFirstPrimeErasesEveryInput() {
        var terms = new ArrayList<BigInteger>();
        for (int i = 0; i < 35; i++) terms.add(BigInteger.valueOf(1_000_000_007L).shiftLeft(i));
        var fitted = attempt(0, terms.subList(0, 25), LIMITS);
        assertEquals(SequenceGenerators.Status.FOUND, fitted.status());
        assertTrue(fitted.models().stream().anyMatch(m -> m.forecast(10).values().equals(terms.subList(25, 35))));
    }

    @Test void defaultsRemainOptInAndOptionsCompose() {
        var defaults = SequenceGenerators.Limits.standard();
        assertFalse(defaults.polynomialRelations());
        var all = defaults.withPolynomialRelations().withRadixValues().withSparseImplicitRecurrences()
                .withStepDifferenceProducts().withMinimumLinearTrainingTerms(12);
        assertTrue(all.polynomialRelations());
        assertTrue(all.radixValues());
        assertTrue(all.sparseImplicit());
        assertTrue(all.stepDifferenceProducts());
        assertEquals(12, all.minimumLinearTrainingTerms());
        assertTrue(SequenceGenerators.discover(0, somosFive(25), defaults).attempts().stream()
                .noneMatch(a -> a.family() == SequenceGenerators.Family.POLYNOMIAL_RELATION));
    }

    @Test void workAndBitExhaustionGiveNoPartialModels() {
        for (var limits : List.of(new SequenceGenerators.Limits(100, 4096, 4),
                new SequenceGenerators.Limits(2_000_000, 8, 4))) {
            var fitted = attempt(0, somosFive(25), limits.withPolynomialRelations());
            assertEquals(SequenceGenerators.Status.LIMIT_REACHED, fitted.status());
            assertTrue(fitted.models().isEmpty());
        }
    }

    @Test void nonintegralSingularAndAmbiguousContinuationsAreRejected() {
        var target = new PolynomialSequenceRelations.Monomial(List.of(0));
        var previous = new PolynomialSequenceRelations.Monomial(List.of(1));
        var ratio = new PolynomialSequenceRelations.Relation(List.of(target, previous),
                List.of(BigInteger.TWO, BigInteger.ONE.negate()));
        assertTrue(ratio.predict(1, List.of(BigInteger.ONE), new GeneratorBudget(LIMITS)).isEmpty());
        var product = new PolynomialSequenceRelations.Relation(
                List.of(new PolynomialSequenceRelations.Monomial(List.of(0, 1)), previous),
                List.of(BigInteger.ONE, BigInteger.ONE.negate()));
        assertTrue(product.predict(1, List.of(BigInteger.ZERO), new GeneratorBudget(LIMITS)).isEmpty());
        var square = new PolynomialSequenceRelations.Relation(List.of(new PolynomialSequenceRelations.Monomial(List.of(0, 0)),
                new PolynomialSequenceRelations.Monomial(List.of(1, 1))), List.of(BigInteger.ONE, BigInteger.ONE.negate()));
        assertTrue(square.predict(1, List.of(BigInteger.TWO), new GeneratorBudget(LIMITS)).isEmpty());
        assertEquals(BigInteger.ZERO, square.predict(1, List.of(BigInteger.ZERO), new GeneratorBudget(LIMITS)).orElseThrow());
    }

    @Test void publicValuesValidateAndCopyTheirInputs() {
        var factors = new ArrayList<>(List.of(0, 1));
        var monomial = new PolynomialSequenceRelations.Monomial(factors);
        factors.clear();
        assertEquals(List.of(0, 1), monomial.factors());
        assertThrows(IllegalArgumentException.class, () -> new PolynomialSequenceRelations.Monomial(List.of(-2)));
        assertThrows(IllegalArgumentException.class, () -> new PolynomialSequenceRelations.Monomial(List.of(7)));
        assertThrows(IllegalArgumentException.class, () -> new PolynomialSequenceRelations.Monomial(List.of(1, 0)));
        assertThrows(IllegalArgumentException.class, () -> new PolynomialSequenceRelations.Monomial(List.of(1, 1, 1, 1)));
    }
}
