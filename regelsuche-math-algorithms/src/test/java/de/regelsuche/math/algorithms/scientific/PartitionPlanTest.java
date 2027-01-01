package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PartitionPlanTest {
    private static final String HEADER = "search regions : Search := by\nbudget 9000\n";
    private static final String RUN = "run partition 8000";

    @Test void splitHasClosedLeftSideAndCanBeComposedAndReplayed() {
        var plan = SearchFlow.parse(HEADER + """
                let z : Real := split(x0, 0, 3, 5)
                offer split(x1, 1, z, 7)
                """);
        var f = plan.bindings().getFirst().formula();
        var replay = SearchFlow.parse(f.searchSource()).bindings().getFirst().formula();
        for (var value : new ScientificFormula[]{f, replay}) {
            assertEquals(3, value.applyAsDouble(new double[]{-1, 1}));
            assertEquals(3, value.applyAsDouble(new double[]{0, 1}));
            assertEquals(5, value.applyAsDouble(new double[]{Double.MIN_VALUE, 1}));
            assertEquals(7, value.applyAsDouble(new double[]{1, 2}));
        }
    }

    @Test void duplicateCoordinatesAndZeroGainInteractions() {
        double[][] x = {{0,0},{0,1},{1,0},{1,1},{1,1}};
        double[] y = {0,1,1,-1,1};
        var trace = new SearchTrace();
        var flow = SearchFlow.parse(HEADER + RUN);
        var pool = trace.run(() -> flow.fit(x,y));
        var best = pool.bestKnown().orElseThrow();
        assertEquals(Math.sqrt(2.0/5), best.knownRmse(), 1e-12);
        assertEquals(0, best.formula().applyAsDouble(x[3]));
        assertEquals(pool.entries().size(), trace.decisions().size());
        var xor = flow.fit(new double[][]{{0,0},{0,1},{1,0},{1,1}}, new double[]{0,1,1,0});
        assertEquals(0, xor.bestKnown().orElseThrow().knownRmse());
    }

    @Test void forbiddenGatesAndInvalidSizesAreRejected() {
        var flow = SearchFlow.parse(HEADER + "offer split(x0, 0, 1, 2)\n" + RUN)
                .withOperators(Set.of(FormulaOperator.ADD, FormulaOperator.MULTIPLY, FormulaOperator.SUBTRACT));
        var pool = flow.fit(new double[][]{{0},{1}}, new double[]{1,2});
        assertEquals(1, pool.entries().size());
        assertEquals(8193,SearchFlow.parse(HEADER + "limit 8193\n" + RUN).operationLimit());
        assertThrows(IllegalArgumentException.class, () -> SearchFlow.parse(HEADER + "limit 0\n" + RUN));
        assertThrows(IllegalArgumentException.class, () -> SearchFlow.parse(HEADER + "limit 1\nlimit 2\n" + RUN));
    }

    @Test void tolerateSmallAbsoluteErrorEvenWhenTheBestTreeIsExact() {
        var pool = SearchFlow.parse(HEADER + RUN).fit(new double[][]{{0},{1}}, new double[]{0,1e-10});
        assertEquals(0, pool.bestKnown().orElseThrow().knownRmse());
        assertEquals("mean", pool.simplestWithinAbsolute(1e-9).orElseThrow().stage());
        assertEquals(pool.bestKnown(), pool.simplestWithinAbsolute(0));
        assertThrows(IllegalArgumentException.class, () -> pool.simplestWithinAbsolute(Double.NaN));
    }

    @Test void largerTreesAllowExplicitOptOut() {
        var x = IntStream.range(0, 160).mapToObj(i -> new double[]{i}).toArray(double[][]::new);
        var y = IntStream.range(0, 160).asDoubleStream().toArray();
        var plan = SearchFlow.parse(HEADER + "limit 8192\n" + RUN);
        var trace = new SearchTrace();
        var pool = trace.run(() -> plan.fit(x,y));
        var best = pool.bestKnown().orElseThrow();
        assertEquals(0, best.knownRmse());
        assertTrue(best.formula().directOperationCount() > 1024);
        assertEquals("ACCEPTABLE", trace.diagnose(best.formula(), plan, pool, x,y).sharedGate());
        assertEquals("ACCEPTABLE", trace.diagnose(best.formula(), plan.language(), pool, x,y).sharedGate());
        assertEquals(0, SearchFlow.parse(best.formula().searchSource()).fit(x,y).bestKnown().orElseThrow().knownRmse());
        assertTrue(SearchFlow.parse(HEADER + RUN).withOperationLimit(1024).fit(x,y).bestKnown().orElseThrow().knownRmse() > 0);
    }
}
