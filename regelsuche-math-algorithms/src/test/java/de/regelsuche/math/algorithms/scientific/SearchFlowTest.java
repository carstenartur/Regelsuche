package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SearchFlowTest {
    private final double[][] x = IntStream.range(0, 40).mapToObj(i -> new double[]{i / 40.0}).toArray(double[][]::new);
    private final double[] y = Arrays.stream(x).mapToDouble(a -> 2 * a[0] + 1).toArray();

    @Test void plansAreDataAndCanBeIsolated() {
        var flow = SearchFlow.parse("fit all 1000\nstructure 80\nadaptive 800");
        var one = flow.only(SearchFlow.Operation.ADAPTIVE);
        assertEquals(SearchFlow.parse("fit all 1000\nadaptive 800"), one);
        assertEquals(2, flow.steps().size());
        assertThrows(UnsupportedOperationException.class, () -> one.steps().clear());
        for (String invalid : List.of("", "fit all 3", "fit all -1\nlearned 1", "fit all 4\nstructure 0",
                "fit all 5\nlearned 1\nLEARNED 1", "fit all 50\nunknown 1", "fit all 4\nlearned 1 extra",
                "fit all 4\nstructure 3600001", "fit test 10\nadaptive 5"))
            assertThrows(IllegalArgumentException.class, () -> SearchFlow.parse(invalid));
    }

    @Test void rejectedInputDoesNotDependOnWhetherTheStageRuns() {
        var plan = SearchFlow.parse("fit all 1000\nsymbolic 800");
        var cancelled = EquationSearchDeadline.afterMillis(0);
        assertThrows(IllegalArgumentException.class, () -> plan.fit(new double[7][1], new double[7], cancelled));
        y[9] = Double.NaN;
        assertThrows(IllegalArgumentException.class, () -> plan.fit(x, y));
        y[9] = 0;
        x[9][0] = Double.POSITIVE_INFINITY;
        assertThrows(IllegalArgumentException.class, () -> plan.fit(x, y));
    }

    @Test void cancelledSearchStillExplainsTheFallback() {
        var trace = new SearchTrace();
        var plan = SearchFlow.parse("fit all 1000\nstructure 300\nlearned 300");
        var answer = trace.run(() -> plan.fit(x, y, EquationSearchDeadline.afterMillis(0)));
        assertEquals(1, answer.entries().size());
        assertEquals(2, trace.events().stream().filter(e -> e.reason().equals("SKIPPED")).count());
        assertEquals("SELECTED", trace.events().getLast().reason());
    }

    @Test void everyAdmissionHasExactlyOneDispositionAndCanBeReevaluatedOnEveryRow() {
        var trace = new SearchTrace();
        var plan = SearchFlow.parse("fit all 10000\nstructure 4000\nlearned 4000");
        var result = trace.run(() -> plan.fit(x, y));
        var admitted = trace.events().stream().filter(e -> e.reason().equals("ADMITTED")).toList();
        var reasons = Set.of("SELECTED", "TIE_BREAK", "HIGHER_RMSE");
        var decided = trace.events().stream().filter(e -> reasons.contains(e.reason())).toList();
        assertTrue(admitted.size() > 2);
        assertEquals(result.entries().size(), admitted.size());
        assertEquals(admitted.size(), decided.size());
        assertEquals(1, decided.stream().filter(e -> e.reason().equals("SELECTED")).count());
        for (int i = 0; i < admitted.size(); i++) {
            var a = admitted.get(i);
            assertEquals(a.id(), decided.get(i).id());
            assertEquals(a.stage(), decided.get(i).stage());
            double sse = 0;
            for (int j = 0; j < y.length; j++) {
                double d = trace.replay(a.id(), x[j]) - y[j];
                sse += d * d;
            }
            assertEquals(Math.sqrt(sse / y.length), a.score(), 1e-14);
            assertEquals(result.entries().get(i).knownRmse(), a.score());
        }
    }

    @Test void cancellationAfterTheFirstSymbolicScoreCannotDropTheMeasuredEntries() {
        var trace = new SearchTrace();
        var deadline = EquationSearchDeadline.unlimited();
        trace.breakAt(e -> e.reason().equals("ARCHIVED") && e.stage().equals("ordinary"), events -> deadline.cancel());
        var plan = SearchFlow.parse("fit all 30000\nsymbolic 30000");
        var leaders = trace.run(() -> plan.fit(x, y, deadline));
        assertTrue(deadline.stopRequested());
        var measured = trace.events().stream().filter(e -> e.reason().equals("ARCHIVED") && e.stage().equals("ordinary"))
                .map(SearchTrace.Event::id).toList();
        assertFalse(measured.isEmpty());
        assertEquals(measured, trace.events().stream().filter(e -> e.reason().equals("ADMITTED")
                && e.stage().equals("flow/symbolic/ordinary")).map(SearchTrace.Event::id).toList());
        assertEquals(leaders.bestOn(x, y, v -> v).orElseThrow().candidate(), leaders.bestKnown().orElseThrow());
    }

    @Test void fullFittingSlotsSeeAllRowsAndAnExactTiePrefersFewerOperations() {
        var rows = new double[2049][1];
        var targets = new double[rows.length];
        var domain = new GroupedFormulaSearch.Domain(new double[]{0}, new double[]{0});
        var sample = new GroupedFormulaSearch.Sample(rows, targets, domain);
        var study = new GroupedFormulaSearch.Study(sample, EquationSearchDeadline.unlimited());
        assertEquals(6, study.folds.size());
        assertTrue(study.folds.stream().allMatch(f -> f.train() == sample));
        assertEquals(2 * rows.length, study.folds.stream().mapToInt(f -> f.held().length).sum());
        var book = new FormulaLeaders.Book(rows, targets, domain, v -> v);
        var input = ScientificFormula.input(0);
        book.offer("complex", input.sin(), Double.NaN);
        var winner = book.offer("simple", input, Double.NaN);
        book.offer("equal", input, Double.NaN);
        assertSame(winner, book.snapshot().bestKnown().orElseThrow());
        assertSame(winner, book.snapshot().bestOn(rows, targets, v -> v).orElseThrow().candidate());
    }
}
