package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BidirectionalInvocationEvidenceTest {
    @Test void legacyProposeCallbackRemainsSupportedAndExplicitlyUnmetered() {
        var x = BidirectionalEquationCandidatesTest.rows(32, 1, 84);
        var provider = new EquationCandidateProvider() {
            @Override public String id() { return "legacy"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                return List.of(ScientificFormula.input(0));
            }
        };
        var run = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateBudget.standard().withGenerationEvaluations(10));
        assertTrue(run.evidence().generations().isEmpty());
        var work = run.evidence().optionalWork().orElseThrow();
        assertEquals(0, work.generationEvaluations());
        assertEquals(1, work.candidates());
        assertTrue(work.fittingEvaluations() > 0);
        assertTrue(run.result().ranked().stream().anyMatch(r -> r.model().family().equals("provider_legacy")));
    }

    @Test void indexKeepsTheOriginalEightTermsAndCountsOnlyActuallyRejectedBucketInsertions() {
        var index = new BidirectionalEquationIndex();
        double[] values = {1, 2, 3, 4};
        var direction = BidirectionalEquationIndex.direction(values);
        var retained = new ArrayList<BidirectionalEquationIndex.Term>();
        for (int i = 0; i < 8; i++) {
            var term = new BidirectionalEquationIndex.Term(ScientificFormula.literal(i), values, direction);
            retained.add(term);
            index.add(term);
        }
        assertEquals(8, BidirectionalEquationIndex.MAX_BUCKET_TERMS);
        assertEquals(retained, index.matches(direction));
        assertEquals(0, index.bucketDrops());
        index.add(new BidirectionalEquationIndex.Term(ScientificFormula.literal(9), values, direction));
        assertEquals(retained, index.matches(direction));
        assertEquals(6, index.bucketDrops(), "one rejected insertion for each of three resolutions and two shifts");
        assertEquals(0, new BidirectionalEquationIndex().bucketDrops());
    }

    @Test void saturatedSemanticIndexRetainsItsCapAndDroppedBucketEntries() {
        var x = new double[32][1];
        for (int i = 0; i < x.length; i++) x[i][0] = .5 + i / 32.;
        var seeds = new ArrayList<ScientificFormula>();
        for (int i = 1; i <= 12; i++) seeds.add(ScientificFormula.input(0).add(ScientificFormula.literal(i)));
        var provider = new BidirectionalEquationCandidates(
                new BidirectionalEquationCandidates.Limits(32, 512, 512, 0, 4096, 32, 1_000_000));
        var result = provider.generate(new EquationCandidateContext(x, targets(x), seeds, EquationCandidateBudget.standard()));
        var evidence = result.evidence().orElseThrow();
        assertTrue(evidence.limitReasons().contains("INDEX_BUCKET"));
        assertEquals(8L, evidence.limits().get("maxIndexBucketTerms"));
        assertTrue(evidence.counters().get("indexBucketDrops") > 0);
        assertEquals("WORK_LIMIT", evidence.status());
        assertFalse(evidence.limitReasons().contains("FORWARD_FRONTIER"));
        assertFalse(evidence.limitReasons().contains("GENERATION_EVALUATIONS"));
        assertFalse(result.proposals().isEmpty());
        var next = provider.generate(new EquationCandidateContext(x, new double[x.length], List.of(), EquationCandidateBudget.standard()));
        assertEquals(0L, next.evidence().orElseThrow().counters().get("indexBucketDrops"));
        assertFalse(next.evidence().orElseThrow().limitReasons().contains("INDEX_BUCKET"));
        assertTrue(evidence.counters().get("indexBucketDrops") > 0, "later calls cannot reset retained evidence");
    }

    @Test void forwardFrontierSaturationIsReported() {
        var x = BidirectionalEquationCandidatesTest.rows(32, 1, 84);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = 2 + 3 * x[i][0];
        var provider = new BidirectionalEquationCandidates(
                new BidirectionalEquationCandidates.Limits(32, 1, 128, 0, 100, 8, 100_000));
        provider.propose(new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard()));
        assertEquals(BidirectionalEquationCandidates.Status.WORK_LIMIT, provider.diagnostics().status());
        var evidence = provider.generate(new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard()))
                .evidence().orElseThrow();
        assertTrue(evidence.limitReasons().contains("FORWARD_FRONTIER"));
        assertTrue(evidence.consumedUnits() > 0);
        assertEquals(1L, evidence.limits().get("maxForward"));
    }

    @Test void returnedEvidenceRemainsAttachedToEachInvocationAndIsImmutable() {
        var x = BidirectionalEquationCandidatesTest.rows(32, 1, 84);
        var provider = new BidirectionalEquationCandidates();
        var first = provider.generate(new EquationCandidateContext(x, targets(x), List.of(), EquationCandidateBudget.standard()));
        var frozen = first.evidence().orElseThrow();
        var second = provider.generate(new EquationCandidateContext(x, new double[x.length], List.of(), EquationCandidateBudget.standard()));
        assertNotEquals(frozen, second.evidence().orElseThrow());
        assertEquals("DEGENERATE", second.evidence().orElseThrow().status());
        assertTrue(frozen.consumedUnits() > 0);
        assertEquals(frozen, first.evidence().orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> frozen.limits().put("maxRows", 1L));
        assertThrows(UnsupportedOperationException.class, () -> first.proposals().clear());
    }

    @Test void fairReservationsChargeGenerationSeparatelyWithoutGivingEachProviderTheFullAllowance() {
        var x = BidirectionalEquationCandidatesTest.rows(48, 1, 91);
        var assignments = new ArrayList<Long>();
        var budget = EquationCandidateBudget.standard().withGenerationEvaluations(120)
                .withAllocation(EquationCandidateBudget.Allocation.FAIR);
        var result = ScientificEquationSearch.discoverWithEvidence(x, targets(x), EquationSearchOptions.standard(),
                List.of(recording("first", assignments), recording("second", assignments)), budget);
        assertEquals(List.of(60L, 60L), assignments);
        assertEquals(2, result.evidence().generations().size());
        var work = result.evidence().optionalWork().orElseThrow();
        long consumed = result.evidence().generations().stream().mapToLong(EquationGenerationEvidence::consumedUnits).sum();
        assertEquals(consumed, work.generationEvaluations());
        assertTrue(consumed > 0 && consumed <= 120);
        assertEquals(result.result().diagnostics().stages().stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum(),
                work.fittingEvaluations());
        assertTrue(result.evidence().generations().stream().allMatch(g -> g.status().equals("WORK_LIMIT")
                && g.limitReasons().contains("GENERATION_EVALUATIONS")));
    }

    @Test void providerEvidenceAndFittingInputsCannotObserveTheTwoHoldouts() {
        var x = BidirectionalEquationCandidatesTest.rows(64, 1, 921);
        var original = targets(x);
        var changed = original.clone();
        var folds = ValidationDesign.split(x);
        for (int i : folds[1]) changed[i] += 1000;
        for (int i : folds[2]) changed[i] -= 2000;
        var provider = new BidirectionalEquationCandidates();
        var first = ScientificEquationSearch.discoverWithEvidence(x, original, EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()));
        var second = ScientificEquationSearch.discoverWithEvidence(x, changed, EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()));
        assertEquals(first.evidence().generations(), second.evidence().generations());
        assertTrue(first.result().ranked().stream().anyMatch(r -> r.model().family().equals("provider_bidirectional_equation")));
        assertTrue(first.evidence().stages().stream().anyMatch(stage -> stage.diagnostics().generator().equals("additional_validation")
                && stage.validationPredictions() > 0));
        assertFalse(first.result().ranked().equals(second.result().ranked()));
    }

    @Test void cooperativeCancellationReturnsEvidenceAndLeavesInterruptSet() {
        var x = BidirectionalEquationCandidatesTest.rows(32, 1, 4);
        Thread.currentThread().interrupt();
        try {
            var result = new BidirectionalEquationCandidates().generate(
                    new EquationCandidateContext(x, targets(x), List.of(), EquationCandidateBudget.standard()));
            assertEquals("CANCELLED", result.evidence().orElseThrow().status());
            assertEquals(0, result.evidence().orElseThrow().consumedUnits());
            assertTrue(result.proposals().isEmpty());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
    }

    private static EquationCandidateProvider recording(String id, List<Long> assignments) {
        var delegate = new BidirectionalEquationCandidates();
        return new EquationCandidateProvider() {
            @Override public String id() { return id; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return generate(context, context.budget().maxEvaluations()).proposals(); }
            @Override public Generation generate(EquationCandidateContext context, long assignedGeneration) {
                assignments.add(assignedGeneration);
                var result = delegate.generate(context, assignedGeneration);
                var e = result.evidence().orElseThrow();
                return new Generation(result.proposals(), Optional.of(new EquationGenerationEvidence(id,
                        e.implementation(), e.status(), e.unit(), e.assignedUnits(), e.consumedUnits(),
                        e.limits(), e.counters(), e.limitReasons())));
            }
        };
    }

    private static double[] targets(double[][] x) { return Arrays.stream(x).mapToDouble(row -> 2 + 3 * row[0]).toArray(); }
}
