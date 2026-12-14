package de.regelsuche.discovery.scientific;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchEvidence;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfiguredEquationSearchTest {
    @Test void cancellingAConfiguredSessionPreservesItsPriorEvidenceAndStopsTheNextSearch() {
        var session = new ConfiguredEquationSearch.Session(EquationSearchConfiguration.standard());
        var x = inputs();
        var first = session.discover(x, targets(x));
        var remaining = session.remaining();
        session.cancel();
        var stopped = session.discover(x, targets(x));
        assertEquals(EquationSearchDiagnostics.Termination.COMPLETED, first.evidence().termination());
        assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, stopped.evidence().termination());
        assertEquals(1, stopped.result().ranked().size());
        assertEquals("mean", stopped.result().best().orElseThrow().model().family());
        assertEquals(remaining, session.remaining());
        assertEquals(List.of(first.evidence(), stopped.evidence()), session.history());
    }

    @Test void settingsHaveOneCanonicalReplayAndRejectUnsupportedOrAmbiguousValues() {
        var config = configuration(1000);
        assertEquals(config, EquationProviderConfiguration.parse(config.canonical()));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderConfiguration.named("hybridsr"));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderConfiguration.parse(config.canonical() + ";rows=32"));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderConfiguration.parse(config.canonical().replace("/v1", "/v2")));
        assertThrows(IllegalArgumentException.class, () -> EquationProviderConfiguration.parse(config.canonical().replace("rows=32", "rows=032")));
    }

    @Test void disabledConfigurationPreservesDefaultRankingAndDiagnostics() {
        var x = inputs();
        var y = targets(x);
        var original = ScientificEquationDiscovery.discoverWithOptions(x, y, EquationSearchOptions.standard());
        var configured = ScientificEquationDiscovery.discoverConfigured(x, y, EquationSearchConfiguration.standard());
        assertEquals(original.ranked().stream().map(r -> r.model().expression()).toList(),
                configured.result().ranked().stream().map(r -> r.model().expression()).toList());
        assertEquals(original.diagnostics(), configured.result().diagnostics());
    }

    @Test void activeExperimentRetainsProviderChoiceAndSharesOneWorkAllowanceAcrossRefits() {
        var config = configuration(100_000);
        var x = inputs();
        var options = new ActiveEquationExperiments.Options(new EquationSearchConfiguration(EquationSearchOptions.standard(), config), .05, 8, 2,
                ActiveEquationExperiments.Policy.UNIFORM, 4);
        var result = ActiveEquationExperiments.run(x, targets(x), List.of(
                new ActiveEquationExperiments.Offer(new double[]{1.9}, 1, .01),
                new ActiveEquationExperiments.Offer(new double[]{2.1}, 1, .01)), 2, options,
                offer -> 2 + 3 * offer.inputs()[0]);
        assertEquals(2, result.spent());
        assertEquals(3, result.searchHistory().size());
        long left = config.budget().maxGenerationEvaluations();
        long fitLeft = config.budget().fitting().maxEvaluations();
        int candidatesLeft = config.budget().fitting().maxCandidates();
        for (var search : result.searchHistory()) {
            assertEquals(config.canonical(), search.configuration().orElseThrow());
            var work = search.optionalWork().orElseThrow();
            assertEquals(left, work.assigned().maxGenerationEvaluations());
            assertEquals(fitLeft, work.assigned().fitting().maxEvaluations());
            assertEquals(candidatesLeft, work.assigned().fitting().maxCandidates());
            left -= work.generationEvaluations();
            fitLeft -= work.fittingEvaluations();
            candidatesLeft -= work.candidates();
        }
        assertTrue(left >= 0 && left < config.budget().maxGenerationEvaluations());
        assertTrue(fitLeft >= 0 && fitLeft < config.budget().fitting().maxEvaluations());
        assertTrue(candidatesLeft >= 0 && candidatesLeft < config.budget().fitting().maxCandidates());
        assertEquals(config.canonical(), result.searchHistory().getLast().configuration().orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> result.searchHistory().clear());
    }

    @Test void portableReportKeepsConfigurationGenerationAndLawPredictionsWithCanonicalRoundTrip() {
        var config = configuration(100_000);
        var x = inputs();
        var search = ScientificEquationDiscovery.discoverConfigured(x, targets(x), new EquationSearchConfiguration(EquationSearchOptions.standard(), config));
        var providerModel = search.result().ranked().stream().filter(r -> r.model().family().equals("provider_bidirectional_equation"))
                .findFirst().orElseThrow().model();
        var entry = new ScientificLawArchive.Entry("observed-law", List.of(ScientificLawArchive.Unit.ANONYMOUS), providerModel);
        var laws = new ScientificLawArchive(List.of(entry));
        byte[] oldArchive = ScientificLawArchiveCodec.encode(laws);
        var snapshot = new ScientificSearchReportCodec.Snapshot(config, laws, List.of(search.evidence()));
        byte[] bytes = ScientificSearchReportCodec.encode(snapshot);
        var replay = ScientificSearchReportCodec.decode(bytes);
        assertEquals(config, replay.providers());
        assertEquals(snapshot.searches(), replay.searches());
        assertArrayEquals(bytes, ScientificSearchReportCodec.encode(replay));
        assertArrayEquals(oldArchive, ScientificLawArchiveCodec.encode(replay.laws()));
        for (var row : x) assertEquals(entry.model().predict(row), replay.laws().entries().getFirst().model().predict(row));
        assertTrue(replay.searches().getFirst().generations().getFirst().consumedUnits() > 0);
        var generation = replay.searches().getFirst().generations().getFirst();
        assertEquals(8L, generation.limits().get("maxIndexBucketTerms"));
        assertEquals(search.evidence().generations().getFirst().counters().get("indexBucketDrops"),
                generation.counters().get("indexBucketDrops"));
        var trailing = Arrays.copyOf(bytes, bytes.length + 1);
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchReportCodec.decode(trailing));
        assertThrows(IllegalArgumentException.class, () -> ScientificSearchReportCodec.decode(Arrays.copyOf(bytes, bytes.length - 1)));
        assertThrows(IllegalArgumentException.class, () -> new ScientificSearchReportCodec.Snapshot(configuration(2), laws,
                List.of(search.evidence())));
        assertThrows(IllegalArgumentException.class, () -> new ScientificSearchReportCodec.Snapshot(config, laws,
                List.of(EquationSearchEvidence.empty())));
    }

    private static EquationProviderConfiguration configuration(long generation) {
        return new EquationProviderConfiguration(EquationProviderConfiguration.Provider.BIDIRECTIONAL,
                new BidirectionalEquationCandidates.Limits(32, 32, 32, 1, 32, 8, 100_000),
                new EquationCandidateBudget(12, 63, 12, 12, 0, 100_000, 8, 0, 17,
                        EquationCandidateBudget.Allocation.FAIR).withGenerationEvaluations(generation));
    }
    private static double[][] inputs() {
        var x = new double[32][1];
        for (int i = 0; i < x.length; i++) x[i][0] = .5 + i / 32.;
        return x;
    }
    private static double[] targets(double[][] x) { return Arrays.stream(x).mapToDouble(row -> 2 + 3 * row[0]).toArray(); }
}
