package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class SearchResourcesTest {
    private static final String HEADER = "search check : Search := by\nbudget 5000\n";
    private final double[][] x = {{0},{1},{2}};
    private final double[] y = {0,1,2};

    @Test void measuredStopPreservesBaselineAndScope() {
        var flow = SearchFlow.parse(HEADER+"offer x0");
        var trace = new SearchTrace();
        var pool = trace.run(() -> SearchResources.within(1, () -> flow.fit(x,y)));
        assertEquals(1,pool.entries().size());
        var e = trace.events().stream().filter(v -> v.reason().equals("ALLOCATION_LIMIT")).findFirst().orElseThrow();
        assertTrue(trace.usage(e.step()).allocatedBytes()>0);
        assertTrue(trace.usage(e.step()).heapBytes()>0);
        assertEquals(0,flow.fit(x,y).bestKnown().orElseThrow().knownRmse());
    }

    @Test void existingDeadlineObservesOnlyItsCallingThreadsCurrentScope() throws InterruptedException {
        var before = EquationSearchDeadline.unlimited();
        assertFalse(before.stopRequested());
        var other = new java.util.concurrent.atomic.AtomicBoolean();
        var thread = new Thread(() -> other.set(SearchResources.within(0, before::stopRequested)));
        thread.start();
        thread.join();
        assertTrue(other.get());
        assertEquals(EquationSearchDiagnostics.Termination.CANCELLED, before.termination());
        assertFalse(EquationSearchDeadline.unlimited().stopRequested());
    }

    @Test void expandedCountCrossesIntWithoutTruncation() {
        var f = ScientificFormula.input(0);
        for (int i=0;i<50;i++) f = f.add(f);
        assertEquals((1L << 50)-1,f.operationCountLong());
        assertEquals(50,f.shared().directOperationCount());
        var prepared = ScientificEvaluationPlan.prepare(f).orElseThrow();
        assertEquals(50,prepared.operationCount());
        assertEquals(Math.scalb(1.0,50),prepared.newEvaluator().applyAsDouble(new double[]{1}));
    }

    @Test void largeCountsDoNotCreateArtificialTies() {
        var source = new StringBuilder(HEADER+"let a0 : Real := x0 - x0\n");
        for (int i=1;i<=200;i++)
            source.append("let a").append(i).append(" : Real := a").append(i-1).append(" + a").append(i-1).append('\n');
        var plan = SearchFlow.parse(source+"offer a200 + x0\noffer a199 + x0");
        var trace = new SearchTrace();
        var winner = trace.run(() -> plan.fit(x,y)).bestKnown().orElseThrow();
        assertEquals(java.math.BigInteger.ONE.shiftLeft(200),winner.formula().exactOperationCount());
        assertEquals(201,winner.formula().directOperationCount());
        assertEquals(3,trace.decisions().size());
        assertEquals(1,plan.withOperationLimit(200).fit(x,y).entries().size());
    }

    @Test void largePartitionCanExceedFormerExpandedLimit() {
        var rows = java.util.stream.IntStream.range(0,600).mapToObj(i -> new double[]{i}).toArray(double[][]::new);
        var targets = java.util.stream.IntStream.range(0,600).asDoubleStream().toArray();
        var best = SearchFlow.parse(HEADER+"run partition 4500").fit(rows,targets).bestKnown().orElseThrow();
        assertTrue(best.formula().boundedOperationCount()>8192);
        assertEquals(0,best.knownRmse());
    }
}
