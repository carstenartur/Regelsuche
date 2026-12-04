package de.regelsuche.math.algorithms.sampling;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter.Problem;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Law;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler.Weighting;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest.Monomial;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest.Rule;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SelectionAwareNullTestTest {
    private static final IterationLimits LIMITS = new IterationLimits(20_000_000, 200_000, 20_000);

    @Test void selectingTheLargestRuleChangesTheExactNullTail() {
        var law = new Law(new Problem(4, List.of(), Map.of()), Weighting.UNIFORM_FEASIBLE);
        var rules = List.of(rule(0, 1), rule(2, 3));
        var source = new SelectionAwareNullTest.Problem(law, List.of(true, true, false, false), rules);
        var result = SelectionAwareNullTest.compare(source, 32, LIMITS, () -> false);
        var certificate = result.certificate().orElseThrow();
        assertEquals(ExactRational.parse("7/16"), certificate.tailProbability());
        assertEquals(BigInteger.valueOf(16), certificate.totalMass());
        assertEquals(List.of(0), certificate.observed().maximizers());
        assertTrue(SelectionAwareNullVerifier.verify(source, certificate, 32, LIMITS, () -> false).valid());
        var naive = new SelectionAwareNullTest.Problem(law, source.observation(), List.of(rules.getFirst()));
        assertEquals(ExactRational.parse("1/4"), SelectionAwareNullTest.compare(naive, 32, LIMITS, () -> false)
            .certificate().orElseThrow().tailProbability());
        var ties = new SelectionAwareNullTest.Problem(law, List.of(true, true, true, true), rules);
        var tied = SelectionAwareNullTest.compare(ties, 32, LIMITS, () -> false).certificate().orElseThrow();
        assertEquals(List.of(0, 1), tied.observed().maximizers());
        assertEquals(certificate.tailProbability(), tied.tailProbability());
    }

    @Test void weightedLawSourceMutationsAndIncompleteTraversal() {
        var law = new Law(new Problem(1, List.of(ConditionalCountSamplerTest.factor(List.of(0), 1, 3)), Map.of()),
            Weighting.INTEGER_PRODUCT);
        var source = new SelectionAwareNullTest.Problem(law, List.of(true), List.of(rule(0)));
        var certificate = SelectionAwareNullTest.compare(source, 4, LIMITS, () -> false).certificate().orElseThrow();
        assertEquals(ExactRational.parse("3/4"), certificate.tailProbability());
        var changed = new SelectionAwareNullTest.Problem(law, List.of(false), source.rules());
        assertFalse(SelectionAwareNullVerifier.verify(changed, certificate, 4, LIMITS, () -> false).valid());
        var changedRules = new SelectionAwareNullTest.Problem(law, source.observation(), List.of(rule()));
        assertFalse(SelectionAwareNullVerifier.verify(changedRules, certificate, 4, LIMITS, () -> false).valid());
        var stopped = SelectionAwareNullTest.compare(source, 1, LIMITS, () -> false);
        assertEquals("CANDIDATE_LIMIT", stopped.reason());
        assertTrue(stopped.certificate().isEmpty());
    }

    @Test void suppliedSamplesProduceOnlyAnEmpiricalFrequency() {
        var law = new Law(new Problem(2, List.of(), Map.of()), Weighting.UNIFORM_FEASIBLE);
        var source = new SelectionAwareNullTest.Problem(law, List.of(true, false), List.of(rule(0), rule(1)));
        var sample = ConditionalCountSampler.unrank(law, BigInteger.ZERO, 16, LIMITS, () -> false).certificate().orElseThrow();
        var result = SelectionAwareNullTest.summarizeSamples(source, List.of(sample, sample), 4, LIMITS, () -> false);
        assertEquals(ExactRational.ZERO, result.tailFrequency().orElseThrow());
        assertEquals("EMPIRICAL_FREQUENCY_ONLY", result.reason());
        assertEquals(ExactRational.parse("3/4"), SelectionAwareNullTest.compare(source, 8, LIMITS, () -> false)
            .certificate().orElseThrow().tailProbability());
    }

    @Test void signedPolynomialsFixedCoordinatesAndTailMutationsAreChecked() {
        var law = new Law(new Problem(3, List.of(ConditionalCountSamplerTest.factor(List.of(0, 1), 0, 2, 1, 3)), Map.of(2, false)), Weighting.INTEGER_PRODUCT);
        var a = new Rule(List.of(new Monomial(BigInteger.TWO, List.of(0)), new Monomial(BigInteger.valueOf(-1), List.of(1))));
        var b = new Rule(List.of(new Monomial(BigInteger.ONE, List.of()), new Monomial(BigInteger.valueOf(-3), List.of(0, 1))));
        for (var observation : ConditionalCountSamplerTest.all(3)) {
            if (ConditionalCountSamplerTest.weight(law.problem(), observation).signum() == 0) continue;
            var source = new SelectionAwareNullTest.Problem(law, observation, List.of(a, b));
            var certificate = SelectionAwareNullTest.compare(source, 8, LIMITS, () -> false).certificate().orElseThrow();
            long tail = 0, total = 0;
            int threshold = polynomialMaximum(observation);
            for (var assignment : ConditionalCountSamplerTest.all(3)) {
                long mass = ConditionalCountSamplerTest.weight(law.problem(), assignment).longValueExact();
                total += mass;
                if (polynomialMaximum(assignment) >= threshold) tail += mass;
            }
            assertEquals(new ExactRational(BigInteger.valueOf(tail), BigInteger.valueOf(total)), certificate.tailProbability());
            var forged = new SelectionAwareNullTest.Certificate(source, certificate.observed(), certificate.totalMass(),
                certificate.tailMass().add(BigInteger.ONE), certificate.tailProbability(), certificate.configurationsVisited());
            assertFalse(SelectionAwareNullVerifier.verify(source, forged, 8, LIMITS, () -> false).valid());
            assertEquals(SelectionAwareNullVerifier.Status.UNAVAILABLE,
                SelectionAwareNullVerifier.verify(source, certificate, 1, LIMITS, () -> false).status());
        }
    }

    @Test void impossibleObservationsEmptyLawsAndBudgetStopsHaveNoPValue() {
        var law = new Law(new Problem(1, List.of(ConditionalCountSamplerTest.factor(List.of(0), 0, 1)), Map.of()), Weighting.UNIFORM_FEASIBLE);
        var absent = new SelectionAwareNullTest.Problem(law, List.of(false), List.of(rule(0)));
        assertEquals(SelectionAwareNullTest.Status.INVALID, SelectionAwareNullTest.compare(absent, 4, LIMITS, () -> false).status());
        var empty = new Law(new Problem(1, List.of(ConditionalCountSamplerTest.factor(List.of(0), 0, 0)), Map.of()), Weighting.UNIFORM_FEASIBLE);
        assertEquals(SelectionAwareNullTest.Status.EMPTY, SelectionAwareNullTest.compare(
            new SelectionAwareNullTest.Problem(empty, List.of(false), List.of(rule(0))), 4, LIMITS, () -> false).status());
        assertEquals("CANCELLED", SelectionAwareNullTest.compare(absent, 4, LIMITS, () -> true).reason());
        assertEquals("TERM_LIMIT", SelectionAwareNullTest.compare(absent, 4, new IterationLimits(1000, 1, 10_000), () -> false).reason());
        var huge = new Rule(List.of(new Monomial(BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS), List.of())));
        assertEquals("RUNTIME_BIT_LIMIT", SelectionAwareNullTest.compare(new SelectionAwareNullTest.Problem(law, List.of(true), List.of(huge)),
            4, LIMITS, () -> false).reason());
    }

    private static int polynomialMaximum(List<Boolean> assignment) {
        int x = assignment.get(0) ? 1 : 0, y = assignment.get(1) ? 1 : 0;
        return Math.max(2 * x - y, 1 - 3 * x * y);
    }

    private static Rule rule(Integer... variables) {
        return new Rule(List.of(new Monomial(BigInteger.ONE, List.of(variables))));
    }
}
