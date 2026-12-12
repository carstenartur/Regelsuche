package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class DynamicSparseEquationCandidatesTest {
    @Test void sparseSumsUseExistingPortableTreesAndPreserveSmallResponseUnits() {
        var x = rows(96, 7, false);
        ToDoubleFunction<double[]> law = row -> 1e-8 * (.3 + 2 * Math.sin(row[0]) - .7 * Math.cos(row[1]));
        var context = context(x, law, List.of());
        var generation = new DynamicSparseEquationCandidates(limits(0)).generate(context, 2_000_000);
        assertFalse(generation.proposals().isEmpty());
        assertTrue(bestError(generation.proposals(), rows(64, 17, false), law) < 1e-20);
        for (var formula : generation.proposals()) {
            var replay = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 2);
            for (var row : x) assertEquals(formula.applyAsDouble(row), replay.applyAsDouble(row));
        }
    }

    @Test void constantSignProductsLearnRealPowersThroughTheLogarithmicDictionary() {
        var x = rows(96, 23, true);
        ToDoubleFunction<double[]> law = row -> -3 * Math.pow(row[0], 1.25) * Math.pow(row[1], -.75);
        var generation = new DynamicSparseEquationCandidates(limits(0)).generate(context(x, law, List.of()), 2_000_000);
        assertTrue(bestError(generation.proposals(), rows(64, 29, true), law) < 1e-20);
    }

    @Test void growthAddsFittingSelectedCompositionsAndRetainsFrozenDictionaryAblation() {
        var x = rows(96, 31, false);
        ToDoubleFunction<double[]> law = row -> Math.exp(.8 * Math.sin(row[0]) + .7 * Math.cos(row[1]));
        var context = context(x, law, List.of());
        var fixed = new DynamicSparseEquationCandidates(limits(0)).generate(context, 5_000_000);
        var grown = new DynamicSparseEquationCandidates(limits(2)).generate(context, 5_000_000);
        assertEquals(1L, fixed.evidence().orElseThrow().counters().get("rounds"));
        assertTrue(grown.evidence().orElseThrow().counters().get("rounds") > 1);
        assertTrue(grown.evidence().orElseThrow().counters().get("columns") > fixed.evidence().orElseThrow().counters().get("columns"));
        assertTrue(bestError(grown.proposals(), rows(64, 37, false), law)
                < bestError(fixed.proposals(), rows(64, 37, false), law));
    }

    @Test void generationAndLinearWorkStopWithinTheirIndependentAllowances() {
        var x = rows(96, 41, false);
        var context = context(x, row -> Math.exp(Math.sin(row[0]) + row[1]), List.of());
        var provider = new DynamicSparseEquationCandidates(limits(2));
        var tinyNodes = provider.generate(context, 31);
        assertEquals("WORK_LIMIT", tinyNodes.evidence().orElseThrow().status());
        assertTrue(tinyNodes.evidence().orElseThrow().consumedUnits() <= 31);
        assertTrue(tinyNodes.evidence().orElseThrow().limitReasons().contains("GENERATION_EVALUATIONS"));
        var l = limits(2);
        var tinyLinear = new DynamicSparseEquationCandidates(new DynamicSparseEquationCandidates.Limits(
                l.maxRows(), l.maxColumns(), l.maxTerms(), l.maxRounds(), l.maxProposals(), l.maxNodeEvaluations(), 100));
        var result = tinyLinear.generate(context, 10_000);
        assertEquals("WORK_LIMIT", result.evidence().orElseThrow().status());
        assertTrue(result.evidence().orElseThrow().counters().get("linearWork") <= 100);
        assertTrue(result.evidence().orElseThrow().limitReasons().contains("LINEAR_WORK"));
    }

    @Test void immutableEvidenceSurvivesReuseAndSameInputReplaysExactly() {
        var provider = new DynamicSparseEquationCandidates(limits(1));
        var firstContext = context(rows(64, 43, false), row -> Math.sin(row[0]), List.of(input(0).sin()));
        var first = provider.generate(firstContext, 100_000);
        provider.generate(context(rows(64, 47, true), row -> Math.sqrt(row[1]), List.of()), 200_000);
        var replay = provider.generate(firstContext, 100_000);
        assertEquals(first.evidence(), replay.evidence());
        assertEquals(first.proposals().stream().map(ScientificFormula::expression).toList(),
                replay.proposals().stream().map(ScientificFormula::expression).toList());
        assertThrows(UnsupportedOperationException.class, () -> first.proposals().clear());
    }

    @Test void disabledAndCancelledRunsDoNotGenerateAndInvalidLimitsAreRejected() {
        var context = context(rows(32, 53, false), row -> row[0], List.of());
        var provider = new DynamicSparseEquationCandidates(limits(2));
        assertEquals("DISABLED", provider.generate(context, 0).evidence().orElseThrow().status());
        try {
            Thread.currentThread().interrupt();
            var cancelled = provider.generate(context, 10_000);
            assertEquals("CANCELLED", cancelled.evidence().orElseThrow().status());
            assertTrue(cancelled.proposals().isEmpty());
            assertEquals(0, cancelled.evidence().orElseThrow().consumedUnits());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        assertThrows(IllegalArgumentException.class, () -> new DynamicSparseEquationCandidates.Limits(7, 16, 1, 0, 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> provider.generate(context, -1));
    }

    private static EquationCandidateContext context(double[][] x, ToDoubleFunction<double[]> law, List<ScientificFormula> seeds) {
        var budget = new EquationCandidateBudget(64, 512, 24, 32, 20, 10_000_000, 32, 4, 17);
        return new EquationCandidateContext(x, Arrays.stream(x).mapToDouble(law).toArray(), seeds, budget);
    }

    private static DynamicSparseEquationCandidates.Limits limits(int rounds) {
        return new DynamicSparseEquationCandidates.Limits(96, 256, 4, rounds, 24, 5_000_000, 20_000_000);
    }

    private static double[][] rows(int count, long seed, boolean positive) {
        var random = new Random(seed);
        var rows = new double[count][2];
        for (var row : rows) for (int column = 0; column < row.length; column++) {
            row[column] = positive ? .5 + 2.5 * random.nextDouble() : -2 + 4 * random.nextDouble();
        }
        return rows;
    }

    private static double bestError(List<ScientificFormula> formulas, double[][] rows, ToDoubleFunction<double[]> law) {
        double[] target = Arrays.stream(rows).mapToDouble(law).toArray();
        return formulas.stream().mapToDouble(formula -> BidirectionalEquationRun.normalizedError(
                Arrays.stream(rows).mapToDouble(formula).toArray(), target)).filter(Double::isFinite)
                .min().orElse(Double.POSITIVE_INFINITY);
    }
}
