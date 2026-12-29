package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchCapability.*;
import static org.junit.jupiter.api.Assertions.*;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SearchCostsTest {
    private static ScientificSearch.Result fit(ScientificSearch.Builder request) {
        double[] y = IntStream.rangeClosed(1, 48).asDoubleStream().toArray();
        double[][] x = IntStream.rangeClosed(1, 48).mapToObj(i -> new double[] {i}).toArray(double[][]::new);
        return request.build().discover(x, y);
    }

    private static SearchCosts.Entry entry(ScientificSearch.Result result, String name) {
        return result.costs().stream().filter(row -> row.procedure().equals(name)).findFirst().orElseThrow();
    }

    @Test void tracksProviderThroughFilteringAndSelectionByModelIdentity() {
        var provider = new EquationCandidateProvider() {
            @Override public String id() { return "example"; }

            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                var x = ScientificFormula.input(0);
                return List.of(x, x, ScientificFormula.input(1));
            }
        };
        var result = fit(ScientificSearch.builder().capabilities(Set.of()).provider(provider));
        var cost = entry(result, "provider:example");
        assertEquals(1, cost.calls());
        assertEquals(3, cost.generated());
        assertEquals(1, cost.admitted());
        assertEquals(1, cost.validated());
        assertTrue(cost.winner());
        assertFalse(entry(result, "fitting_mean").winner());
        assertEquals(result.run().result().ranked().size(), result.costs().stream()
                .mapToLong(SearchCosts.Entry::validated).sum());
        assertThrows(UnsupportedOperationException.class, () -> result.costs().clear());
        assertTrue(SearchCosts.snapshot().isEmpty());
    }

    @Test void distinguishesEnabledProceduresFromProceduresThatRan() {
        var baseline = fit(ScientificSearch.builder().capabilities(Set.of(UNIVARIATE, ADDITIVE_KNOTS)));
        assertEquals(1, entry(baseline, ADDITIVE_KNOTS.name()).calls());
        var base = entry(baseline, UNIVARIATE.name());
        assertTrue(base.generated() > 0);
        assertEquals(base.generated(), base.admitted());
        assertTrue(base.validated() <= base.admitted());
        var clock = ManagementFactory.getThreadMXBean();
        if (clock.isCurrentThreadCpuTimeSupported() && clock.isThreadCpuTimeEnabled() && !Thread.currentThread().isVirtual()) {
            assertTrue(base.cpuNanos() >= 0);
        } else {
            assertEquals(-1, base.cpuNanos());
        }

        var stopped = fit(ScientificSearch.builder().capabilities(Set.of(UNIVARIATE)).wallBudget(Duration.ZERO));
        assertTrue(stopped.costs().stream().noneMatch(cost -> cost.procedure().equals(UNIVARIATE.name())));
        var fallback = entry(stopped, "fitting_mean");
        assertTrue(fallback.winner());
        assertEquals(1, fallback.validated());
    }

    @Test void validationAttributesEqualModelsIndependentlyAndCountsOnlyFiniteScores() {
        var same = ScientificFormula.input(0);
        var a = new EquationModel("x", "x", 1, 0, same);
        var b = new EquationModel("x", "x", 1, 0, same);
        var invalid = new EquationModel("bad", "bad", 1, 0, row -> Double.NaN);
        assertEquals(a, b);
        try (var costs = SearchCosts.open()) {
            SearchCosts.generate(UNIVARIATE, () -> List.of(a, invalid));
            SearchCosts.generate(POWER_PRODUCTS, () -> List.of(b));
            var candidates = List.of(a, invalid, b);
            var ranked = ModelValidation.rank(candidates, new double[][] {{1}, {2}, {3}, {4}},
                    new double[] {1, 2, 3, 4}, new int[] {0, 1}, new int[] {2, 3});
            SearchCosts.validation(candidates, ranked);
            SearchCosts.winner(ranked.getFirst());
            var first = costs.entries().getFirst();
            assertEquals(2, first.admitted());
            assertEquals(1, first.validated());
            assertTrue(first.winner());
            assertEquals(1, costs.entries().getLast().validated());
            assertFalse(costs.entries().getLast().winner());
        }
    }

    @Test void nestedFailureRestoresOuterInvocationAndClearsThreadState() {
        try (var outer = SearchCosts.open()) {
            assertThrows(IllegalStateException.class, () -> SearchCosts.measure("outer", () -> {
                try (var inner = SearchCosts.open()) {
                    SearchCosts.measure("inner", () -> 1);
                    assertEquals("inner", inner.entries().getFirst().procedure());
                    throw new IllegalStateException("stop");
                }
            }));
            SearchCosts.measure("outer", () -> 2);
            assertEquals(1, outer.entries().size());
            assertEquals(2, outer.entries().getFirst().calls());
        }
        assertTrue(SearchCosts.snapshot().isEmpty());
    }
}
