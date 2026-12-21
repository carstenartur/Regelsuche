package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.AdditiveKnotCandidates;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.LogIntegralEquationCandidates;
import de.regelsuche.math.algorithms.scientific.PolynomialModulationCandidates;
import de.regelsuche.math.algorithms.scientific.ProjectedResponseCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EquationProviderPortfolioTest {
    @Test void allTypedLimitsAndProviderOrderRoundTripWithoutCanonicalAliases() {
        var entries = List.<EquationProviderPortfolio.Entry>of(
                new EquationProviderPortfolio.Bidirectional(new BidirectionalEquationCandidates.Limits(32, 30, 29, 1, 25, 4, 800)),
                new EquationProviderPortfolio.ProjectedResponse(new ProjectedResponseCandidates.Limits(64, 16, 1, 17, 900, 3)),
                new EquationProviderPortfolio.PolynomialModulation(new PolynomialModulationCandidates.Limits(96, 3, 1, 1, 5, 32, 2, 3, 2, 1000)),
                new EquationProviderPortfolio.AdditiveKnots(new AdditiveKnotCandidates.Limits(7, 2, 5, 1100)),
                new EquationProviderPortfolio.LogIntegral(new LogIntegralEquationCandidates.Limits(48, 9, 3, 1200, 1300, 1400, 1500)));
        var configuration = new EquationProviderPortfolio(entries,
                new EquationCandidateBudget(27, 511, 23, 31, 2, 19000, 15, 2, -3).withGenerationEvaluations(20000));
        String identity = configuration.canonical();
        assertEquals(configuration, EquationProviderPlan.parse(identity));
        assertEquals("bidirectional,projected-response,polynomial-modulation,additive-knots,log-integral", configuration.name());
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(identity + ";unknown=0"));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(identity + ";count=5"));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(identity.replace("provider1.rows=64", "provider1.rows=064")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(identity.replace(";count=5;", ";count=6;")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(identity.replace(";provider1.neighbors=16", "")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(identity.replace("/v2", "/v3")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPortfolio.named("additive-knots,additive-knots"));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPortfolio.named("none,log-integral"));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPortfolio.named("projected-response,"));
        assertThrows(UnsupportedOperationException.class, () -> configuration.entries().clear());
        var reversed = new ArrayList<>(entries);
        java.util.Collections.reverse(reversed);
        assertEquals(reversed, EquationProviderPortfolio.parse(new EquationProviderPortfolio(reversed, configuration.budget()).canonical()).entries());
    }

    @Test void v1IdentityRecordPatternAndReportBytesRemainUnchanged() throws Exception {
        var configuration = EquationProviderConfiguration.bidirectional();
        assertEquals("equation-providers/v1;provider=bidirectional;rows=96;forward=512;backward=512;backwardDepth=3;matches=4096;proposals=32;localGeneration=5000000;candidates=768;nodes=63;depth=12;parameters=12;iterations=20;fitting=20000000;population=32;generations=6;seed=4721;allocation=FAIR;generation=20000000", configuration.canonical());
        assertEquals(configuration, EquationProviderPlan.named("bidirectional"));
        assertEquals(EquationProviderConfiguration.none(), EquationProviderPlan.named("none"));
        assertTrue(legacyPattern(configuration));
        var work = new EquationSearchEvidence.Work(configuration.budget(), 0, 0, 0);
        var evidence = new EquationSearchEvidence(List.of(), EquationSearchDiagnostics.Termination.COMPLETED, 0,
                List.of(), Optional.of(work), Optional.of(configuration.canonical()));
        var laws = new ScientificLawArchive(List.of());
        byte[] bytes = ScientificSearchReportCodec.encode(new ScientificSearchReportCodec.Snapshot(configuration, laws, List.of(evidence)));
        // Generated with the three original codec/configuration sources at 550638e, before this implementation.
        assertEquals("b412f980e14b75fcab34aaea551e2cad1fc3e2bed67fa5e1b787b857dd2b4292",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        assertArrayEquals(bytes, ScientificSearchReportCodec.encode(ScientificSearchReportCodec.decode(bytes)));
    }

    @Test void eachConfiguredCapabilityActuallyEntersTheCommonFittingPipeline() {
        var x = inputs(96);
        var y = Arrays.stream(x).mapToDouble(row -> 2 + Math.sin(7 * row[0])).toArray();
        String[][] cases = {{"bidirectional", "bidirectional_equation"}, {"projected-response", "projected_response"},
                {"polynomial-modulation", "polynomial_modulation"}, {"additive-knots", "additive_knots"},
                {"log-integral", "scalar_integral_logarithmic_integral_1"}};
        for (var entry : cases) {
            var configuration = EquationProviderPortfolio.named(entry[0]).withBudget(budget());
            assertNotSame(configuration.providers().getFirst(), configuration.providers().getFirst());
            var run = ScientificEquationDiscovery.discoverConfigured(x, y, new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration));
            assertEquals(configuration.canonical(), run.evidence().configuration().orElseThrow());
            assertTrue(run.evidence().stages().stream().anyMatch(stage -> stage.diagnostics().generator().equals("provider_" + entry[1])), entry[0]);
            var work = run.evidence().optionalWork().orElseThrow();
            assertTrue(work.fittingEvaluations() <= budget().fitting().maxEvaluations());
            assertTrue(run.result().interiorValidationRows() > 0 && run.result().edgeValidationRows() > 0);
        }
    }

    @Test void disabledLocalWorkPreservesNativeRankingAndDoesNotInventSharedGenerationCharges() {
        var configuration = new EquationProviderPortfolio(List.of(
                new EquationProviderPortfolio.Bidirectional(new BidirectionalEquationCandidates.Limits(32, 1, 1, 0, 0, 0, 0)),
                new EquationProviderPortfolio.ProjectedResponse(new ProjectedResponseCandidates.Limits(32, 8, 1, 0, 0, 0)),
                new EquationProviderPortfolio.PolynomialModulation(new PolynomialModulationCandidates.Limits(96, 1, 0, 1, 4, 16, 0, 0, 0, 0)),
                new EquationProviderPortfolio.AdditiveKnots(new AdditiveKnotCandidates.Limits(1, 1, 1, 0)),
                new EquationProviderPortfolio.LogIntegral(new LogIntegralEquationCandidates.Limits(96, 0, 0, 0, 0, 0, 0))), budget());
        var x = inputs(48);
        var y = Arrays.stream(x).mapToDouble(row -> 2 + 3 * row[0]).toArray();
        var baseline = ScientificEquationDiscovery.discoverWithOptions(x, y, EquationSearchOptions.standard());
        var run = ScientificEquationDiscovery.discoverConfigured(x, y, new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration));
        assertEquals(baseline.ranked().stream().map(r -> r.model().expression()).toList(),
                run.result().ranked().stream().map(r -> r.model().expression()).toList());
        assertEquals(0, run.evidence().optionalWork().orElseThrow().fittingEvaluations());
        assertEquals(0, run.evidence().optionalWork().orElseThrow().generationEvaluations());
        assertEquals(1, run.evidence().generations().size(), "only the instrumented bidirectional generator has shared-unit evidence");
    }

    @Test void groupedEntryRejectsBothScalarProviders() {
        var x = inputs(48);
        var y = Arrays.stream(x).mapToDouble(row -> row[0]).toArray();
        var groups = new long[x.length];
        for (int i = 0; i < groups.length; i++) groups[i] = i / 8;
        for (String provider : List.of("polynomial-modulation", "log-integral")) {
            assertThrows(IllegalArgumentException.class, () -> ScientificEquationDiscovery.discoverConfigured(x, y, groups,
                    new EquationSearchConfiguration(EquationSearchOptions.standard(), EquationProviderPortfolio.named(provider))));
        }
    }

    @Test void portfolioReportRetainsFullSettingsAndReducedAssignmentsAcrossInvocations() {
        var configuration = EquationProviderPortfolio.named("bidirectional,projected-response").withBudget(budget());
        var x = inputs(48);
        var y = Arrays.stream(x).mapToDouble(row -> 2 + 3 * row[0]).toArray();
        var session = new ConfiguredEquationSearch.Session(new EquationSearchConfiguration(EquationSearchOptions.standard(), configuration));
        session.discover(x, y);
        session.discover(x, y);
        var laws = new ScientificLawArchive(List.of());
        byte[] bytes = ScientificSearchReportCodec.encode(new ScientificSearchReportCodec.Snapshot(configuration, laws, session.history()));
        var replay = ScientificSearchReportCodec.decode(bytes);
        assertEquals(configuration, replay.providers());
        assertEquals(session.history(), replay.searches());
        assertArrayEquals(bytes, ScientificSearchReportCodec.encode(replay));
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchReportCodec.decode(Arrays.copyOf(bytes, bytes.length + 1)));
        assertTrue(replay.searches().get(1).optionalWork().orElseThrow().assigned().fitting().maxEvaluations()
                < configuration.budget().fitting().maxEvaluations());
    }

    private static boolean legacyPattern(Object value) {
        return value instanceof EquationProviderConfiguration(var provider, var limits, var budget)
                && provider == EquationProviderConfiguration.Provider.BIDIRECTIONAL;
    }
    private static de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget budget() {
        return new EquationCandidateBudget(24, 512, 24, 32, 0, 200_000, 16, 0, 17,
                EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(100_000);
    }
    private static double[][] inputs(int rows) {
        var result = new double[rows][1];
        for (int i = 0; i < rows; i++) result[i][0] = .25 + 2.0 * i / rows;
        return result;
    }

    @Test void reconstructionIsExplicitAndRoundTripsInTheSdkPlan() {
        var plan = EquationProviderPlan.named("structure-reconstruction");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals("structure_reconstruction_v1", plan.providers().getFirst().id());
        assertTrue(plan.providers().getFirst().requiresSingleSeries());
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
        var combined = EquationProviderPlan.named("structure-reconstruction,log-integral");
        assertEquals(combined, EquationProviderPlan.parse(combined.canonical()));
    }

    @Test void seriesProvidersShareTheExperimentalBudget() {
        var plan = EquationProviderPlan.named("structure-reconstruction,recursive-structure");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("recursive_structure_all_v1", plan.providers().getLast().id());
        assertEquals(2, plan.providers().size());
    }

    @Test void nestedDecompositionSharesTheMeasuredBudgetAndRoundTrips() {
        var plan = EquationProviderPlan.named("structure-reconstruction,recursive-structure,nested-decomposition,nested-chains");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("nested_decomposition_v1", plan.providers().get(2).id());
        assertEquals("nested_chains_v1", plan.providers().getLast().id());
        assertEquals(4, plan.providers().size());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void guardedSubtreesHaveDistinctIdsAndKeepTheStandardBudget() {
        var plan = EquationProviderPlan.named("guarded-decomposition,nested-chains,coupled-subtrees");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(),plan.budget().fitting());
        assertEquals("guarded_decomposition_v1",plan.providers().getFirst().id());
        assertEquals("coupled_subtrees_v1",plan.providers().getLast().id());
    }

    @Test void recursiveBranchesRemainOptInAndRoundTrip() {
        var plan = EquationProviderPlan.named("guarded-decomposition,coupled-subtrees,recursive-branches");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("recursive_branches_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void phaseBlockIsOptIn() {
        var plan = EquationProviderPlan.named("joint-blocks,phase-blocks");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals("phase_blocks_v1", plan.providers().getLast().id());
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
    }

    @Test void jointBlockDoesNotChangeTheDefaultPortfolio() {
        var plan = EquationProviderPlan.named("coupled-subtrees,joint-blocks");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("joint_blocks_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void adaptiveInverseDoesNotChangeTheDefaultPortfolio() {
        var plan = EquationProviderPlan.named("coupled-subtrees,adaptive-inverse");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("adaptive_inverse_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void inverseTreeDoesNotChangeTheDefaultPortfolio() {
        var plan = EquationProviderPlan.named("coupled-subtrees,inverse-tree");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("inverse_tree_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void recursiveDenominatorDoesNotChangeTheDefaultPortfolio() {
        var plan = EquationProviderPlan.named("coupled-subtrees,recursive-denominator");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("recursive_denominator_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void adaptiveBranchesDoNotChangeTheDefaultPortfolio() {
        var plan = EquationProviderPlan.named("coupled-subtrees,adaptive-branches");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("adaptive_branches_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }

    @Test void shiftedFactorsDoNotChangeTheDefaultPortfolio() {
        var plan = EquationProviderPlan.named("recursive-branches,shifted-factors");
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(EquationCandidateBudget.standard(), plan.budget().fitting());
        assertEquals("shifted_factors_v1", plan.providers().getLast().id());
        assertEquals(5, EquationProviderPlan.named("portfolio").providers().size());
    }
}
