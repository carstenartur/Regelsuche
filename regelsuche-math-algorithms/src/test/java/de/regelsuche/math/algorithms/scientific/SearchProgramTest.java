package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SearchProgramTest {
    private static final String HEADER = "search check : Search := by\nbudget 10000\n";
    private final double[][] x = {{0}, {1}, {2}, {3}, {4}, {5}, {6}, {7}};
    private final double[] y = {1, 4, 9, 16, 25, 36, 49, 64};

    @Test void rulesAreMeasuredAndEveryAdmissionHasAWinner() {
        var flow = SearchFlow.parse(HEADER + """
                let z : Real := x0 + 1
                rule square (z : Real) : z * z = z ^ 2
                watch z
                offer z * z
                """);
        var trace = new SearchTrace();
        var pool = trace.run(() -> flow.fit(x, y));
        assertEquals(4, pool.entries().size());
        assertEquals(0, pool.bestKnown().orElseThrow().knownRmse());
        assertEquals(2, pool.entries().get(1).formula().directOperationCount());
        assertEquals(4, trace.decisions().size());
        assertEquals(1, trace.decisions().stream().filter(d -> d.disposition().reason().equals("SELECTED")).count());
        var watch = flow.bindings().get(2).formula();
        var d = trace.diagnose(watch, flow.language(), pool, x, y);
        assertTrue(d.observations().isEmpty());
        assertTrue(d.excessRmse() > 0);
        assertEquals("ACCEPTABLE", d.sharedGate());
        trace.run(() -> flow.fit(x, y));
        assertEquals(8, trace.decisions().size());
    }

    @Test void syntaxAndJavaConstrainOutputs() {
        var trace = new SearchTrace();
        var flow = SearchFlow.parse(HEADER + "allow add multiply\noffer sin(x0)\noffer x0 * x0\nrun polynomial 500");
        assertEquals(flow.language(), flow.withOperators(EnumSet.of(FormulaOperator.ADD, FormulaOperator.MULTIPLY)).language());
        var pool = trace.run(() -> flow.fit(x, y));
        assertTrue(pool.entries().stream().allMatch(e -> flow.language().allows(e.formula())));
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("GRAMMAR")));
        assertEquals("GRAMMAR", trace.diagnose(ScientificFormula.input(0).sin(), flow.language(), pool, x, y).sharedGate());
        assertEquals(1, flow.withOperators(Set.of()).fit(x, y).entries().size());
    }

    @Test void roundTripPreservesBinaryValuesAndSigns() {
        var z = ScientificFormula.input(0).subtract(ScientificFormula.literal(Math.PI)).sin();
        for (var f : List.of(z.multiply(z), z.pow(ScientificFormula.literal(2)), ScientificFormula.literal(-0.0))) {
            var replay = SearchFlow.parse(f.searchSource()).bindings().getFirst().formula();
            assertEquals(f.tree(), replay.tree());
            for (var row : x) assertEquals(Double.doubleToRawLongBits(f.applyAsDouble(row)),
                    Double.doubleToRawLongBits(replay.applyAsDouble(row)));
        }
    }

    @Test void fullBasisAndReplay() {
        var pool = SearchFlow.parse(HEADER + "run polynomial 1000").fit(x, y);
        var best = pool.bestKnown().orElseThrow();
        assertTrue(best.knownRmse() < 1e-10);
        assertEquals(best.knownRmse(), SearchFlow.parse(best.formula().searchSource())
                .fit(x, y).bestKnown().orElseThrow().knownRmse());
    }

    @Test void invalidProgramsFailClosed() {
        for (String line : List.of("rule bad (x0 : Real) (h : x0 > 0) : x0 = x0", "offer z", "let z : Real := z", "offer multiply(x0)",
                "offer f64_7ff0000000000000", "allow sin\nallow cos\noffer x0", "watch x0", "offer x2"))
            assertThrows(IllegalArgumentException.class, () -> SearchFlow.parse(HEADER + line).fit(x, y), line);
    }
}
