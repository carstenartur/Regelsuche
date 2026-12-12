package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class KnotInteractionCandidatesTest {
    @Test void productsWithUnknownKnotsAreDiscoveredWithoutTruthSeeds() {
        var x = inputs(160, 2, 71011);
        for (boolean positive : new boolean[]{true, false}) {
            var y = Arrays.stream(x).mapToDouble(row -> truth(row, positive)).toArray();
            var budget = budget(24);
            var result = new KnotInteractionCandidates().analyze(new EquationCandidateContext(x, y, List.of(), budget));
            assertFalse(result.proposals().isEmpty());
            double best = Double.POSITIVE_INFINITY;
            var external = inputs(256, 2, 71029);
            for (var row : external) for (int j = 0; j < row.length; j++) row[j] *= 1.5;
            for (var proposal : result.proposals()) {
                var fitted = ScientificFormulaFit.fit(proposal, x, y, budget);
                if (fitted.model().isEmpty()) continue;
                double error = 0;
                for (var row : external) error = Math.max(error, Math.abs(fitted.model().orElseThrow().predict(row) - truth(row, positive)));
                best = Math.min(best, error);
            }
            assertTrue(best < 1e-4, "external product error, positive=" + positive + ": " + best);
            assertTrue(result.preprocessingWork() <= KnotInteractionCandidates.Limits.standard().maxPreprocessingWork());
            assertTrue(result.screenedProducts() > 0);
        }
    }

    @Test void limitsAndCancellationStopBeforeUnboundedGeneration() {
        var x = inputs(64, 2, 71041);
        var context = new EquationCandidateContext(x, Arrays.stream(x).mapToDouble(r -> truth(r, true)).toArray(), List.of(), budget(24));
        var empty = new KnotInteractionCandidates(new KnotInteractionCandidates.Limits(6, 4, 8, 8, 0)).analyze(context);
        assertEquals(0, empty.preprocessingWork());
        assertEquals(0, empty.screenedProducts());
        assertEquals(0, empty.qrFits());
        assertEquals(KnotInteractionCandidates.Termination.WORK_LIMIT, empty.termination());
        Thread.currentThread().interrupt();
        try {
            var cancelled = new KnotInteractionCandidates().analyze(context);
            assertEquals(KnotInteractionCandidates.Termination.CANCELLED, cancelled.termination());
            assertEquals(0, cancelled.preprocessingWork());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        assertThrows(IllegalArgumentException.class, () -> new KnotInteractionCandidates.Limits(25, 1, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new KnotInteractionCandidates.Limits(1, 5, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new KnotInteractionCandidates.Limits(1, 1, 33, 1, 0));
    }

    @Test void infeasibleStructureAndConstantAxesDoNotStartQrFits() {
        var x = inputs(64, 2, 71053);
        var y = Arrays.stream(x).mapToDouble(r -> truth(r, true)).toArray();
        var impossible = new KnotInteractionCandidates().analyze(new EquationCandidateContext(x, y, List.of(), budget(2)));
        assertTrue(impossible.proposals().isEmpty());
        assertEquals(0, impossible.qrFits());
        for (var row : x) row[1] = 4;
        var constant = new KnotInteractionCandidates().analyze(new EquationCandidateContext(x, y, List.of(), budget(24)));
        assertTrue(constant.proposals().isEmpty());
        assertEquals(0, constant.qrFits());
        var oneAxis = new KnotInteractionCandidates().analyze(new EquationCandidateContext(inputs(64, 1, 19), y, List.of(), budget(24)));
        assertEquals(KnotInteractionCandidates.Termination.INSUFFICIENT_DATA, oneAxis.termination());
    }

    @Test void invocationsAreDeterministicPortableAndDoNotModifyInputs() {
        var x = inputs(64, 2, 71081);
        var y = Arrays.stream(x).mapToDouble(r -> truth(r, false)).toArray();
        double before = x[0][0], firstY = y[0];
        var provider = new KnotInteractionCandidates();
        var context = new EquationCandidateContext(x, y, List.of(), budget(24));
        var first = provider.analyze(context);
        var second = provider.analyze(context);
        assertEquals(first.proposals().stream().map(ScientificFormula::expression).toList(),
                second.proposals().stream().map(ScientificFormula::expression).toList());
        assertEquals(first.preprocessingWork(), second.preprocessingWork());
        assertEquals(first.screenedProducts(), second.screenedProducts());
        assertEquals(first.qrFits(), second.qrFits());
        assertEquals(first.termination(), second.termination());
        assertEquals(before, x[0][0]);
        assertEquals(firstY, y[0]);
        assertThrows(UnsupportedOperationException.class, () -> first.proposals().clear());
        for (var proposal : first.proposals()) {
            assertTrue(ScientificFormulaFit.assessStructure(proposal, 2, x.length, context.budget()).eligible());
            var restored = ScientificFormula.fromPortableTree(proposal.portableTree().orElseThrow(), 2);
            for (var row : x) assertEquals(proposal.applyAsDouble(row), restored.applyAsDouble(row));
        }
    }

    @Test void incompleteScreeningDoesNotFavorTheFirstInputAxis() {
        var x = inputs(128, 8, 71101);
        var y = Arrays.stream(x).mapToDouble(r -> truth(new double[]{r[6], r[7]}, true)).toArray();
        var result = new KnotInteractionCandidates(new KnotInteractionCandidates.Limits(6, 4, 8, 8, 250_000))
                .analyze(new EquationCandidateContext(x, y, List.of(), budget(32)));
        assertEquals(KnotInteractionCandidates.Termination.WORK_LIMIT, result.termination());
        assertTrue(result.proposals().isEmpty());
        assertTrue(result.preprocessingWork() <= 250_000);
    }

    @Test void infeasibleAstPreflightIsChargedBeforeThePairScan() {
        var x = inputs(128, 8, 71117);
        var y = Arrays.stream(x).mapToDouble(r -> r[0] * r[7]).toArray();
        long dictionaryWork = 128L * 8 * (16 + 24 * 6);
        var tiny = new EquationCandidateBudget(8, 5, 2, 2, 0, 1000, 1, 0, 1);
        var result = new KnotInteractionCandidates(new KnotInteractionCandidates.Limits(6, 4, 8, 8, dictionaryWork + 1))
                .analyze(new EquationCandidateContext(x, y, List.of(), tiny));
        assertEquals(KnotInteractionCandidates.Termination.WORK_LIMIT, result.termination());
        assertEquals(dictionaryWork, result.preprocessingWork());
        assertEquals(0, result.screenedProducts());
        assertEquals(0, result.qrFits());
        assertTrue(result.proposals().isEmpty());
    }

    private static double truth(double[] row, boolean positive) {
        double a = row[0] + .29, b = row[1] - .41;
        return .3 + .2 * row[0] - .1 * row[1] + 1.7 * (positive ? Math.max(0, a) * Math.max(0, b) : Math.abs(a) * Math.abs(b));
    }
    private static EquationCandidateBudget budget(int parameters) {
        return new EquationCandidateBudget(768, 127, 24, parameters, 40, 20_000_000, 32, 6, 4721);
    }
    private static double[][] inputs(int rows, int dimensions, long seed) {
        var random = new SplittableRandom(seed);
        var result = new double[rows][dimensions];
        for (var row : result) for (int j = 0; j < dimensions; j++) row[j] = random.nextDouble(-1.5, 1.5);
        return result;
    }
}
