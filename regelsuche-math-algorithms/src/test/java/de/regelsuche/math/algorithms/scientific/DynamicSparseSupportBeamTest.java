package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DynamicSparseSupportBeamTest {
    @Test void boundedBeamRecoversAMaskedTwoTermSupportThatTheGreedyPathMisses() {
        var training = masked(96, 241);
        var budget = new EquationCandidateBudget(32, 255, 18, 24, 4, 4_000_000, 16, 0, 29_221);
        var context = new EquationCandidateContext(training, target(training), List.of(), budget);
        var limits = new DynamicSparseEquationCandidates.Limits(96, 128, 2, 0, 24, 2_000_000, 20_000_000);
        var greedy = new DynamicSparseEquationCandidates(limits).generate(context, 2_000_000);
        var beam = new DynamicSparseEquationCandidates(limits.withBeam(4, 8)).generate(context, 2_000_000);
        double before = best(greedy.proposals(), masked(128, 251));
        double after = best(beam.proposals(), masked(128, 251));
        assertTrue(before > 1e-6, Double.toString(before));
        assertTrue(after < 1e-20, Double.toString(after));
        assertTrue(beam.evidence().orElseThrow().counters().get("qrFits") > greedy.evidence().orElseThrow().counters().get("qrFits"));
        assertEquals("dynamic-sparse-beam/v1", beam.evidence().orElseThrow().implementation());
        assertTrue(beam.evidence().orElseThrow().consumedUnits() <= 2_000_000);
        assertTrue(beam.evidence().orElseThrow().counters().get("linearWork") <= limits.maxLinearWork());
    }

    @Test void beamLimitsRemainExplicitAndExhaustionUsesTheSameIndependentLedgers() {
        var data = masked(64, 257);
        var context = new EquationCandidateContext(data, target(data), List.of(), EquationCandidateBudget.standard());
        var original = DynamicSparseEquationCandidates.Limits.standard();
        assertEquals(original, original.withBeam(1, 1));
        assertThrows(IllegalArgumentException.class, () -> original.withBeam(0, 8));
        assertThrows(IllegalArgumentException.class, () -> original.withBeam(17, 8));
        assertThrows(IllegalArgumentException.class, () -> original.withBeam(4, 33));
        var limits = new DynamicSparseEquationCandidates.Limits(64, 128, 4, 2, 24, 2_000_000, 10_000).withBeam(4, 8);
        var provider = new DynamicSparseEquationCandidates(limits);
        var first = provider.generate(context, 20_000);
        var second = provider.generate(context, 20_000);
        assertEquals(first.evidence(), second.evidence());
        assertEquals(first.proposals().stream().map(ScientificFormula::expression).toList(),
                second.proposals().stream().map(ScientificFormula::expression).toList());
        assertEquals("WORK_LIMIT", first.evidence().orElseThrow().status());
        assertTrue(first.evidence().orElseThrow().counters().get("linearWork") <= 10_000);
        assertTrue(first.evidence().orElseThrow().consumedUnits() <= 20_000);
    }

    private static double[][] masked(int count, long seed) {
        var random = new Random(seed);
        var x = new double[count][3];
        for (var row : x) {
            row[0] = 4 * random.nextDouble() - 2;
            row[1] = 4 * random.nextDouble() - 2;
            row[2] = row[0] + .2 * row[1] + .04 * random.nextGaussian();
        }
        return x;
    }

    private static double[] target(double[][] x) { return Arrays.stream(x).mapToDouble(row -> .4 + row[0] + .3 * row[1]).toArray(); }

    private static double best(List<ScientificFormula> formulas, double[][] x) {
        var y = target(x);
        return formulas.stream().mapToDouble(formula -> BidirectionalEquationRun.normalizedError(
                Arrays.stream(x).mapToDouble(formula).toArray(), y)).filter(Double::isFinite).min().orElse(Double.POSITIVE_INFINITY);
    }
}
