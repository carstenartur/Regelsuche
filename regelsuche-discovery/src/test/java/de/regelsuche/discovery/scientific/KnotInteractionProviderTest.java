package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.KnotInteractionCandidates;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class KnotInteractionProviderTest {
    @Test void typedLimitsAndSixEntryExplicitPortfolioRoundTrip() {
        var limits = new KnotInteractionCandidates.Limits(5, 3, 7, 6, 123456);
        var entries = new ArrayList<>(EquationProviderPortfolio.named("portfolio").entries());
        entries.add(new EquationProviderPortfolio.KnotInteractions(limits));
        var plan = new EquationProviderPortfolio(entries, EquationProviderPortfolio.standardBudget());
        assertEquals(plan, EquationProviderPlan.parse(plan.canonical()));
        assertEquals(limits, ((EquationProviderPortfolio.KnotInteractions) plan.entries().getLast()).limits());
        assertEquals(6, plan.providers().size());
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(plan.canonical().replace("shortlist=7", "shortlist=0")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPlan.parse(plan.canonical().replace("preprocessingWork=123456", "preprocessingWork=0123456")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderPortfolio.named("knot-interactions,knot-interactions"));
        assertEquals("bidirectional,projected-response,polynomial-modulation,additive-knots,log-integral",
                EquationProviderPortfolio.named("portfolio").name());
        assertEquals(5, EquationProviderPortfolio.named("portfolio").entries().size());
    }

    @Test void configuredSearchUsesExistingFitterHoldoutsAndReportCodec() {
        var random = new SplittableRandom(71209);
        var x = new double[128][2];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(-1.5, 1.5); x[i][1] = random.nextDouble(-1.5, 1.5);
            y[i] = .2 + 1.4 * Math.abs(x[i][0] + .31) * Math.abs(x[i][1] - .47);
        }
        var plan = EquationProviderPortfolio.named("knot-interactions").withBudget(
                new EquationCandidateBudget(32, 127, 24, 24, 30, 20_000_000, 32, 0, 17).withGenerationEvaluations(0));
        var run = ScientificEquationDiscovery.discoverConfigured(x, y,
                new EquationSearchConfiguration(EquationSearchOptions.standard(), plan));
        assertEquals(plan.canonical(), run.evidence().configuration().orElseThrow());
        assertTrue(run.result().fitRows() < x.length);
        assertTrue(run.result().interiorValidationRows() > 0 && run.result().edgeValidationRows() > 0);
        assertTrue(run.result().ranked().stream().anyMatch(r -> r.model().family().equals("provider_knot_interactions")
                && r.interiorNmse() < 1e-8 && r.edgeNmse() < 1e-8));
        byte[] report = ScientificSearchReportCodec.encode(new ScientificSearchReportCodec.Snapshot(
                plan, new ScientificLawArchive(List.of()), List.of(run.evidence())));
        var restored = ScientificSearchReportCodec.decode(report);
        assertEquals(plan, restored.providers());
        assertEquals(List.of(run.evidence()), restored.searches());
        assertArrayEquals(report, ScientificSearchReportCodec.encode(restored));
    }
}
