package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TermSearchTest {
    private final double[][] x = IntStream.range(0, 40).mapToObj(i -> new double[]{i / 20.0 - 1}).toArray(double[][]::new);
    private final double[] y = Arrays.stream(x).mapToDouble(a -> 2 * a[0] * a[0] * a[0] + 1).toArray();

    @Test void expansionAloneFitsACubicAndExplainsTheChoice() {
        var trace = new SearchTrace();
        var result = trace.run(() -> SearchFlow.parse("fit all 10000\nexpand 8000").fit(x, y));
        var best = result.bestKnown().orElseThrow();
        assertTrue(best.knownRmse() < 1e-12);
        var before = trace.events();
        var witness = trace.examine(best.formula(), x, y);
        assertEquals(best.knownRmse(), witness.rmse());
        assertEquals("ACCEPTABLE", witness.gate());
        assertTrue(witness.history().stream().anyMatch(e -> e.reason().equals("SELECTED")));
        assertTrue(trace.examine(ScientificFormula.literal(12345), x, y).history().isEmpty());
        assertEquals(before, trace.events());
    }

    @Test void witnessesSeparateRangeFromSize() {
        var trace = new SearchTrace();
        var f = ScientificFormula.input(0);
        assertEquals("DOMAIN", trace.examine(f.log(), x, y).gate());
        for (int i = 0; i < 10; i++) f = f.add(f);
        assertEquals("NODE_LIMIT", trace.examine(f, x, y).gate());
        assertThrows(IllegalArgumentException.class, () -> trace.examine(ScientificFormula.input(0), x, new double[1]));
    }

    @Test void basisConsumersRequireAnEarlierAdaptiveStep() {
        for (var operation : new String[]{"refit", "combine"}) {
            assertThrows(IllegalArgumentException.class, () -> SearchFlow.parse("fit all 5000\n" + operation + " 1"));
        }
        var plan = SearchFlow.parse("fit all 20000\nadaptive 5000\ncombine 5000\nrefit 5000\nexpand 2000");
        var trace = new SearchTrace();
        var result = trace.run(() -> plan.fit(x, y));
        assertEquals(2, plan.only(SearchFlow.Operation.REFIT).steps().size());
        assertEquals(2, plan.only(SearchFlow.Operation.COMBINE).steps().size());
        assertEquals(2, plan.only(SearchFlow.Operation.EXPAND).steps().size());
        assertEquals(1, SearchFlow.parse("fit all 1000\nexpand 500\nadaptive 500")
                .only(SearchFlow.Operation.EXPAND).steps().size());
        for (String stage : new String[]{"refit/", "combine/", "power/", "mixed/"})
            assertTrue(result.entries().stream().anyMatch(e -> e.stage().startsWith(stage)), stage);
        assertEquals(result.entries().size(), trace.events().stream().filter(e -> e.reason().equals("ADMITTED")).count());
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("REFITTED") && e.parent() > 0));
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("TERM_GAIN_SSE")));
        assertEquals(result.bestOn(x, y, v -> v).orElseThrow().candidate(), result.bestKnown().orElseThrow());
    }
}
