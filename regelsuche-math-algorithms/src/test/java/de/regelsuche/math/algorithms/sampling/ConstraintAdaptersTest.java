package de.regelsuche.math.algorithms.sampling;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.combinatorics.FiniteConstraintCounter;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.CellBounds;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.Edge;
import de.regelsuche.math.algorithms.sampling.ConstraintAdapters.TableSource;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConstraintAdaptersTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000_000, 500_000, 30_000);

    @Test void graphDegreesAreAnAdapterToTheGeneralSamplerOnDifferentSizes() {
        for (int n : new int[] {4, 5}) {
            var edges = new ArrayList<Edge>();
            for (int u = 0; u < n; u++) for (int v = u + 1; v < n; v++) edges.add(new Edge(u, v));
            var degrees = new ArrayList<Integer>();
            for (int vertex = 0; vertex < n; vertex++) degrees.add(n == 4 ? 1 : 2);
            var source = new ConstraintAdapters.DegreeSource(n, edges, degrees);
            var encoded = ConstraintAdapters.degrees(source, LIMITS, () -> false);
            assertTrue(encoded.verified(), encoded.reason());
            var encoding = encoded.encoding().orElseThrow();
            assertTrue(ConstraintAdapterVerifier.verifyDegrees(source, encoding, LIMITS, () -> false).valid());
            var count = FiniteConstraintCounter.count(encoding.law().problem(), LIMITS, () -> false).count().orElseThrow();
            assertEquals(BigInteger.valueOf(n == 4 ? 3 : 12), count);
            var seen = new HashSet<List<Boolean>>();
            for (int rank = 0; rank < count.intValueExact(); rank++) {
                var sample = ConditionalCountSampler.unrank(encoding.law(), BigInteger.valueOf(rank), 32, LIMITS, () -> false)
                    .certificate().orElseThrow();
                assertTrue(seen.add(sample.assignment()));
                int[] actual = new int[n];
                for (int e = 0; e < edges.size(); e++) if (sample.assignment().get(e)) {
                    actual[edges.get(e).u()]++; actual[edges.get(e).v()]++;
                }
                for (int vertex = 0; vertex < n; vertex++) assertEquals(degrees.get(vertex).intValue(), actual[vertex]);
            }
        }
    }

    @Test void integerTableBoundsZerosAndDifferentMarginsDefineDifferentCompleteLaws() {
        var loose = new CellBounds(0, 2);
        var binary = new CellBounds(0, 1);
        var sources = List.of(
            new TableSource(List.of(2, 2), List.of(2, 2), List.of(List.of(loose, loose), List.of(loose, loose))),
            new TableSource(List.of(2, 2), List.of(2, 2), List.of(List.of(new CellBounds(0, 0), loose), List.of(loose, loose))),
            new TableSource(List.of(2, 2), List.of(2, 2), List.of(List.of(new CellBounds(1, 2), loose), List.of(loose, loose))),
            new TableSource(List.of(2, 1), List.of(1, 1, 1), List.of(List.of(binary, binary, binary), List.of(binary, binary, binary))));
        int[] counts = {3, 1, 2, 3};
        for (int i = 0; i < sources.size(); i++) {
            var lowered = ConstraintAdapters.fixedMargins(sources.get(i), LIMITS, () -> false);
            assertTrue(lowered.verified(), lowered.reason());
            var encoding = lowered.encoding().orElseThrow();
            assertEquals(BigInteger.valueOf(counts[i]), FiniteConstraintCounter.count(encoding.law().problem(), LIMITS, () -> false).count().orElseThrow());
            var seen = new HashSet<List<List<Integer>>>();
            for (int rank = 0; rank < counts[i]; rank++) {
                var sample = ConditionalCountSampler.unrank(encoding.law(), BigInteger.valueOf(rank), 32, LIMITS, () -> false)
                    .certificate().orElseThrow();
                var decoded = ConstraintAdapters.decodeTable(encoding, sample, LIMITS, () -> false);
                assertTrue(decoded.verified(), decoded.reason());
                var table = decoded.encoding().orElseThrow();
                assertTrue(seen.add(table));
                for (int row = 0; row < table.size(); row++) assertEquals(sources.get(i).rowTotals().get(row).intValue(),
                    table.get(row).stream().mapToInt(Integer::intValue).sum());
            }
            if (i == 0) {
                assertFalse(ConstraintAdapterVerifier.verifyTable(sources.get(1), encoding, LIMITS, () -> false).valid());
                var changedCells = new ArrayList<>(encoding.cells());
                changedCells.set(0, new ConstraintAdapters.BitCell(1, changedCells.getFirst().width()));
                var forged = new ConstraintAdapters.TableEncoding(encoding.source(), encoding.law(), changedCells);
                assertFalse(ConstraintAdapterVerifier.verifyTable(encoding.source(), forged, LIMITS, () -> false).valid());
            }
        }
    }

    @Test void contradictoryMarginsAreEmptyAndTooWideTablesRemainUnavailable() {
        var binary = new CellBounds(0, 1);
        var contradiction = new TableSource(List.of(0), List.of(1), List.of(List.of(binary)));
        var encoding = ConstraintAdapters.fixedMargins(contradiction, LIMITS, () -> false).encoding().orElseThrow();
        assertEquals(ConditionalCountSampler.Status.EMPTY, ConditionalCountSampler.sample(encoding.law(), () -> false, 8, LIMITS, () -> false).status());
        var tooWide = new TableSource(List.of(0), List.of(0), List.of(List.of(new CellBounds(0, 1 << 20))));
        assertEquals("WIDTH_LIMIT", ConstraintAdapters.fixedMargins(tooWide, LIMITS, () -> false).reason());
        assertEquals("CANCELLED", ConstraintAdapters.fixedMargins(contradiction, LIMITS, () -> true).reason());
    }
}
