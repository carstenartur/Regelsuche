package de.regelsuche.sdk.optimization.sampling;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter;
import de.regelsuche.math.algorithms.sampling.ConditionalCountSampler;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters;
import de.regelsuche.math.algorithms.sampling.SelectionAwareNullTest;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConditionalCountSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(50_000_000, 500_000, 128, 30_000);

    @Test void typedRankSampleAdaptersAndNullTestsAreReachable() {
        var bound = new ConstraintAdapters.CellBounds(0, 2);
        var source = new ConstraintAdapters.TableSource(List.of(2, 2), List.of(2, 2), List.of(List.of(bound, bound), List.of(bound, bound)));
        var encoding = ConditionalCountSdk.fixedMargins(source, BUDGET, CancellationToken.NONE).encoding().orElseThrow();
        assertTrue(ConditionalCountSdk.verifyTable(source, encoding, BUDGET, CancellationToken.NONE).valid());
        var sample = ConditionalCountSdk.sample(encoding.law(), () -> false, BUDGET, CancellationToken.NONE).certificate().orElseThrow();
        assertTrue(ConditionalCountSdk.verify(encoding.law(), sample, BUDGET, CancellationToken.NONE).valid());
        assertEquals(sample.assignment(), ConditionalCountSdk.unrank(encoding.law(), BigInteger.ZERO, BUDGET, CancellationToken.NONE)
            .certificate().orElseThrow().assignment());
        assertEquals(BigInteger.ZERO, ConditionalCountSdk.rank(encoding.law(), sample.assignment(), BUDGET, CancellationToken.NONE)
            .certificate().orElseThrow().firstRank());
        assertTrue(ConditionalCountSdk.decodeTable(encoding, sample, BUDGET, CancellationToken.NONE).verified());
        var graphSource = new ConstraintAdapters.DegreeSource(3, List.of(new ConstraintAdapters.Edge(0, 1), new ConstraintAdapters.Edge(1, 2)), List.of(1, 2, 1));
        var graph = ConditionalCountSdk.degrees(graphSource, BUDGET, CancellationToken.NONE).encoding().orElseThrow();
        assertTrue(ConditionalCountSdk.verifyDegrees(graphSource, graph, BUDGET, CancellationToken.NONE).valid());
        var law = new ConditionalCountSampler.Law(new FiniteConstraintCounter.Problem(2, List.of(), Map.of()), ConditionalCountSampler.Weighting.UNIFORM_FEASIBLE);
        var rules = List.of(new SelectionAwareNullTest.Rule(List.of(new SelectionAwareNullTest.Monomial(BigInteger.ONE, List.of(0)))),
            new SelectionAwareNullTest.Rule(List.of(new SelectionAwareNullTest.Monomial(BigInteger.ONE, List.of(1)))));
        var test = new SelectionAwareNullTest.Problem(law, List.of(true, false), rules);
        var exact = SelectionAwareNullSdk.compare(test, BUDGET, CancellationToken.NONE).certificate().orElseThrow();
        assertEquals(ExactRational.parse("3/4"), exact.tailProbability());
        assertTrue(SelectionAwareNullSdk.verify(test, exact, BUDGET, CancellationToken.NONE).valid());
        var draw = ConditionalCountSdk.sample(law, () -> false, BUDGET, CancellationToken.NONE).certificate().orElseThrow();
        assertEquals("EMPIRICAL_FREQUENCY_ONLY", SelectionAwareNullSdk.summarizeSamples(test, List.of(draw), BUDGET, CancellationToken.NONE).reason());
    }

    @Test void budgetsAndCancellationPropagate() {
        var law = new ConditionalCountSampler.Law(new FiniteConstraintCounter.Problem(2, List.of(), Map.of()), ConditionalCountSampler.Weighting.UNIFORM_FEASIBLE);
        assertEquals("CANDIDATE_LIMIT", ConditionalCountSdk.unrank(law, BigInteger.ZERO,
            new OptimizationBudget(1_000_000, 50_000, 1, 10_000), CancellationToken.NONE).reason());
        assertEquals("CANCELLED", ConditionalCountSdk.sample(law, () -> fail("Entropy must not be used"), BUDGET, () -> true).reason());
    }
}
