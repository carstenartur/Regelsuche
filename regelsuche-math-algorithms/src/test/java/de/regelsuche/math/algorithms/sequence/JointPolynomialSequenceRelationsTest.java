package de.regelsuche.math.algorithms.sequence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class JointPolynomialSequenceRelationsTest {
    private static final JointPolynomialSequenceRelations.Limits LIMITS = JointPolynomialSequenceRelations.Limits.standard();
    private static final SequenceGenerators.Limits SINGLE = new SequenceGenerators.Limits(2_000_000, 4096, 4).withPolynomialRelations();

    private static PolynomialSequenceRelations.Monomial term(Integer... factors) {
        return new PolynomialSequenceRelations.Monomial(List.of(factors));
    }

    private static PolynomialSequenceRelations.Relation quadratic(long b, long c) {
        if (b == 0) return new PolynomialSequenceRelations.Relation(List.of(term(0, 0), term()),
                List.of(BigInteger.ONE, BigInteger.valueOf(c)));
        return new PolynomialSequenceRelations.Relation(List.of(term(0, 0), term(0), term()),
                List.of(BigInteger.ONE, BigInteger.valueOf(b), BigInteger.valueOf(c)));
    }

    @Test void simultaneousConstraintsResolveTwoIndividuallyAmbiguousRelations() {
        var plusOrMinusTwo = quadratic(0, -4);
        var twoOrThree = quadratic(-5, 6);
        assertTrue(plusOrMinusTwo.predict(0, List.of(), new GeneratorBudget(SINGLE)).isEmpty());
        assertTrue(twoOrThree.predict(0, List.of(), new GeneratorBudget(SINGLE)).isEmpty());
        var system = new JointPolynomialSequenceRelations.System(List.of(plusOrMinusTwo, twoOrThree));
        var result = JointPolynomialSequenceRelations.forecast(system, -13, List.of(), 3, LIMITS);
        assertEquals(JointPolynomialSequenceRelations.Status.UNIQUE, result.status());
        assertEquals(List.of(BigInteger.TWO, BigInteger.TWO, BigInteger.TWO), result.values());
        assertTrue(result.work() <= LIMITS.maximumWork());
    }

    @Test void ambiguousContradictoryNonintegralAndVacuousSystemsRemainDistinct() {
        var square = quadratic(0, -4);
        var ambiguous = new JointPolynomialSequenceRelations.System(List.of(square, square));
        assertEquals(JointPolynomialSequenceRelations.Status.AMBIGUOUS,
                JointPolynomialSequenceRelations.forecast(ambiguous, 0, List.of(), 1, LIMITS).status());
        var incompatible = new JointPolynomialSequenceRelations.System(List.of(square, quadratic(0, -9)));
        assertEquals(JointPolynomialSequenceRelations.Status.INCONSISTENT,
                JointPolynomialSequenceRelations.forecast(incompatible, 0, List.of(), 1, LIMITS).status());
        var noRealRoot = new JointPolynomialSequenceRelations.System(List.of(quadratic(0, 1)));
        assertEquals(JointPolynomialSequenceRelations.Status.INCONSISTENT,
                JointPolynomialSequenceRelations.forecast(noRealRoot, 0, List.of(), 1, LIMITS).status());
        var nonintegral = new PolynomialSequenceRelations.Relation(List.of(term(0), term()), List.of(BigInteger.TWO, BigInteger.ONE));
        assertEquals(JointPolynomialSequenceRelations.Status.INCONSISTENT,
                JointPolynomialSequenceRelations.forecast(new JointPolynomialSequenceRelations.System(List.of(nonintegral)),
                        0, List.of(), 1, LIMITS).status());
        var vacuous = new PolynomialSequenceRelations.Relation(List.of(term(0, 1), term(1)),
                List.of(BigInteger.ONE, BigInteger.ONE.negate()));
        assertEquals(JointPolynomialSequenceRelations.Status.AMBIGUOUS,
                JointPolynomialSequenceRelations.forecast(new JointPolynomialSequenceRelations.System(List.of(vacuous)),
                        0, List.of(BigInteger.ZERO), 1, LIMITS).status());
    }

    @Test void laterReservedContradictionIsReportedEvenWhenEarlierTermsWereAmbiguous() {
        var system = new JointPolynomialSequenceRelations.System(List.of(quadratic(0, -4)));
        var reserved = List.of(BigInteger.TWO, BigInteger.TWO.negate(), BigInteger.TWO, BigInteger.valueOf(3));
        var result = JointPolynomialSequenceRelations.validateAndForecast(system, 40, List.of(), reserved, 1, LIMITS);
        assertEquals(JointPolynomialSequenceRelations.Status.INCONSISTENT, result.status());
        assertTrue(result.detail().contains("43"));
        assertTrue(result.values().isEmpty());
    }

    private static List<BigInteger> alternatingRamp(int count) {
        var terms = new ArrayList<BigInteger>();
        for (int n = 0; n < count; n++) terms.add(BigInteger.valueOf((n % 2 == 0 ? 1L : -1L) * (n + 1)));
        return terms;
    }

    @Test void adaptiveFitRetainsAmbiguousRelationsAndSealsFittingBeforeReservedData() {
        var values = alternatingRamp(40);
        var limits = new JointPolynomialSequenceRelations.Limits(1, 2, 256, 64, 2_000_000, 4096);
        var fitted = JointPolynomialSequenceRelations.discover(0, values.subList(0, 25), values.subList(25, 30), 10, limits);
        assertEquals(JointPolynomialSequenceRelations.FitStatus.FITTED, fitted.fit().status());
        assertEquals(JointPolynomialSequenceRelations.Status.UNIQUE, fitted.continuation().status());
        assertEquals(values.subList(30, 40), fitted.continuation().values());
        assertTrue(fitted.fit().system().orElseThrow().relations().stream().anyMatch(relation ->
                relation.predict(25, values.subList(0, 25), new GeneratorBudget(SINGLE)).isEmpty()));
        var corrupted = new ArrayList<>(values.subList(25, 30));
        corrupted.set(4, corrupted.getLast().add(BigInteger.ONE));
        var rejected = JointPolynomialSequenceRelations.discover(0, values.subList(0, 25), corrupted, 10, limits);
        assertEquals(fitted.fit(), rejected.fit());
        assertEquals(JointPolynomialSequenceRelations.Status.INCONSISTENT, rejected.continuation().status());
        assertTrue(fitted.fit().exploredMonomials() < limits.maximumMonomials());
    }

    @Test void budgetsRejectPartialSystemsAndPartialForecasts() {
        var values = alternatingRamp(30);
        for (var limits : List.of(LIMITS.withWork(1),
                new JointPolynomialSequenceRelations.Limits(1, 2, 1, 64, 2_000_000, 4096),
                new JointPolynomialSequenceRelations.Limits(1, 2, 256, 64, 2_000_000, 8))) {
            var input = limits.maximumBits() == 8 ? values.stream().map(v -> v.shiftLeft(10)).toList() : values;
            var result = JointPolynomialSequenceRelations.fit(0, input, limits);
            assertEquals(JointPolynomialSequenceRelations.FitStatus.BUDGET_EXHAUSTED, result.status());
            assertTrue(result.system().isEmpty());
            assertTrue(result.work() <= limits.maximumWork());
        }
        var system = new JointPolynomialSequenceRelations.System(List.of(quadratic(0, -4), quadratic(-5, 6)));
        var result = JointPolynomialSequenceRelations.forecast(system, 0, List.of(), 3, LIMITS.withWork(10));
        assertEquals(JointPolynomialSequenceRelations.Status.BUDGET_EXHAUSTED, result.status());
        assertTrue(result.values().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> JointPolynomialSequenceRelations.fit(0, List.of(), LIMITS));
    }

    @Test void matchedWorkCeilingComparisonIncludesUnrelatedControls() {
        var panel = new ArrayList<List<BigInteger>>();
        panel.add(alternatingRamp(40));
        panel.add(PolynomialSequenceRelationsTest.somosFive(40));
        var cubic = new ArrayList<>(List.of(BigInteger.ONE));
        while (cubic.size() < 40) cubic.add(cubic.getLast().multiply(BigInteger.TWO).add(BigInteger.valueOf(cubic.size()).pow(3)));
        panel.add(cubic);
        var random = new Random(0x4a4f494e54L);
        for (int control = 0; control < 3; control++) {
            var values = new ArrayList<BigInteger>();
            for (int n = 0; n < 40; n++) values.add(BigInteger.valueOf(random.nextInt(2_000_001) - 1_000_000));
            panel.add(values);
        }
        int jointCorrect = 0;
        int singleCorrect = 0;
        for (int row = 0; row < panel.size(); row++) {
            var values = panel.get(row);
            var joint = JointPolynomialSequenceRelations.discover(0, values.subList(0, 25), values.subList(25, 30),
                    10, LIMITS.withWork(2_000_000));
            var single = singleRelationBaseline(values);
            boolean jointHit = joint.continuation().values().equals(values.subList(30, 40));
            boolean singleHit = single.values().equals(values.subList(30, 40));
            if (jointHit) jointCorrect++;
            if (singleHit) singleCorrect++;
            if (row >= 3) {
                assertFalse(jointHit);
                assertFalse(singleHit);
                assertTrue(joint.continuation().values().isEmpty());
                assertTrue(single.values().isEmpty());
            }
            java.lang.System.out.printf("joint-panel row=%d joint=%s jointWork=%d single=%s singleWork=%d jointHit=%s singleHit=%s%n",
                    row, joint.continuation().status(), joint.fit().work() + joint.continuation().work(), single.status(), single.work(), jointHit, singleHit);
        }
        assertEquals(3, jointCorrect);
        assertEquals(3, singleCorrect);
    }

    private record SingleResult(SequenceGenerators.Status status, List<BigInteger> values, long work) {}

    /** Existing candidate provider, same split and one shared cap including every confirmation/forecast. */
    private static SingleResult singleRelationBaseline(List<BigInteger> values) {
        var budget = new GeneratorBudget(SINGLE);
        List<BigInteger> prediction = List.of();
        try {
            budget.buffer(30);
            for (var value : values.subList(0, 30)) budget.check(value);
            var candidates = PolynomialSequenceRelations.learn(0, values.subList(0, 25), SINGLE, budget);
            for (var candidate : candidates) {
                var reserved = candidate.generate(25, 5, values.get(24), budget);
                if (!reserved.equals(values.subList(25, 30))) continue;
                var forecast = candidate.generate(30, 10, values.get(29), budget);
                if (forecast.size() != 10) continue;
                if (!prediction.isEmpty() && !prediction.equals(forecast)) {
                    return new SingleResult(SequenceGenerators.Status.NO_MATCH, List.of(), budget.used());
                }
                prediction = forecast;
            }
            return new SingleResult(prediction.isEmpty() ? SequenceGenerators.Status.NO_MATCH : SequenceGenerators.Status.FOUND,
                    prediction, budget.used());
        } catch (GeneratorBudget.LimitReached exhausted) {
            return new SingleResult(SequenceGenerators.Status.LIMIT_REACHED, List.of(), budget.used());
        }
    }
}
