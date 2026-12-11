package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class PolynomialModulationCandidatesTest {
    static EquationCandidateBudget budget() {
        return new EquationCandidateBudget(96, 512, 24, 32, 24, 30_000_000, 16, 0, 4721);
    }

    @Test void learnsCubicPhaseFromActualIrregularCoordinates() {
        var law = (DoubleUnaryOperator) t -> .3 + .2 * t + Math.cos(16 * t + 2.7 * t * t * t + .7);
        var context = context(law, 11, 0, 1);
        var provider = new PolynomialModulationCandidates();
        var result = provider.search(context);
        assertFalse(result.candidates().isEmpty(), result.diagnostics().toString());
        double best = result.candidates().stream().mapToDouble(c -> error(c.formula(), law, 0, 1)).min().orElseThrow();
        assertTrue(best < 1e-6, "error=" + best + " " + result.diagnostics());
        var proposal = result.candidates().getFirst().formula();
        var fitted = ScientificFormulaFit.fit(proposal, context.measurements(), context.targets(), budget());
        assertTrue(fitted.model().isPresent(), fitted.toString());
        assertTrue(error(fitted.model().orElseThrow().formula().orElseThrow(), law, 0, 1) < 1e-6);
    }

    @Test void fitsAnAffineEnvelopeAlongsideCubicPhase() {
        var law = (DoubleUnaryOperator) t -> -.2 + .1 * t + (1 + .4 * t) * Math.cos(15 * t - 2 * t * t + 2 * t * t * t - .4);
        var result = new PolynomialModulationCandidates().search(context(law, 83, 0, 1));
        double best = result.candidates().stream().mapToDouble(c -> error(c.formula(), law, 0, 1)).min().orElseThrow();
        assertTrue(best < 1e-5, "error=" + best + " " + result.diagnostics());
    }

    @Test void preservesOriginAndUnitsAndIsDeterministic() {
        var law = (DoubleUnaryOperator) t -> .2 + Math.cos(14 * t + 2 * t * t * t + .3);
        var context = context(law, 113, 1000, .02);
        var provider = new PolynomialModulationCandidates();
        var first = provider.search(context);
        var second = provider.search(context);
        assertEquals(first.diagnostics(), second.diagnostics());
        assertEquals(first.proposals().stream().map(ScientificFormula::expression).toList(),
                second.proposals().stream().map(ScientificFormula::expression).toList());
        double best = first.candidates().stream().mapToDouble(c -> error(c.formula(), law, 1000, .02)).min().orElseThrow();
        assertTrue(best < 1e-5, "error=" + best);
    }

    @Test void boundsWorkAndHonorsCancellation() {
        var law = (DoubleUnaryOperator) t -> Math.cos(18 * t + t * t * t);
        var context = context(law, 19, 0, 1);
        var tiny = new PolynomialModulationCandidates(new PolynomialModulationCandidates.Limits(512, 4, 2, 2, 9, 128, 24, 24, 8, 100));
        var result = tiny.search(context);
        assertTrue(result.diagnostics().workUnits() <= 100);
        assertEquals(PolynomialModulationCandidates.Termination.WORK_LIMIT, result.diagnostics().termination());
        Thread.currentThread().interrupt();
        try {
            var cancelled = new PolynomialModulationCandidates().search(context);
            assertEquals(PolynomialModulationCandidates.Termination.CANCELLED, cancelled.diagnostics().termination());
            assertEquals(0, cancelled.diagnostics().workUnits());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    @Test void rejectsMultipleColumnsDuplicatesAndGroupedCallsBeforeFitting() {
        var graph = context(t -> Math.cos(17 * t), 31, 0, 1);
        double[][] duplicates = graph.measurements();
        duplicates[1][0] = duplicates[0][0];
        var provider = new PolynomialModulationCandidates();
        assertEquals(PolynomialModulationCandidates.Termination.INVALID_GRAPH, provider.search(new EquationCandidateContext(duplicates, graph.targets(), List.of(), budget())).diagnostics().termination());
        assertTrue(provider.requiresSingleSeries());
        double[][] multiple = new double[graph.observationCount()][2];
        for (int i = 0; i < multiple.length; i++) { multiple[i][0] = i; multiple[i][1] = -i; }
        assertEquals(PolynomialModulationCandidates.Termination.INVALID_GRAPH, provider.search(new EquationCandidateContext(multiple, graph.targets(), List.of(), budget())).diagnostics().termination());
    }

    @Test void emittedFormulasRoundTripThroughThePortableTree() {
        var law = (DoubleUnaryOperator) t -> .4 + (1 + .2 * t) * Math.cos(14 * t + 2 * t * t * t);
        var result = new PolynomialModulationCandidates().search(context(law, 53, 0, 1));
        assertFalse(result.proposals().isEmpty());
        for (var formula : result.proposals()) {
            var restored = ScientificFormula.fromPortableTree(formula.portableTree().orElseThrow(), 1);
            for (double t : new double[]{-1.3, -.7, 0, .8, 1.3}) {
                assertEquals(formula.applyAsDouble(new double[]{t}), restored.applyAsDouble(new double[]{t}));
            }
        }
    }

    @Test void disabledAndRowLimitsReturnBeforeNumericalFits() {
        var context = context(t -> Math.cos(17 * t), 71, 0, 1);
        var rowLimited = new PolynomialModulationCandidates(new PolynomialModulationCandidates.Limits(64, 4, 2, 2, 9, 128, 24, 24, 8, 300_000_000));
        var rows = rowLimited.search(context);
        assertEquals(PolynomialModulationCandidates.Termination.ROW_LIMIT, rows.diagnostics().termination());
        assertEquals(0, rows.diagnostics().linearSystems());
        var disabled = new PolynomialModulationCandidates(new PolynomialModulationCandidates.Limits(512, 4, 2, 2, 9, 128, 0, 24, 8, 300_000_000)).search(context);
        assertEquals(PolynomialModulationCandidates.Termination.DISABLED, disabled.diagnostics().termination());
        assertEquals(0, disabled.diagnostics().workUnits());
    }

    @Test void jointlyRefinesTwoPolynomialPhasesAndChecksInteriorFrequencyMinima() {
        double[] z = new double[128], y = new double[128];
        for (int i = 0; i < z.length; i++) {
            z[i] = -1 + 2.0 * i / (z.length - 1);
            y[i] = .2 + Math.cos(9 * z[i] + .4 * Math.pow(z[i], 3))
                    + .6 * Math.cos(22 * z[i] - .8 * z[i] * z[i]);
        }
        var fitted = PolynomialModulationFit.refine(z, y, new double[][]{{9.1, 0, .2}, {21.5, -.4}},
                0, 24, 50, new ModulationWork(100_000_000));
        assertTrue(fitted.fit().sse() < 1e-16, "sse=" + fitted.fit().sse());
        // This cubic phase has a frequency minimum between the old 1/16 grid points.
        assertFalse(PolynomialModulationFit.resolved(new double[][]{{1.56 + 150 * .137 * .137, -20.55, 50}}, 200));
    }

    @Test void partialRankingReservationNeverExceedsTheProposalLimit() {
        var law = (DoubleUnaryOperator) t -> .3 + .2 * t + Math.cos(16 * t + 2.7 * t * t * t + .7);
        var context = context(law, 11, 0, 1);
        var precise = new PolynomialModulationCandidates(new PolynomialModulationCandidates.Limits(512, 4, 0, 1, 9, 128, 2, 24, 1, 7_108_299));
        var partial = precise.search(context);
        assertEquals(PolynomialModulationCandidates.Termination.WORK_LIMIT, partial.diagnostics().termination());
        assertTrue(partial.candidates().size() <= 1, partial.diagnostics().toString());
        var full = new PolynomialModulationCandidates(new PolynomialModulationCandidates.Limits(512, 4, 0, 1, 9, 128, 2, 24, 1, 300_000_000)).search(context);
        assertEquals(1, full.candidates().size());
        var finalReservation = new PolynomialModulationCandidates(new PolynomialModulationCandidates.Limits(512, 4, 0, 1,
                9, 128, 2, 24, 1, full.diagnostics().workUnits() - 1)).search(context);
        assertEquals(PolynomialModulationCandidates.Termination.WORK_LIMIT, finalReservation.diagnostics().termination());
        assertEquals(1, finalReservation.candidates().size());
    }

    @Test void infeasibleParameterCountsCannotDisplaceAnAvailableFeasibleProposal() {
        var law = (DoubleUnaryOperator) t -> .3 + .2 * t + Math.cos(16 * t + 2.7 * t * t * t + .7);
        var original = context(law, 11, 0, 1);
        var tenParameters = new EquationCandidateBudget(1, 512, 24, 10, 24, 30_000_000, 16, 0, 4721);
        var restricted = new EquationCandidateContext(original.measurements(), original.targets(), List.of(), tenParameters);
        var result = new PolynomialModulationCandidates().search(restricted);
        assertEquals(1, result.candidates().size());
        var fitted = ScientificFormulaFit.fit(result.candidates().getFirst().formula(), restricted.measurements(), restricted.targets(), tenParameters);
        assertTrue(fitted.model().isPresent(), fitted.toString());
        assertTrue(fitted.parameterCount() <= 10);
        assertTrue(fitted.fittingNmse() < 1e-20);
        assertTrue(result.diagnostics().proposalsRejected() > 0);
        var twoParameters = new EquationCandidateBudget(8, 512, 24, 2, 24, 30_000_000, 16, 0, 4721);
        var impossible = new PolynomialModulationCandidates().search(new EquationCandidateContext(
                original.measurements(), original.targets(), List.of(), twoParameters));
        assertTrue(impossible.candidates().isEmpty());
        assertTrue(impossible.diagnostics().proposalsRejected() > 0);
    }

    static EquationCandidateContext context(DoubleUnaryOperator law, long seed, double origin, double scale) {
        Random random = new Random(seed);
        double[][] x = new double[192][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            double t = i == 0 ? -1 : i == 1 ? 1 : 2 * random.nextDouble() - 1;
            x[i][0] = origin + scale * t;
            y[i] = law.applyAsDouble(t);
        }
        return new EquationCandidateContext(x, y, List.of(), budget());
    }

    static double error(ScientificFormula formula, DoubleUnaryOperator law, double origin, double scale) {
        double sum = 0;
        for (int i = 0; i < 128; i++) {
            double t = 1 + .35 * i / 127;
            double difference = law.applyAsDouble(t) - formula.applyAsDouble(new double[]{origin + scale * t});
            sum += difference * difference;
        }
        return sum / 128;
    }
}
