package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class RegionCompressionTest {
    private static final String HEADER = "search exact : Search := by\nbudget 9000\n";
    private final double[][] x = {{0}, {1}, {2}, {3}};

    @Test void shareReusesAnInteriorThresholdAndKeepsTheOriginal() {
        var trace = new SearchTrace();
        var plan = SearchFlow.parse(HEADER + "run partition 3000\nrun share 1000");
        var result = trace.run(() -> plan.fit(x, new double[]{1,1,2,2}));
        assertEquals(11, result.bestKnown().orElseThrow().formula().boundedOperationCount());
        assertEquals(15, result.entries().get(1).formula().boundedOperationCount());
        assertEquals(result.entries().size(), trace.decisions().size());
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("BIT_EXACT") && e.parent() > 0));
        assertEquals(plan, plan.only(SearchFlow.Operation.SHARE));
    }

    @Test void sharingCannotDropTheClosedEndpoint() {
        var result = SearchFlow.parse(HEADER + "offer split(x0, 1, 1, 2)\nrun share 1000")
                .fit(x, new double[]{1,1,2,2});
        assertEquals(15, result.bestKnown().orElseThrow().formula().boundedOperationCount());
        assertEquals(1, result.bestKnown().orElseThrow().formula().applyAsDouble(x[1]));
    }

    @Test void mergeCoalescesPlateausAcrossBranches() {
        var pool = SearchFlow.parse(HEADER + """
                offer split(x0, 0.5, 1, split(x0, 1.5, 1, 2))
                run merge 1000
                """).fit(x, new double[]{1,1,2,2});
        var best = pool.bestKnown().orElseThrow();
        assertEquals("compress/merge", best.stage());
        assertEquals(15, best.formula().boundedOperationCount());
        assertEquals(0, best.knownRmse());
    }

    @Test void localModelReproducesPredictionsRatherThanRefittingTargets() {
        var pool = SearchFlow.parse(HEADER + """
                offer split(x0, 1.5, split(x0, 0.5, 1, 3), split(x0, 2.5, 5, 7))
                run local 1000
                """).fit(x, new double[]{1.1,3,5,7});
        var best = pool.bestKnown().orElseThrow();
        assertEquals("compress/local", best.stage());
        assertEquals(2, best.formula().boundedOperationCount());
        assertEquals(pool.entries().get(1).knownRmse(), best.knownRmse());
        var replay = SearchFlow.parse(best.formula().searchSource()).bindings().getFirst().formula();
        for (var row : x) assertEquals(2*row[0]+1, replay.applyAsDouble(row));
    }

    @Test void compressedExpressionsRespectTheGrammar() {
        var pool = SearchFlow.parse(HEADER + "offer x0 + x0\nrun local 1000")
                .withOperators(Set.of(FormulaOperator.ADD)).fit(x, new double[]{0,2,4,6});
        assertEquals(2, pool.entries().size());
        assertEquals(0, pool.bestKnown().orElseThrow().knownRmse());
    }

    @Test void cumulativeStagesAreBitExactAndNeverIncreaseEitherCost() {
        var plan = SearchFlow.parse(HEADER + """
                run partition 3000
                run share 1000
                run merge 1000
                run local 1000
                """);
        var pool = plan.fit(x, new double[]{1,3,5,7});
        var before = pool.entries().stream().filter(e -> e.stage().equals("partition/4")).findFirst().orElseThrow();
        for (var e : pool.entries()) if (e.stage().startsWith("compress/")) {
            for (var row : x) assertEquals(Double.doubleToRawLongBits(before.formula().applyAsDouble(row)),
                    Double.doubleToRawLongBits(e.formula().applyAsDouble(row)));
            assertTrue(e.formula().boundedOperationCount() < before.formula().boundedOperationCount());
            assertTrue(e.formula().directOperationCount() <= before.formula().directOperationCount());
            before = e;
        }
        assertEquals(2, pool.bestKnown().orElseThrow().formula().boundedOperationCount());
    }
}
