package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class InteractiveProviderPipelineTest {
    @Test void onlyInteractiveModePassesEarlierFittedPortableFormulasToLaterProviders() {
        for (var allocation : EquationCandidateBudget.Allocation.values()) {
            var snapshots = new ArrayList<EquationCandidateContext>();
            var fits = new ArrayList<EquationCandidateFeedback>();
            EquationCandidateProvider first = new EquationCandidateProvider() {
                @Override public String id() { return "first"; }
                @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return List.of(input(0).sin()); }
                @Override public void observe(EquationCandidateFeedback feedback) { fits.add(feedback); }
            };
            var second = provider("second", context -> { snapshots.add(context); return List.of(); });
            run(List.of(first, second), budget(allocation), new SearchDiagnostics(true));
            var received = snapshots.getFirst().seeds().stream().map(ScientificFormula::expression).toList();
            var fitted = fits.getFirst().fit().model().orElseThrow().expression();
            assertEquals(allocation == EquationCandidateBudget.Allocation.INTERACTIVE, received.contains(fitted));
            assertThrows(UnsupportedOperationException.class, () -> snapshots.getFirst().seeds().clear());
        }
    }

    @Test void unusedFittingCandidateAndGenerationSharesReachLaterStagesWithoutRestart() {
        var calls = new AtomicInteger();
        var snapshots = new ArrayList<EquationCandidateContext>();
        var generationGrants = new ArrayList<Long>();
        EquationCandidateProvider empty = new EquationCandidateProvider() {
            @Override public String id() { return "empty"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return List.of(); }
            @Override public Generation generate(EquationCandidateContext context, long assigned) {
                return new Generation(List.of(), Optional.of(new EquationGenerationEvidence(id(), "test/v1", "DONE",
                        EquationCandidateWorkBudget.GENERATION_UNIT, assigned, 2, Map.of(), Map.of(), Set.of())));
            }
        };
        EquationCandidateProvider second = new EquationCandidateProvider() {
            @Override public String id() { return "second"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return List.of(input(0).sin()); }
            @Override public Generation generate(EquationCandidateContext context, long assigned) {
                calls.incrementAndGet();
                snapshots.add(context);
                generationGrants.add(assigned);
                return new Generation(propose(context), Optional.empty());
            }
        };
        var allowance = budget(EquationCandidateBudget.Allocation.INTERACTIVE).withGenerationEvaluations(11);
        var diagnostics = new SearchDiagnostics(true);
        var x = rows();
        EquationCandidatePipeline.fitWithWork(List.of(), x, values(x), Optional.empty(),
                List.of(empty, second), allowance, diagnostics);
        assertEquals(1, calls.get());
        assertEquals(allowance.fitting(), snapshots.getFirst().budget());
        assertEquals(List.of(9L), generationGrants);
    }

    @Test void sharesDebitActualGlobalWorkAndCannotMixWithFixedReservations() {
        var global = new FormulaSearchWork(budget(EquationCandidateBudget.Allocation.INTERACTIVE)
                .allowance(5, 11).withGenerationEvaluations(13));
        var first = global.interactiveShare(2);
        assertEquals(3, first.remaining().maxCandidates());
        assertEquals(6, first.remaining().maxEvaluations());
        assertEquals(7, first.generationRemaining());
        assertTrue(first.candidate());
        assertTrue(first.evaluate(4));
        assertFalse(first.evaluate(3));
        first.generated(2);
        assertFalse(global.exhausted());
        var next = global.interactiveShare(1);
        assertEquals(4, next.remaining().maxCandidates());
        assertEquals(7, next.remaining().maxEvaluations());
        assertEquals(11, next.generationRemaining());
        assertTrue(next.evaluate(7));
        next.generated(11);
        assertEquals(11, global.evaluations());
        assertEquals(13, global.generationEvaluations());
        assertThrows(IllegalArgumentException.class, () -> next.generated(1));
        assertThrows(IllegalStateException.class, () -> global.reserve(0, 0));
        assertThrows(IllegalStateException.class, () -> next.interactiveShare(1));
        var fixed = new FormulaSearchWork(budget(EquationCandidateBudget.Allocation.FAIR));
        fixed.reserve(0, 0);
        assertThrows(IllegalStateException.class, () -> fixed.interactiveShare(1));
    }

    @Test void changingHoldoutsCannotChangeTheSharedArchiveOrWorkGrants() {
        var x = rows();
        var y = values(x);
        var changed = y.clone();
        int[][] folds = ValidationDesign.split(x);
        for (int fold = 1; fold < folds.length; fold++) for (int row : folds[fold]) changed[row] += 100 + row;
        var snapshots = new ArrayList<EquationCandidateContext>();
        var providers = List.of(provider("first", context -> List.of(input(0).sin())),
                provider("second", context -> { snapshots.add(context); return List.of(); }));
        var allowance = budget(EquationCandidateBudget.Allocation.INTERACTIVE);
        ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.standard(), providers, allowance);
        ScientificEquationSearch.discoverWithOptions(x, changed, EquationSearchOptions.standard(), providers, allowance);
        assertEquals(2, snapshots.size());
        assertEquals(snapshots.get(0).budget(), snapshots.get(1).budget());
        assertArrayEquals(snapshots.get(0).targets(), snapshots.get(1).targets());
        assertTrue(Arrays.deepEquals(snapshots.get(0).measurements(), snapshots.get(1).measurements()));
        assertEquals(snapshots.get(0).seeds().stream().map(ScientificFormula::expression).toList(),
                snapshots.get(1).seeds().stream().map(ScientificFormula::expression).toList());
    }

    @Test void archiveKeepsSmallErrorFrontAndDistinctAlternativesWithoutClaimingEquivalence() {
        var simple = input(0);
        var medium = simple.sin();
        var deep = medium.exp();
        var archive = FittingFormulaArchive.select(List.of(
                new FittingFormulaArchive.Entry(deep, .01), new FittingFormulaArchive.Entry(medium, .1),
                new FittingFormulaArchive.Entry(simple, .2), new FittingFormulaArchive.Entry(simple, .3),
                new FittingFormulaArchive.Entry(medium.cos(), .2)), 3);
        assertEquals(List.of(simple, medium, deep), archive.stream().map(FittingFormulaArchive.Entry::formula).toList());
        assertEquals(3, FittingFormulaArchive.seeds(archive, List.of(simple, deep), 3).size());
    }

    @Test void overflowingFrontPreservesTheBestErrorAndBothSizeExtremesWhenPossible() {
        var entries = new ArrayList<FittingFormulaArchive.Entry>();
        var formula = input(0);
        for (int index = 0; index < 8; index++) {
            entries.add(new FittingFormulaArchive.Entry(formula, Math.pow(.1, index)));
            formula = formula.sin();
        }
        assertEquals(List.of(entries.getLast()), FittingFormulaArchive.select(entries, 1));
        assertEquals(List.of(entries.getFirst(), entries.get(3), entries.getLast()), FittingFormulaArchive.select(entries, 3));
        assertTrue(FittingFormulaArchive.select(entries, 0).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> FittingFormulaArchive.select(entries, -1));
    }

    @Test void failedProviderKeepsRemainingGrantAndCancellationStillStopsLaterStages() {
        var snapshots = new ArrayList<EquationCandidateContext>();
        var broken = provider("broken", context -> { throw new IllegalStateException("private secret"); });
        var observing = provider("observing", context -> { snapshots.add(context); return List.of(input(0).sin()); });
        var diagnostics = new SearchDiagnostics(true);
        var result = run(List.of(broken, observing), budget(EquationCandidateBudget.Allocation.INTERACTIVE), diagnostics);
        assertEquals(budget(EquationCandidateBudget.Allocation.INTERACTIVE), snapshots.getFirst().budget());
        assertFalse(diagnostics.snapshot(result.termination()).toString().contains("private secret"));
        snapshots.clear();
        var cancelled = provider("cancelled", context -> { Thread.currentThread().interrupt(); return List.of(); });
        try {
            result = run(List.of(cancelled, observing), budget(EquationCandidateBudget.Allocation.INTERACTIVE), new SearchDiagnostics(true));
            assertTrue(snapshots.isEmpty());
            assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, result.termination());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    private static EquationCandidateProvider provider(String name, Function<EquationCandidateContext, List<ScientificFormula>> proposals) {
        return new EquationCandidateProvider() {
            @Override public String id() { return name; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return proposals.apply(context); }
        };
    }

    private static EquationCandidateBudget budget(EquationCandidateBudget.Allocation allocation) {
        return new EquationCandidateBudget(12, 63, 12, 12, 4, 100_000, 12, 2, 31, allocation);
    }

    private static EquationCandidatePipeline.Result run(List<EquationCandidateProvider> providers,
            EquationCandidateBudget budget, SearchDiagnostics diagnostics) {
        var x = rows();
        return EquationCandidatePipeline.fit(List.of(), x, values(x), Optional.empty(), providers, budget, diagnostics);
    }

    private static double[][] rows() {
        var x = new double[64][1];
        for (int i = 0; i < x.length; i++) x[i][0] = -1.5 + 3.0 * i / (x.length - 1);
        return x;
    }

    private static double[] values(double[][] rows) {
        return Arrays.stream(rows).mapToDouble(row -> 2 + 3 * Math.sin(row[0])).toArray();
    }
}
