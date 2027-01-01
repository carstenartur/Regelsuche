package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SearchTraceTest {
    private static final EquationCandidateBudget BUDGET = new EquationCandidateBudget(24, 31, 8, 6, 0,
            500_000, 1, 2, 31);
    private final double[][] x = new double[32][1];
    private final double[] y = new double[x.length];

    SearchTraceTest() {
        for (int i = 0; i < y.length; i++) {
            x[i][0] = i / 16.0 - 1;
            y[i] = 2 * Math.sin(x[i][0]) + 3;
        }
    }

    private EquationCandidatePipeline.Result search() {
        var provider = new EquationCandidateProvider() {
            @Override public String id() { return "test"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                var t = input(0);
                return List.of(t.sin(), input(0).sin(), t, t.cos(), t.log(), input(1));
            }
        };
        return EquationCandidatePipeline.fit(List.of(), x, y, Optional.empty(), List.of(provider), BUDGET,
                new SearchDiagnostics(false));
    }

    @Test void breakpointAndReplayUseTheActualRefitEvenAfterPruning() {
        var trace = new SearchTrace();
        int id = trace.watch(input(0).sin());
        int absent = trace.watch(input(0).exp());
        var pauses = new ArrayList<List<SearchTrace.Event>>();
        trace.breakAt(e -> e.reason().equals("POPULATION_LIMIT"), pauses::add);
        var traced = trace.run(this::search);
        assertEquals(search().models().getFirst().expression(), traced.models().getFirst().expression());
        assertTrue(trace.history(absent).isEmpty());
        assertTrue(trace.history(id).stream().anyMatch(e -> e.reason().equals("DUPLICATE")));
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("INVALID_TREE")));
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("NONFINITE_DOMAIN")));
        assertEquals(2, pauses.size());
        var dropped = pauses.getFirst().getLast();
        assertEquals(pauses.getFirst().size(), dropped.step());
        assertTrue(dropped.step() < trace.events().size());
        assertThrows(UnsupportedOperationException.class, pauses.getFirst()::clear);
        assertTrue(Double.isFinite(trace.replay(dropped.id(), 0.3)));
        var fit = trace.history(id).stream().filter(e -> e.reason().equals("FITTED_NMSE")).findFirst().orElseThrow();
        assertEquals(id, fit.parent());
        assertEquals(y[4], trace.replay(fit.id(), x[4]), 1e-10);
    }

    @Test void opaqueEvaluatorCannotAliasItsSymbolicTreeDuringReplay() {
        var trace = new SearchTrace();
        int tree = trace.watch(input(0));
        int opaque = trace.watch(input(0).withDirectEvaluator(row -> 2 * row[0], 1));
        assertEquals(tree, trace.watch(input(0)));
        assertEquals(2, trace.replay(tree, 2));
        assertEquals(4, trace.replay(opaque, 2));
    }

    @Test void recursiveMutationsLinkToAParentAndNestedScopesRestoreTheOuterTrace() {
        var outer = new SearchTrace();
        var inner = new SearchTrace();
        outer.run(() -> {
            assertThrows(IllegalStateException.class, () -> inner.run(() -> {
                search();
                throw new IllegalStateException();
            }));
            assertTrue(outer.events().isEmpty());
            return RecursiveFormulaSearch.search(new EquationCandidateContext(x, y, List.of(), BUDGET));
        });
        assertFalse(SearchTrace.active());
        assertTrue(outer.events().stream().anyMatch(e -> e.reason().equals("MUTATION") && e.parent() > 0));
        assertFalse(inner.events().isEmpty());
    }
}
