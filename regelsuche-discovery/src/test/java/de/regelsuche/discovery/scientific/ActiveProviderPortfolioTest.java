package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ActiveProviderPortfolioTest {
    @Test void allActiveRefitsShareOneAllowanceAndRetainReplayablePortfolioEvidence() {
        var providers = providers();
        var x = inputs();
        var y = targets(x);
        var offers = List.of(new ActiveEquationExperiments.Offer(new double[]{1.9}, 1, .01),
                new ActiveEquationExperiments.Offer(new double[]{2.1}, 1, .01));
        var calls = new AtomicInteger();
        var result = ActiveEquationExperiments.run(x, y, offers, 2, options(providers), offer -> {
            calls.incrementAndGet();
            return 2 + 3 * offer.inputs()[0];
        });
        assertEquals(2, calls.get());
        assertEquals(2, result.spent());
        assertEquals(3, result.searchHistory().size());
        long generation = providers.budget().maxGenerationEvaluations();
        long fitting = providers.budget().fitting().maxEvaluations();
        int candidates = providers.budget().fitting().maxCandidates();
        for (var search : result.searchHistory()) {
            assertEquals(providers.canonical(), search.configuration().orElseThrow());
            var work = search.optionalWork().orElseThrow();
            assertEquals(generation, work.assigned().maxGenerationEvaluations());
            assertEquals(fitting, work.assigned().fitting().maxEvaluations());
            assertEquals(candidates, work.assigned().fitting().maxCandidates());
            generation -= work.generationEvaluations();
            fitting -= work.fittingEvaluations();
            candidates -= work.candidates();
        }
        assertTrue(generation >= 0 && generation < providers.budget().maxGenerationEvaluations());
        assertTrue(fitting >= 0 && fitting < providers.budget().fitting().maxEvaluations());
        assertTrue(candidates >= 0 && candidates < providers.budget().fitting().maxCandidates());
        assertEquals(List.of("bidirectional_equation"),
                result.searchHistory().getFirst().generations().stream().map(g -> g.provider()).toList());
        assertTrue(result.searchHistory().getFirst().stages().stream()
                .anyMatch(stage -> stage.diagnostics().generator().equals("provider_additive_knots")));
        byte[] report = ScientificSearchReportCodec.encode(new ScientificSearchReportCodec.Snapshot(
                providers, new ScientificLawArchive(List.of()), result.searchHistory()));
        var decoded = ScientificSearchReportCodec.decode(report);
        assertEquals(providers, decoded.providers());
        assertEquals(result.searchHistory(), decoded.searches());
        assertArrayEquals(report, ScientificSearchReportCodec.encode(decoded));
        assertThrows(UnsupportedOperationException.class, () -> result.searchHistory().clear());
    }

    @Test void portfolioConfirmationDoesNotRefitOrExposeTheConfirmingMeasurement() {
        var x = inputs();
        var offer = new ActiveEquationExperiments.Offer(new double[]{1.25}, 2, .01);
        var calls = new AtomicInteger();
        var confirmed = ActiveEquationExperiments.runUntilConfirmed(x, targets(x), List.of(offer, offer),
                4, options(providers()), paid -> {
                    calls.incrementAndGet();
                    assertSame(offer, paid);
                    return 5.755;
                }, .01);
        assertEquals(1, calls.get());
        assertEquals(2, confirmed.result().spent());
        assertEquals(1, confirmed.result().searchHistory().size());
        assertEquals(5.75, confirmed.confirmedPrediction().orElseThrow(), 1e-8);
        var search = confirmed.result().equations();
        assertEquals(x.length, search.fitRows() + search.interiorValidationRows() + search.edgeValidationRows());
    }

    private static EquationProviderPortfolio providers() {
        return EquationProviderPortfolio.named("bidirectional,additive-knots").withBudget(
                new EquationCandidateBudget(12, 127, 16, 16, 0, 100_000, 8, 0, 17,
                        EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(100_000));
    }

    private static ActiveEquationExperiments.Options options(EquationProviderPlan providers) {
        return new ActiveEquationExperiments.Options(new EquationSearchConfiguration(EquationSearchOptions.standard(), providers), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 4);
    }

    private static double[][] inputs() {
        var x = new double[32][1];
        for (int i = 0; i < x.length; i++) x[i][0] = .5 + i / 32.;
        return x;
    }

    private static double[] targets(double[][] x) {
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = 2 + 3 * x[i][0];
        return y;
    }
}
