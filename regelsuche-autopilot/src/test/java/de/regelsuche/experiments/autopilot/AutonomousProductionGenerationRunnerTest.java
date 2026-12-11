package de.regelsuche.experiments.autopilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.example.SeedExpression;
import de.regelsuche.experiments.autopilot.AutonomousResearchBriefV2.ResourceKind;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.search.strategy.BestFirstSearchStrategy.GoalStatus;
import de.regelsuche.search.strategy.BestFirstSearchStrategy.IdentityPolicy;
import de.regelsuche.search.strategy.SearchProblem;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class AutonomousProductionGenerationRunnerTest {
    private final AutonomousProductionGenerationRunner runner =
        new AutonomousProductionGenerationRunner();

    @Test
    void generatesTwoFamiliesAndTwelveImmutableTargetFreeObservations()
            throws Exception {
        var run = runner.runPinned(4);

        assertEquals(12, run.seedCatalog().seeds().size());
        assertEquals(12, run.observations().size());
        assertEquals(2, run.observations().stream()
            .map(item -> item.branch().familyId())
            .distinct()
            .count());
        assertTrue(run.observations().stream().allMatch(item ->
            item.searchResult().status() == GoalStatus.UNTARGETED));
        assertTrue(run.observations().stream().allMatch(item ->
            item.snapshot().states().size() > 1));
        assertTrue(run.observations().stream().allMatch(item ->
            !item.snapshot().selectedRuleIds().isEmpty()));
        assertTrue(run.observations().stream().allMatch(item ->
            item.branch().snapshotHash().equals(item.snapshot().snapshotHash())
                && item.branch().evidenceHash().equals(item.snapshot().evidenceHash())
                && item.branch().contentHash().equals(item.snapshot().branchHash())));
        assertTrue(run.observations().stream()
            .flatMap(item -> item.snapshot().states().stream())
            .allMatch(state -> state.equivalencePreservingFlags().size()
                == state.appliedRuleIds().size()));
        assertTrue(run.observations().stream().allMatch(item ->
            item.snapshot().states().stream()
                .filter(state -> state.depth() > 0)
                .anyMatch(state -> !state.equivalencePreservingFlags().isEmpty())));

        assertEquals(12L, run.receipt().executed(ResourceKind.OBSERVATIONS));
        assertTrue(run.receipt().executed(ResourceKind.EXPLORED_STATES) >= 12L);
        assertTrue(run.receipt().executed(ResourceKind.GENERATED_STATES) >= 12L);
        assertFalse(run.targetProvided());
        assertFalse(run.generationIsMathematicalEvidence());
        assertEquals("NOT_EVALUATED", run.promotionStatus());
        assertEquals("NOT_EVALUATED", run.publicEvidenceStatus());

        String combined = run.brief().toCanonicalJson()
            + run.seedCatalog().toCanonicalJson()
            + run.observationBundle().toCanonicalJson()
            + run.receipt().toCanonicalJson()
            + run.toCanonicalJson();
        assertTrue(combined.contains("\"targetProvided\":false"));
        assertTrue(combined.contains("\"scoreWeightedTotal\":"));
        assertTrue(combined.contains("\"equivalencePreservingFlags\":["));
        assertFalse(combined.contains("targetExpression"));
        assertFalse(combined.contains("expectedAnswer"));

        Path output = Path.of(
            "build", "reports", "autopilot-production-generation");
        runner.write(output, run);
        for (String file : List.of(
                "brief-v2.json",
                "seeds.json",
                "observations.json",
                "generation-receipt.json",
                "discovery-report.json",
                "generation-run.json")) {
            Path artifact = output.resolve(file);
            assertTrue(Files.isRegularFile(artifact));
            assertTrue(Files.size(artifact) > 0L);
        }
    }

    @Test
    void canonicalEvidenceIsStableAcrossInputOrderAndParallelism() {
        var brief = PinnedAutonomousProductionCampaign.brief();
        var sequential = runner.run(
            brief,
            PinnedAutonomousProductionCampaign.seeds(),
            1);
        List<SeedExpression> reversed = new ArrayList<>(
            PinnedAutonomousProductionCampaign.seeds());
        Collections.reverse(reversed);
        var parallel = runner.run(brief, reversed, 4);

        assertEquals(
            sequential.seedCatalog().contentHash(),
            parallel.seedCatalog().contentHash());
        assertEquals(
            sequential.observationBundle().contentHash(),
            parallel.observationBundle().contentHash());
        assertEquals(
            sequential.receipt().contentHash(),
            parallel.receipt().contentHash());
        assertEquals(
            sequential.discoveryReportHash(),
            parallel.discoveryReportHash());
        assertEquals(sequential.contentHash(), parallel.contentHash());
        assertEquals(
            sequential.observationBranches(),
            parallel.observationBranches());
    }

    @Test
    void registeredReplayAndLiveGenerationUseTheirDeclaredSearchIdentities() {
        var brief = PinnedAutonomousProductionCampaign.brief();
        var seeds = PinnedAutonomousProductionCampaign.seeds();
        var historical = runner.runPinned(1);
        var live = runner.run(brief, seeds, 1);
        assertEquals(historical.contentHash(), runner.runHistorical(brief, seeds, 1).contentHash());
        assertSearchIdentity(historical, IdentityPolicy.APPLICATION_HISTORY_V1);
        assertSearchIdentity(live, IdentityPolicy.EXACT_STATE_V1);
    }

    private static void assertSearchIdentity(AutonomousProductionGenerationRunner.GenerationRun run,
            IdentityPolicy identity) {
        for (var observation : run.observations()) {
            var problem = new SearchProblem(
                observation.seed().expression(),
                new AstRewriteTransformationEngine(),
                new ExpressionScorer(),
                new ExpressionCanonicalizer(),
                PinnedAutonomousProductionCampaign.searchHeuristic());
            var expected = new BestFirstSearchStrategy(identity).searchWithDiagnostics(problem);
            var actual = observation.searchResult();
            assertEquals(expected.metrics(), actual.metrics(), observation.seed().id());
            assertEquals(expected.states().stream().map(state -> state.expression()).toList(),
                actual.states().stream().map(state -> state.expression()).toList(), observation.seed().id());
        }
    }

    @Test
    void rejectsAnUndersizedSingleFamilyOrBlankIdCatalog() {
        var brief = PinnedAutonomousProductionCampaign.brief();
        List<SeedExpression> seeds = PinnedAutonomousProductionCampaign.seeds();

        assertThrows(
            IllegalArgumentException.class,
            () -> runner.run(brief, seeds.subList(0, 11), 1));
        List<SeedExpression> oneFamily = seeds.stream()
            .map(seed -> new SeedExpression(
                seed.id(),
                seed.expression(),
                PinnedAutonomousProductionCampaign.GAP_TWO_FACTOR_GENERATOR,
                seed.category(),
                seed.tags(),
                seed.assumptions()))
            .toList();
        assertThrows(
            IllegalArgumentException.class,
            () -> runner.run(brief, oneFamily, 1));

        List<SeedExpression> blankId = new ArrayList<>(seeds);
        SeedExpression first = blankId.getFirst();
        blankId.set(0, new SeedExpression(
            "",
            first.expression(),
            first.source(),
            first.category(),
            first.tags(),
            first.assumptions()));
        assertThrows(
            IllegalArgumentException.class,
            () -> runner.run(brief, blankId, 1));
    }
}
