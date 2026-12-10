package de.regelsuche.math.algorithms.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.equivalence.Monomial;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

class AlgebraicModularSeriesTest {
    private static final AlgebraicModularSeries.Limits LIMITS = AlgebraicModularSeries.Limits.standard();
    private static final Polynomial X = Polynomial.variable("x");
    private static final Polynomial Y = Polynomial.variable("y");
    private static final Polynomial ONE = Polynomial.constant(Rational.ONE);

    static Polynomial catalanPolynomial() { return Y.subtract(ONE).subtract(X.multiply(Y.pow(2))); }

    static List<BigInteger> catalan(int count) {
        var values = new ArrayList<>(List.of(BigInteger.ONE));
        for (int n = 1; n < count; n++) values.add(values.getLast().multiply(BigInteger.valueOf(4L * n - 2)).divide(BigInteger.valueOf(n + 1L)));
        return values;
    }

    @Test void primePowerCartierStatesAgreeWithIndependentIntegerCoefficients() {
        var source = catalan(128);
        for (int[] ring : List.of(new int[]{2, 1}, new int[]{2, 2}, new int[]{2, 3}, new int[]{3, 2}, new int[]{5, 1})) {
            var built = AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, ring[0], ring[1], LIMITS);
            assertEquals(AlgebraicModularSeries.Status.CONSTRUCTED, built.status(), built.detail());
            var model = built.automaton().orElseThrow();
            assertTrue(model.states().size() > 1);
            assertEquals(AlgebraicModularSeries.ValidationStatus.AGREES, model.validatePrefix(source, 100_000).status());
            for (var state : model.states()) {
                assertEquals(ring[0], state.transitions().size());
                assertTrue(state.transitions().stream().allMatch(target -> target >= 0 && target < model.states().size()));
                assertEquals(state.output(), model.states().get(state.transitions().getFirst()).output(), "leading zero invariance");
            }
            java.lang.System.out.printf("cartier p=%d alpha=%d states=%d work=%d%n", ring[0], ring[1], model.states().size(), built.work());
        }
    }

    @Test void algebraicDegreeThreeAndIndependentMotzkinControlsUseTheSameConstruction() {
        var fuss = Y.subtract(ONE).subtract(X.multiply(Y.pow(3)));
        var fussValues = new ArrayList<>(List.of(BigInteger.ONE));
        for (int n = 1; n < 48; n++) {
            var sum = BigInteger.ZERO;
            for (int a = 0; a < n; a++) for (int b = 0; b < n - a; b++) {
                sum = sum.add(fussValues.get(a).multiply(fussValues.get(b)).multiply(fussValues.get(n - 1 - a - b)));
            }
            fussValues.add(sum);
        }
        var builtFuss = AlgebraicModularSeries.construct(fuss, BigInteger.ONE, 2, 2, LIMITS);
        assertEquals(AlgebraicModularSeries.Status.CONSTRUCTED, builtFuss.status(), builtFuss.detail());
        assertEquals(AlgebraicModularSeries.ValidationStatus.AGREES,
                builtFuss.automaton().orElseThrow().validatePrefix(fussValues, 100_000).status());
        var motzkin = Y.subtract(ONE).subtract(X.multiply(Y)).subtract(X.pow(2).multiply(Y.pow(2)));
        var motzkinValues = new ArrayList<>(List.of(BigInteger.ONE, BigInteger.ONE));
        for (int n = 2; n < 64; n++) {
            var value = motzkinValues.get(n - 1);
            for (int k = 0; k < n - 1; k++) value = value.add(motzkinValues.get(k).multiply(motzkinValues.get(n - 2 - k)));
            motzkinValues.add(value);
        }
        var builtMotzkin = AlgebraicModularSeries.construct(motzkin, BigInteger.ONE, 3, 2, LIMITS);
        assertEquals(AlgebraicModularSeries.Status.CONSTRUCTED, builtMotzkin.status(), builtMotzkin.detail());
        assertEquals(AlgebraicModularSeries.ValidationStatus.AGREES,
                builtMotzkin.automaton().orElseThrow().validatePrefix(motzkinValues, 100_000).status());
        assertEquals(AlgebraicModularSeries.ValidationStatus.INCONSISTENT,
                builtMotzkin.automaton().orElseThrow().validatePrefix(catalan(64), 100_000).status());
    }

    @Test void zeroInitialBranchAndNonunitIntegerDerivativeWorkAtAnAdmissiblePrime() {
        var polynomial = Y.multiply(Rational.of(2)).subtract(X).subtract(Y.pow(2));
        var built = AlgebraicModularSeries.construct(polynomial, BigInteger.ZERO, 3, 2, LIMITS);
        assertEquals(AlgebraicModularSeries.Status.CONSTRUCTED, built.status(), built.detail());
        var coefficients = new ArrayList<>(List.of(BigInteger.ZERO));
        for (int n = 1; n < 60; n++) {
            int numerator = n == 1 ? 1 : 0;
            for (int j = 1; j < n; j++) numerator = (numerator + coefficients.get(j).intValueExact()
                    * coefficients.get(n - j).intValueExact()) % 9;
            coefficients.add(BigInteger.valueOf(numerator * 5L % 9));
        }
        assertEquals(AlgebraicModularSeries.ValidationStatus.AGREES,
                built.automaton().orElseThrow().validatePrefix(coefficients, 100_000).status());
    }

    @Test void hugeIndicesUseFiniteStateTransitionsInsteadOfPrefixMaterialization() {
        var built = AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 1, LIMITS);
        var model = built.automaton().orElseThrow();
        var power = BigInteger.ONE.shiftLeft(4096);
        assertEquals(BigInteger.ONE, model.evaluate(power.subtract(BigInteger.ONE), 1_000_000).residue().orElseThrow());
        assertEquals(BigInteger.ZERO, model.evaluate(power, 1_000_000).residue().orElseThrow());
        var exhausted = model.evaluate(power, 1);
        assertEquals(AlgebraicModularSeries.EvaluationStatus.BUDGET_EXHAUSTED, exhausted.status());
        assertTrue(exhausted.residue().isEmpty());
    }

    @Test void distinctInitialBranchesAndDegreesDroppingModuloThePrimeAreHandledExactly() {
        var twoBranches = Y.pow(2).subtract(Y).add(X);
        var lower = AlgebraicModularSeries.construct(twoBranches, BigInteger.ZERO, 3, 2, LIMITS).automaton().orElseThrow();
        var upper = AlgebraicModularSeries.construct(twoBranches, BigInteger.ONE, 3, 2, LIMITS).automaton().orElseThrow();
        var numbers = catalan(40);
        for (int n = 0; n < 40; n++) {
            var expected = n == 0 ? BigInteger.ZERO : numbers.get(n - 1).mod(BigInteger.valueOf(9));
            assertEquals(expected, lower.evaluate(BigInteger.valueOf(n), 100).residue().orElseThrow());
            var upperExpected = n == 0 ? BigInteger.ONE : expected.negate().mod(BigInteger.valueOf(9));
            assertEquals(upperExpected, upper.evaluate(BigInteger.valueOf(n), 100).residue().orElseThrow());
        }
        var droppingDegree = Y.subtract(X).subtract(Y.pow(2).multiply(Rational.of(2)));
        var built = AlgebraicModularSeries.construct(droppingDegree, BigInteger.ZERO, 2, 3, LIMITS);
        assertEquals(AlgebraicModularSeries.Status.CONSTRUCTED, built.status(), built.detail());
        for (int n = 1; n < 40; n++) {
            var expected = numbers.get(n - 1).shiftLeft(n - 1).mod(BigInteger.valueOf(8));
            assertEquals(expected, built.automaton().orElseThrow().evaluate(BigInteger.valueOf(n), 100).residue().orElseThrow());
        }
    }

    @Test void invalidBranchSingularPrimeAndInvalidPrimePowersAreRejected() {
        for (var built : List.of(
                AlgebraicModularSeries.construct(Y.pow(2).subtract(X), BigInteger.ZERO, 2, 1, LIMITS),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ZERO, 2, 1, LIMITS),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 4, 2, LIMITS),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 0, LIMITS),
                AlgebraicModularSeries.construct(Y.subtract(Polynomial.variable("z")), BigInteger.ZERO, 2, 1, LIMITS),
                AlgebraicModularSeries.construct(Y.multiply(new Rational(BigInteger.ONE, BigInteger.TWO)).subtract(X),
                        BigInteger.ZERO, 3, 1, LIMITS))) {
            assertEquals(AlgebraicModularSeries.Status.INVALID_PREREQUISITE, built.status(), built.detail());
            assertTrue(built.automaton().isEmpty());
        }
    }

    @Test void independentValidationAndEveryConstructionBudgetFailWithoutPartialAutomata() {
        var exhausted = List.of(
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 1, LIMITS.withStates(1)),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 3, LIMITS.withWork(3)),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 30, LIMITS),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 3,
                        new AlgebraicModularSeries.Limits(256, 100, 1, 1000, 100, 10_000, 4096)),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 3,
                        new AlgebraicModularSeries.Limits(256, 100, 1000, 1, 100, 10_000, 4096)),
                AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 3,
                        new AlgebraicModularSeries.Limits(256, 100, 1000, 1000, 1, 10_000, 4096)));
        for (var built : exhausted) {
            assertEquals(AlgebraicModularSeries.Status.BUDGET_EXHAUSTED, built.status(), built.detail());
            assertTrue(built.automaton().isEmpty());
        }
        var built = AlgebraicModularSeries.construct(catalanPolynomial(), BigInteger.ONE, 2, 3, LIMITS);
        var model = built.automaton().orElseThrow();
        var observed = new ArrayList<>(catalan(30));
        observed.set(29, observed.getLast().add(BigInteger.ONE));
        var validation = model.validatePrefix(observed, 100_000);
        assertEquals(AlgebraicModularSeries.ValidationStatus.INCONSISTENT, validation.status());
        assertEquals(29, validation.matchedTerms());
        assertEquals(AlgebraicModularSeries.ValidationStatus.BUDGET_EXHAUSTED, model.validatePrefix(observed, 1).status());
    }

    @Test void oversizedInputMapsAreRejectedOnlyAfterCheapTermAndChargedInspectionGuards() {
        var powers = new HashMap<String, Integer>();
        for (int i = 0; i < 100_000; i++) powers.put("z" + i, 1);
        var oversized = Polynomial.term(new Monomial(powers), Rational.ONE);
        var limits = new AlgebraicModularSeries.Limits(2, 1, 1, 1, 1, 2, 8);
        var invalid = AlgebraicModularSeries.construct(oversized, BigInteger.ZERO, 2, 1, limits);
        assertEquals(AlgebraicModularSeries.Status.INVALID_PREREQUISITE, invalid.status());
        assertEquals(2, invalid.work(), "prime-power work and one bounded term inspection are charged");
        assertTrue(invalid.automaton().isEmpty());

        var exhausted = AlgebraicModularSeries.construct(oversized, BigInteger.ZERO, 2, 1, limits.withWork(1));
        assertEquals(AlgebraicModularSeries.Status.BUDGET_EXHAUSTED, exhausted.status());
        assertEquals(1, exhausted.work(), "no term may be inspected after its work allowance is spent");
        assertTrue(exhausted.automaton().isEmpty());

        var tooManyTerms = AlgebraicModularSeries.construct(oversized.add(Y), BigInteger.ZERO, 2, 1, limits);
        assertEquals(AlgebraicModularSeries.Status.BUDGET_EXHAUSTED, tooManyTerms.status());
        assertEquals("input polynomial term bound reached", tooManyTerms.detail());
        assertEquals(1, tooManyTerms.work(), "the term-count guard precedes any variable inspection");
        assertTrue(tooManyTerms.automaton().isEmpty());
    }

    @Test void modularValuesDoNotAuthorizeUnboundedIntegerReconstruction() {
        assertEquals(BigInteger.valueOf(-3), AlgebraicModularSeries.reconstructBounded(BigInteger.valueOf(13),
                BigInteger.valueOf(16), BigInteger.valueOf(5)).orElseThrow());
        assertFalse(AlgebraicModularSeries.reconstructBounded(BigInteger.valueOf(13), BigInteger.valueOf(16), BigInteger.TEN).isPresent());
        assertFalse(AlgebraicModularSeries.reconstructBounded(BigInteger.valueOf(7), BigInteger.valueOf(16), BigInteger.valueOf(5)).isPresent());
    }
}
