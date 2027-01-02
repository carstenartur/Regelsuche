package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.SearchFlow.Operation.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ScriptArchiveTest {
    private final double[][] x = IntStream.range(0, 40).mapToObj(i -> new double[]{i / 20.0 - 1}).toArray(double[][]::new);
    private final double[] y = Arrays.stream(x).mapToDouble(a -> 2 * a[0] * a[0] * a[0] + 1).toArray();

    private ScriptArchive run(ScriptArchive prior, SearchFlow.Operation operation) {
        return ScriptArchive.run(x, y, prior, new SearchFlow.Step(operation, 5000),
                EquationSearchDeadline.unlimited(), TransferLibrary.empty());
    }

    @Test void refitAndCombineAreIndependentBranchesOfTheAdaptiveBases() {
        var trace = new SearchTrace();
        trace.run(() -> {
            var initial = run(null, ADAPTIVE);
            assertFalse(initial.bases().isEmpty());
            assertThrows(UnsupportedOperationException.class, () -> initial.bases().clear());
            assertThrows(UnsupportedOperationException.class, () -> initial.bases().getFirst().terms().clear());
            var left = run(initial, REFIT);
            var right = run(initial, COMBINE);
            var both = left.union(right);
            assertEquals(initial.bases(), both.bases());
            assertTrue(both.leaders().entries().stream().anyMatch(e -> e.stage().startsWith("refit/")));
            assertTrue(both.leaders().entries().stream().anyMatch(e -> e.stage().startsWith("combine/")));
            assertFalse(right.leaders().entries().stream().anyMatch(e -> e.stage().startsWith("refit/")));
            assertEquals(left.leaders().entries().size() + right.leaders().entries().size()
                    - initial.leaders().entries().size(), both.leaders().entries().size());
            assertEquals(both, both.union(right));
            assertTrue(run(both, REFIT).leaders().entries().size() > both.leaders().entries().size());
            return both;
        });
        assertFalse(trace.decisions().isEmpty());
    }

    @Test void compressionForkPreservesSourceAndMatchesLegacySequence() {
        double[][] rows = {{0}, {1}, {2}, {3}};
        double[] targets = {1, 3, 5, 7};
        var plan = SearchFlow.parse("fit all 30000\npartition 5000\nshare 5000\nmerge 5000\nlocal 5000");
        var expected = plan.fit(rows, targets);
        ScriptArchive archive = null;
        for (var step : plan.steps()) {
            archive = ScriptArchive.run(rows, targets, archive, step, EquationSearchDeadline.unlimited(), TransferLibrary.empty());
        }
        var actual = archive.leaders();
        assertEquals(Set.of(SHARE, MERGE, LOCAL), archive.compression().enabled());
        assertSame(archive.compression().accepted(), actual.bestKnown().orElseThrow().formula());
        assertEquals(expected.entries().size(), actual.entries().size());
        for (int i = 0; i < actual.entries().size(); i++) {
            var a = actual.entries().get(i);
            var b = expected.entries().get(i);
            assertEquals(b.stage(), a.stage());
            assertEquals(b.knownRmse(), a.knownRmse());
            assertEquals(b.formula().directOperationCount(), a.formula().directOperationCount());
            for (var row : rows) assertEquals(b.formula().applyAsDouble(row), a.formula().applyAsDouble(row));
        }
    }

    @Test void singleOffersAreCheckedAndDoNotAcquireAnImplicitMean() {
        var bad = List.of(ScientificFormula.input(0).log(), ScientificFormula.input(1));
        for (var formula : bad) assertThrows(IllegalArgumentException.class, () -> ScriptArchive.offer(x, y, formula));
        var exact = ScriptArchive.offer(x, y, ScientificFormula.literal(1));
        var worse = ScriptArchive.offer(x, y, ScientificFormula.literal(100));
        assertEquals(1, exact.leaders().entries().size());
        var combined = exact.union(worse);
        assertEquals(exact.leaders().entries().getFirst().knownRmse(), combined.leaders().entries().getLast().runningMinimum());
        assertEquals(combined, combined.union(worse));
        var stopped = ScriptArchive.run(x, y, combined, new SearchFlow.Step(EXPAND, 5000),
                EquationSearchDeadline.afterMillis(0), TransferLibrary.empty());
        assertEquals(combined, stopped);
    }
}
