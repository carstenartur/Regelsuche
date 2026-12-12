package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.DynamicSparseEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DynamicSparseProviderTest {
    @Test void typedSettingsBindTheDictionaryAndInteractivePolicyCanonically() {
        var limits = new DynamicSparseEquationCandidates.Limits(64, 128, 3, 1, 12, 123_456, 654_321);
        var budget = new EquationCandidateBudget(32, 255, 18, 24, 4, 250_000, 16, 2, 17,
                EquationCandidateBudget.Allocation.INTERACTIVE).withGenerationEvaluations(200_000);
        var plan = new EquationProviderPortfolio(List.of(new EquationProviderPortfolio.DynamicSparse(limits)), budget);
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals("dynamic-sparse", EquationProviderPlan.named("dynamic-sparse").name());
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(plan.canonical().replace("provider0.rounds=1", "provider0.rounds=01")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(plan.canonical().replace(";provider0.linearWork=654321", "")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPortfolio.named("dynamic-sparse,dynamic-sparse"));
    }

    @Test void configuredExecutionAndReportRetainActualGenerationEvidence() {
        var random = new Random(61);
        var x = new double[64][2];
        for (var row : x) { row[0] = random.nextDouble() * 4 - 2; row[1] = random.nextDouble() * 4 - 2; }
        var y = Arrays.stream(x).mapToDouble(row -> 2 + Math.sin(row[0]) + .3 * Math.cos(row[1])).toArray();
        var budget = new EquationCandidateBudget(24, 255, 18, 24, 2, 500_000, 16, 2, 17,
                EquationCandidateBudget.Allocation.INTERACTIVE).withGenerationEvaluations(200_000);
        var providers = EquationProviderPortfolio.named("dynamic-sparse,bidirectional").withBudget(budget);
        var run = ScientificEquationDiscovery.discoverConfigured(x, y,
                new EquationSearchConfiguration(EquationSearchOptions.standard(), providers));
        assertTrue(run.evidence().generations().stream().anyMatch(generation -> generation.provider().equals("dynamic_sparse")));
        assertTrue(run.evidence().stages().stream().anyMatch(stage -> stage.diagnostics().generator().equals("provider_dynamic_sparse")));
        assertTrue(run.result().interiorValidationRows() > 0 && run.result().edgeValidationRows() > 0);
        var actual = run.evidence().optionalWork().orElseThrow();
        assertTrue(actual.generationEvaluations() <= budget.maxGenerationEvaluations());
        assertTrue(actual.fittingEvaluations() <= budget.fitting().maxEvaluations());
        var snapshot = new ScientificSearchReportCodec.Snapshot(providers, new ScientificLawArchive(List.of()), List.of(run.evidence()));
        byte[] report = ScientificSearchReportCodec.encode(snapshot);
        var replay = ScientificSearchReportCodec.decode(report);
        assertEquals(providers, replay.providers());
        assertEquals(List.of(run.evidence()), replay.searches());
        assertArrayEquals(report, ScientificSearchReportCodec.encode(replay));
    }

    @Test void supportBeamIsExplicitAndTheGreedyCanonicalIdentityIsUnchanged() {
        var greedy = EquationProviderPortfolio.named("dynamic-sparse");
        var limits = ((EquationProviderPortfolio.DynamicSparse) greedy.entries().getFirst()).limits();
        var beam = new EquationProviderPortfolio(List.of(new EquationProviderPortfolio.DynamicSparse(limits.withBeam(4, 8))), greedy.budget());
        assertEquals(beam, EquationProviderPlan.parse(beam.canonical()));
        assertEquals(greedy, EquationProviderPlan.parse(greedy.canonical()));
        assertEquals(greedy.canonical().replace(";candidates=", ";provider0.beamWidth=4;provider0.supportShortlist=8;candidates="), beam.canonical());
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(beam.canonical().replace(";provider0.supportShortlist=8", "")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(greedy.canonical() + ";provider0.beamWidth=1;provider0.supportShortlist=1"));
    }
}
