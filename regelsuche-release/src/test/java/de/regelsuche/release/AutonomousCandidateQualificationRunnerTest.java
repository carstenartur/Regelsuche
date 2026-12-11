package de.regelsuche.release;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.experiments.autopilot.AutonomousProductionCampaignRunner;
import de.regelsuche.experiments.autopilot.PinnedAutonomousProductionCampaign;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.release.ReleaseReadinessMatrix.ProfileStatus;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.search.strategy.BestFirstSearchStrategy.IdentityPolicy;
import de.regelsuche.search.strategy.SearchProblem;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AutonomousCandidateQualificationRunnerTest {
    private final AutonomousCandidateQualificationRunner runner =
        new AutonomousCandidateQualificationRunner();
    private AutonomousCandidateQualificationRunner.QualificationRun run;

    @BeforeAll
    void qualifyRetainedProductionCandidate() {
        run = runner.run(new AutonomousProductionCampaignRunner().runPinned(2));
    }

    @Test
    void qualifiesExactCandidateOnBalancedHeldOutCompositeFactorSuite()
            throws Exception {
        var evidence = run.evidence();
        assertTrue(run.split().passed());
        assertEquals(1, run.split().heldOutFamilyOrClusterCount());
        assertTrue(run.split().upstreamCollisions().isEmpty());
        assertTrue(run.split().internalCollisions().isEmpty());
        assertEquals(12, evidence.configuredPositiveHoldouts());
        assertEquals(12, evidence.executedPositiveHoldouts());
        assertEquals(12, evidence.configuredNegativeHoldouts());
        assertEquals(12, evidence.executedNegativeHoldouts());
        assertEquals(0, evidence.mandatorySkippedWorkCount());
        assertEquals(0, evidence.refutingHoldouts());
        assertEquals(0, evidence.counterexamplesFound());
        assertTrue(run.utility().pairedUtilityEvaluated());
        assertTrue(run.utility().materialGainCount() > 0);
        assertEquals(0, run.utility().correctnessRegressionCount());
        assertTrue(run.utility().beneficial());
        assertTrue(evidence.qualified());
        assertEquals(
            run.campaign().lifecycle().conjecture().conjectureId(),
            evidence.conjectureId());
        assertEquals(
            run.campaign().lifecycle().mining().fullBatch().evidence().contentHash(),
            evidence.miningEvidenceHash());
        assertFalse(evidence.supportingObservationIds().isEmpty());
        assertEquals(
            evidence.supportingObservationIds().size(),
            evidence.sourceObservationBranchHashes().size());

        Path output = Path.of("build", "reports", "candidate-qualification");
        runner.write(output, run);
        for (String file : List.of(
                "qualification-suite.json",
                "qualification-split-audit.json",
                "qualification-evaluation.json",
                "qualification-utility.json",
                "candidate-qualification-evidence.json",
                "candidate-qualification-run.json")) {
            assertTrue(Files.isRegularFile(output.resolve(file)), file);
            assertTrue(Files.size(output.resolve(file)) > 0L, file);
        }
    }

    @Test
    void historicalQualificationDoesNotReplaceTheCurrentSearch() {
        var historical = runner.run(run.campaign(), IdentityPolicy.APPLICATION_HISTORY_V1);
        assertNotEquals(historical.utility().contentHash(), run.utility().contentHash());
        assertEquals(run.utility(), new ProductionCandidateUtilityEvaluator()
            .evaluate(run.campaign().lifecycle().conjecture()));
        assertEquals(12, run.utility().cases().size());
        for (var item : ProductionCandidateQualificationCatalog.positives()) {
            String target = ExpressionFormatter.format(new ExpressionParser().parseTerm(item.targetExpression()));
            var problem = new SearchProblem(item.inputExpression(), new AstRewriteTransformationEngine(),
                new ExpressionScorer(), new ExpressionCanonicalizer(), PinnedAutonomousProductionCampaign.searchHeuristic())
                .withTarget(SearchProblem.SearchTarget.syntaxExact(target));
            var direct = new BestFirstSearchStrategy().searchWithDiagnostics(problem);
            var actual = run.utility().cases().stream().filter(row -> row.id().equals(item.id())).findFirst().orElseThrow();
            assertEquals(direct.metrics().exploredStates(), actual.baselineExploredStates(), item.id());
            assertEquals(direct.reached(), actual.baselineReached(), item.id());
        }
    }

    @Test
    void qualificationChangesOnlyTheAutonomyQualificationChecks() {
        var campaignEvidence = AutonomousCampaignReleaseEvidence.from(List.of(
            run.campaign(), run.campaign(), run.campaign()));
        var base = ReleaseReadinessMatrix.evaluate(campaignEvidence);
        var qualified = new ReleaseQualificationMatrixAdapter().apply(
            base, campaignEvidence, run.evidence());

        assertEquals(ProfileStatus.BLOCKED, base.result(
            ReleaseEvidenceProfile.AUTONOMOUS_CAMPAIGN).status());
        assertEquals(ProfileStatus.READY, qualified.result(
            ReleaseEvidenceProfile.AUTONOMOUS_CAMPAIGN).status());
        assertTrue(qualified.result(ReleaseEvidenceProfile.AUTONOMOUS_CAMPAIGN)
            .blockers().isEmpty());
        assertTrue(qualified.autonomyClaimAuthorized());
        for (ReleaseEvidenceProfile profile : ReleaseEvidenceProfile.values()) {
            if (profile != ReleaseEvidenceProfile.AUTONOMOUS_CAMPAIGN) {
                assertEquals(
                    base.result(profile).canonicalMaterial(),
                    qualified.result(profile).canonicalMaterial(),
                    profile.name());
            }
        }
    }
}
