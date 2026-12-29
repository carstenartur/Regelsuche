package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ScientificSearchTest {
    private static double[][] samples(int n) {
        double[][] x = new double[n][1];
        for (int i = 0; i < n; i++) x[i][0] = (i + 1) / 16.0;
        return x;
    }

    private static double[] targets(double[][] x) {
        return Arrays.stream(x).mapToDouble(v -> 2 * v[0] + 3).toArray();
    }

    @Test void allProfilesHaveEveryModeAndEveryProviderCanBeCreatedTwice() {
        var all = EnumSet.allOf(SearchCapability.class);
        for (var profile : SearchProfile.values()) {
            assertEquals(all, profile.modes().keySet());
            assertThrows(UnsupportedOperationException.class, () -> profile.modes().clear());
        }
        var first = SearchRegistry.providers(all);
        var second = SearchRegistry.providers(all);
        assertEquals(all.stream().filter(c -> c.phase() == SearchPhase.PROVIDER).count(), first.size());
        assertEquals(first.size(), first.stream().map(EquationCandidateProvider::id).distinct().count());
        for (int i = 0; i < first.size(); i++) assertNotSame(first.get(i), second.get(i));
        for (var c : all) assertFalse(c.description().isBlank());
    }

    @Test void legacyOptionsRoundTripIncludingParameterizedSources() {
        var old = EquationSearchOptions.broadSearch().withRecursiveFormulaSearch()
                .withAdaptiveSearch(new EquationSearchBudget(1000, 22, 8, 2)).withTransientFitting()
                .withForwardSearch(4, .0001, 2).withRoundedRationalLaws(.001);
        var builder = ScientificSearch.builder().options(old);
        var search = builder.build();
        var active = EnumSet.noneOf(SearchCapability.class);
        search.modes().forEach((c, mode) -> { if (mode == ActivationMode.ENABLED) active.add(c); });
        assertEquals(old, search.options(active));
        for (var value : EquationSearchOptions.Structure.values()) {
            var c = SearchCapability.valueOf(value.name());
            assertTrue(search.options(Set.of(c)).structures().contains(value));
        }
    }

    @Test void defaultAndPriorConfigurationHaveIdenticalRankings() {
        var x = samples(24);
        var y = targets(x);
        for (var options : List.of(EquationSearchOptions.standard(), EquationSearchOptions.standard().withOutputPowers())) {
            var before = ScientificEquationSearch.discoverWithOptions(x, y, options);
            var now = ScientificSearch.builder().options(options).build().discover(x, y).run().result();
            assertEquals(before.ranked().size(), now.ranked().size());
            for (int i=0; i<before.ranked().size(); i++) {
                var old = before.ranked().get(i);
                var revised = now.ranked().get(i);
                assertEquals(old.model().expression(), revised.model().expression());
                assertEquals(old.selectionScore(), revised.selectionScore());
                for (var row : x) assertEquals(old.model().predict(row), revised.model().predict(row));
            }
        }
    }

    @Test void explicitSelectionAndDependenciesAreDeterministic() {
        var x = samples(72);
        var y = targets(x);
        var chosen = EnumSet.of(UNIVARIATE);
        var builder = ScientificSearch.builder().capabilities(chosen);
        var config = builder.build();
        chosen.clear();
        builder.disable(UNIVARIATE);
        var mean = builder.build().discover(x, y);
        assertEquals(1, mean.run().result().ranked().size());
        var fitted = config.discover(x, y);
        assertEquals(Set.of(UNIVARIATE), fitted.plan().enabled());
        assertEquals(y[1], fitted.run().result().best().orElseThrow().model().predict(x[1]), 1e-10);
        var overrides = Map.of(DYNAMIC_SIGNAL_DIAGNOSTICS, ActivationMode.ENABLED, SIGNAL_DIAGNOSTICS, ActivationMode.DISABLED);
        var result = builder.overrides(overrides).build().discover(x, y);
        assertTrue(result.plan().enabled().isEmpty());
        assertTrue(result.plan().decisions().stream().anyMatch(d -> d.capability()==DYNAMIC_SIGNAL_DIAGNOSTICS
                && d.reason().contains("prerequisite")));
    }

    @Test void onlyFittingRowsMayPlanWorkAndConstructAlternatives() {
        var x = samples(80);
        var y = targets(x);
        var config = ScientificSearch.builder().capabilities(EnumSet.of(UNIVARIATE, SYMBOLIC_CONSTANTS))
                .auto(JOINT_FREQUENCIES).build();
        var clean = config.discover(x, y);
        int[][] folds = ValidationDesign.split(x);
        for (int f = 1; f <= 2; f++) for (int i : folds[f]) y[i] = 100 * Math.cos(i * 5.0);
        var changed = config.discover(x, y);
        assertEquals(clean.plan(), changed.plan());
        assertFalse(clean.plan().enabled().contains(JOINT_FREQUENCIES));
        assertFalse(clean.archive().isEmpty());
        assertEquals(clean.archive().stream().map(a -> a.original().tree()).toList(),
                changed.archive().stream().map(a -> a.original().tree()).toList());
        assertEquals(clean.archive().stream().map(a -> a.selected().tree()).toList(),
                changed.archive().stream().map(a -> a.selected().tree()).toList());
    }

    @Test void signalAndGroupedGatesUseDesignAndFittingEvidence() {
        var x = samples(80);
        var y = Arrays.stream(x).mapToDouble(row -> Math.sin(row[0]*12)).toArray();
        var config = ScientificSearch.builder().profile(SearchProfile.SIGNAL_ANALYSIS).auto(FREQUENCY_MODULATION).build();
        var plan = config.plan(x, y, true, false, false);
        assertTrue(plan.enabled().contains(JOINT_FREQUENCIES));
        assertFalse(plan.enabled().contains(CONDITION_FREQUENCY_LAWS));
        assertFalse(plan.enabled().contains(FREQUENCY_MODULATION));
        assertFalse(config.plan(x, new double[80], false, false, false).enabled().contains(JOINT_FREQUENCIES));
        assertTrue(config.plan(x, y, false, false, false).enabled().contains(FREQUENCY_MODULATION));
    }

    @Test void automaticProvidersLeaveRoomForExplicitAndCustomChoices() {
        var x = samples(80);
        var y = Arrays.stream(x).mapToDouble(row -> Math.sin(row[0]*12)).toArray();
        var builder = ScientificSearch.builder().profile(SearchProfile.EXPERIMENTAL);
        var plan = builder.build().plan(x, y, false, false, false);
        assertEquals(EquationCandidatePipeline.MAX_PROVIDERS, SearchRegistry.providers(plan.enabled()).size());
        assertTrue(plan.decisions().stream().anyMatch(d -> !d.active() && d.reason().contains("capacity")));
        var requested = builder.enable(VALIDATION_GUIDED).disable(ADAPTIVE_BRANCHES)
                .providerFactory(AdaptiveBranchCandidates::new).build().plan(x, y, false, false, false);
        assertEquals(EquationCandidatePipeline.MAX_PROVIDERS - 1, SearchRegistry.providers(requested.enabled()).size());
        assertTrue(requested.enabled().contains(VALIDATION_GUIDED));
        assertFalse(requested.enabled().contains(ADAPTIVE_BRANCHES));
        var all = ScientificSearch.builder().capabilities(EnumSet.allOf(SearchCapability.class)).build();
        assertThrows(IllegalArgumentException.class, () -> all.plan(x, y, false, false, false));
    }

    @Test void namedProviderIsWiredToThePipeline() {
        var x = samples(24);
        var result = ScientificSearch.builder().capabilities(EnumSet.of(VALIDATION_GUIDED))
                .build().discover(x, targets(x));
        assertEquals(Set.of(VALIDATION_GUIDED), result.plan().enabled());
        assertTrue(result.run().evidence().optionalWork().isPresent());
    }

    @Test void oneDeadlineIncludesProviderAndRefinement() {
        var calls = new AtomicInteger();
        var x = samples(32);
        var search = ScientificSearch.builder().enable(SYMBOLIC_CONSTANTS).cpuBudget(Duration.ZERO)
                .provider(new EquationCandidateProvider() {
                    @Override public String id() { return "never"; }
                    @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                        calls.incrementAndGet();
                        return List.of();
                    }
                }).build();
        var result = search.discover(x, targets(x));
        assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, result.run().evidence().termination());
        assertEquals(0, calls.get());
        assertTrue(result.archive().isEmpty());
        var clock = new AtomicLong();
        var timeout = new EquationSearchDeadline(5, clock::get, null);
        var both = new EquationSearchDeadline(15, clock::get, timeout);
        clock.set(4);
        assertEquals(1, both.remainingNanos());
        clock.set(5);
        assertTrue(both.stopRequested());
        assertEquals(0, both.remainingNanos());
        assertThrows(IllegalArgumentException.class, () -> ScientificSearch.builder().cpuBudget(Duration.ofNanos(-1)).build());
    }

    @Test void repeatedSearchCreatesFreshProviderState() {
        var count = new AtomicInteger();
        var config = ScientificSearch.builder().capabilities(Set.of()).providerFactory(() -> {
            count.incrementAndGet();
            return new ValidationGuidedSearch();
        }).build();
        var x = samples(24);
        for (int i = 0; i < 2; i++) {
            var run = config.discover(x, targets(x)).run();
            assertTrue(run.evidence().optionalWork().isPresent());
        }
        assertEquals(2, count.get());
    }
}
