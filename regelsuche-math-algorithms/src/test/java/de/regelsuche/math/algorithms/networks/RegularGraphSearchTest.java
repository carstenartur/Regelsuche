package de.regelsuche.math.algorithms.networks;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.Edge;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.Positivity;
import de.regelsuche.math.algorithms.networks.RegularGraphSearch.Problem;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RegularGraphSearchTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000_000, 200_000, 30_000);

    @Test void completeSmallSearchMatchesAnIndependentSubsetAndDeterminantOracle() {
        for (boolean forbid : new boolean[] {false, true}) {
            var edges = complete(6);
            if (forbid) edges.removeFirst();
            var source = Problem.strictRamanujan(6, 3, edges);
            var expected = oracle(source);
            var result = RegularGraphSearch.search(source, 128, LIMITS, () -> false);
            assertEquals(RegularGraphSearch.Status.OPTIMAL, result.status(), result.reason());
            assertEquals(expected.best, result.graph().orElseThrow().cost());
            assertEquals(expected.regular, result.enumeration().orElseThrow().regularCandidates());
            assertEquals(expected.admissible, result.enumeration().orElseThrow().admissibleCandidates());
            assertTrue(RegularGraphVerifier.verify(source, result.graph().orElseThrow(), LIMITS, () -> false).valid());
            assertTrue(RegularGraphVerifier.verifyOptimality(source, result.enumeration().orElseThrow(), 128, LIMITS, () -> false).valid());
            if (!forbid) { assertEquals(70, expected.regular); assertEquals(60, expected.admissible); }
        }
    }

    @Test void exactBoundaryAndTinyPositiveSlackAreDecidedWithoutAHeuristicThreshold() {
        var edges = complete(4);
        var matrix = adjacency(4, edges);
        var semidefinite = new Problem(4, 3, edges, ExactRational.ONE, Positivity.SEMIDEFINITE);
        var strict = new Problem(4, 3, edges, ExactRational.ONE, Positivity.DEFINITE);
        assertEquals(RegularGraphSearch.Status.FEASIBLE, RegularGraphSearch.certify(semidefinite, matrix, LIMITS, () -> false).status());
        assertEquals(RegularGraphSearch.Status.INVALID, RegularGraphSearch.certify(strict, matrix, LIMITS, () -> false).status());
        var tiny = new Problem(4, 3, edges, ExactRational.parse("1000000000000000001/1000000000000000000"), Positivity.DEFINITE);
        assertEquals(RegularGraphSearch.Status.FEASIBLE, RegularGraphSearch.certify(tiny, matrix, LIMITS, () -> false).status());
    }

    @Test void bipartiteAndDisconnectedRegularGraphsFailTheNontrivialSpectrumBound() {
        var bipartite = new ArrayList<Edge>();
        for (int u = 0; u < 3; u++) for (int v = 3; v < 6; v++) bipartite.add(new Edge(u, v, ExactRational.ONE));
        var disjoint = new ArrayList<Edge>();
        for (int base : new int[] {0, 4}) for (int u = base; u < base + 4; u++)
            for (int v = u + 1; v < base + 4; v++) disjoint.add(new Edge(u, v, ExactRational.ONE));
        for (var problem : List.of(Problem.strictRamanujan(6, 3, bipartite), Problem.strictRamanujan(8, 3, disjoint))) {
            var result = RegularGraphSearch.search(problem, 8, LIMITS, () -> false);
            assertEquals(RegularGraphSearch.Status.EMPTY, result.status(), result.reason());
            assertTrue(result.graph().isEmpty());
            assertEquals(1, result.enumeration().orElseThrow().regularCandidates());
        }
    }

    @Test void stoppedSearchKeepsOnlyVerifiedFeasibilityAndRejectsChangedSources() {
        var source = Problem.strictRamanujan(6, 3, complete(6));
        var result = RegularGraphSearch.search(source, 3, LIMITS, () -> false);
        assertEquals(RegularGraphSearch.Status.FEASIBLE, result.status(), result.reason());
        assertEquals("CANDIDATE_LIMIT", result.reason());
        assertTrue(result.enumeration().isEmpty());
        var graph = result.graph().orElseThrow();
        var changed = new Problem(6, 3, source.permittedEdges(), ExactRational.integer(7), Positivity.DEFINITE);
        assertFalse(RegularGraphVerifier.verify(changed, graph, LIMITS, () -> false).valid());
        var forged = new RegularGraphSearch.Certificate(source, graph.adjacency(), graph.cost().add(ExactRational.ONE), graph.restriction());
        assertFalse(RegularGraphVerifier.verify(source, forged, LIMITS, () -> false).valid());
        assertEquals("CANCELLED", RegularGraphSearch.search(source, 128, LIMITS, () -> true).reason());
        assertEquals("TERM_LIMIT", RegularGraphSearch.search(source, 128, new IterationLimits(1000, 2, 10_000), () -> false).reason());
    }

    @Test void otherDegreesInclusiveBoundsAndImpossibleClassesAreExhaustedExactly() {
        for (int n : new int[] {5, 6}) {
            var source = Problem.strictRamanujan(n, 4, complete(n));
            var result = RegularGraphSearch.search(source, 128, LIMITS, () -> false);
            assertEquals(RegularGraphSearch.Status.OPTIMAL, result.status(), result.reason());
            assertEquals(n == 5 ? 1 : 15, result.enumeration().orElseThrow().regularCandidates());
        }
        var psd = new Problem(6, 3, complete(6), ExactRational.integer(4), Positivity.SEMIDEFINITE);
        var boundary = RegularGraphSearch.search(psd, 128, LIMITS, () -> false);
        assertEquals(RegularGraphSearch.Status.OPTIMAL, boundary.status(), boundary.reason());
        assertEquals(60, boundary.enumeration().orElseThrow().admissibleCandidates());
        var strict = new Problem(6, 3, complete(6), ExactRational.integer(4), Positivity.DEFINITE);
        assertEquals(RegularGraphSearch.Status.EMPTY, RegularGraphSearch.search(strict, 128, LIMITS, () -> false).status());
        var missing = complete(4); missing.removeFirst();
        for (var impossible : List.of(Problem.strictRamanujan(4, 3, missing), Problem.strictRamanujan(5, 3, complete(5)))) {
            var result = RegularGraphSearch.search(impossible, 16, LIMITS, () -> false);
            assertEquals(RegularGraphSearch.Status.EMPTY, result.status(), result.reason());
            assertEquals(0, result.enumeration().orElseThrow().regularCandidates());
        }
    }

    @Test void spectralFactorAndCompletenessEvidenceMutationsAreRejected() {
        var source = Problem.strictRamanujan(4, 3, complete(4));
        var result = RegularGraphSearch.search(source, 16, LIMITS, () -> false);
        var certificate = result.graph().orElseThrow();
        var changedBound = new Problem(4, 3, source.permittedEdges(), ExactRational.integer(7), Positivity.DEFINITE);
        var forgedBound = new RegularGraphSearch.Certificate(changedBound, certificate.adjacency(), certificate.cost(), certificate.restriction());
        assertFalse(RegularGraphVerifier.verify(changedBound, forgedBound, LIMITS, () -> false).valid());
        var diagonal = new ArrayList<>(certificate.restriction().diagonal()); diagonal.set(0, ExactRational.ZERO);
        var forgedFactor = new de.regelsuche.math.algorithms.positivity.FiniteSpectralGap.Factorization(certificate.restriction().lower(), diagonal);
        assertFalse(RegularGraphVerifier.verify(source, new RegularGraphSearch.Certificate(source, certificate.adjacency(), certificate.cost(), forgedFactor), LIMITS, () -> false).valid());
        var enumeration = result.enumeration().orElseThrow();
        var wrongCount = new RegularGraphSearch.EnumerationCertificate(source, Optional.of(certificate), 2, 1);
        assertFalse(RegularGraphVerifier.verifyOptimality(source, wrongCount, 16, LIMITS, () -> false).valid());
        var wrongEmpty = new RegularGraphSearch.EnumerationCertificate(source, Optional.empty(), 1, 0);
        assertFalse(RegularGraphVerifier.verifyOptimality(source, wrongEmpty, 16, LIMITS, () -> false).valid());
        assertEquals(RegularGraphVerifier.Status.UNAVAILABLE, RegularGraphVerifier.verifyOptimality(source, enumeration, 16, LIMITS, () -> true).status());
        var changedCost = new ArrayList<>(source.permittedEdges());
        var edge = changedCost.getFirst(); changedCost.set(0, new Edge(edge.u(), edge.v(), edge.cost().add(ExactRational.ONE)));
        assertFalse(RegularGraphVerifier.verify(Problem.strictRamanujan(4, 3, changedCost), certificate, LIMITS, () -> false).valid());
    }

    @Test void resourceBoundariesDoNotAssertInfeasibility() {
        var source = Problem.strictRamanujan(4, 3, complete(4));
        assertEquals("WORK_LIMIT", RegularGraphSearch.search(source, 16, new IterationLimits(1, 50_000, 20_000), () -> false).reason());
        var slow = RegularGraphSearch.search(source, 16, new IterationLimits(1_000_000, 50_000, 1), () -> {
            java.util.concurrent.locks.LockSupport.parkNanos(5_000_000); return false;
        });
        assertEquals("TIME_LIMIT", slow.reason());
        assertTrue(slow.enumeration().isEmpty());
        var expensive = new ArrayList<>(source.permittedEdges());
        var edge = expensive.getFirst();
        expensive.set(0, new Edge(edge.u(), edge.v(), ExactRational.integer(java.math.BigInteger.ONE.shiftLeft(IterationLimits.MAX_RUNTIME_BITS))));
        assertEquals("RUNTIME_BIT_LIMIT", RegularGraphSearch.search(Problem.strictRamanujan(4, 3, expensive), 16, LIMITS, () -> false).reason());
    }

    static ArrayList<Edge> complete(int n) {
        var edges = new ArrayList<Edge>();
        for (int u = 0; u < n; u++) for (int v = u + 1; v < n; v++)
            edges.add(new Edge(u, v, ExactRational.integer(((u + 2) * (v + 3)) % 7 - 2).divide(ExactRational.integer(3))));
        return edges;
    }

    static List<List<Integer>> adjacency(int n, List<Edge> selected) {
        var rows = new ArrayList<List<Integer>>();
        for (int u = 0; u < n; u++) {
            var row = new ArrayList<Integer>();
            for (int v = 0; v < n; v++) {
                final int a = Math.min(u, v), b = Math.max(u, v);
                row.add(selected.stream().anyMatch(edge -> edge.u() == a && edge.v() == b) ? 1 : 0);
            }
            rows.add(List.copyOf(row));
        }
        return List.copyOf(rows);
    }

    private record Oracle(long regular, long admissible, ExactRational best) {}

    private static Oracle oracle(Problem source) {
        long regular = 0, admissible = 0;
        ExactRational best = null;
        int n = source.vertexCount(), m = source.permittedEdges().size();
        for (int mask = 0; mask < (1 << m); mask++) {
            int[][] a = new int[n][n];
            int[] degrees = new int[n];
            var cost = ExactRational.ZERO;
            for (int e = 0; e < m; e++) if ((mask & (1 << e)) != 0) {
                var edge = source.permittedEdges().get(e);
                a[edge.u()][edge.v()] = a[edge.v()][edge.u()] = 1;
                degrees[edge.u()]++; degrees[edge.v()]++; cost = cost.add(edge.cost());
            }
            if (java.util.Arrays.stream(degrees).anyMatch(d -> d != source.degree())) continue;
            regular++;
            var q = new ExactRational[n - 1][n - 1];
            for (int i = 0; i < n - 1; i++) for (int j = 0; j < n - 1; j++) {
                int square = 0;
                for (int k = 0; k < n; k++) square += (a[k][i] - a[k][n - 1]) * (a[k][j] - a[k][n - 1]);
                q[i][j] = source.squaredBound().multiply(ExactRational.integer(i == j ? 2 : 1)).subtract(ExactRational.integer(square));
            }
            boolean pd = true;
            for (int size = 1; size < n; size++) if (determinant(q, size).signum() <= 0) { pd = false; break; }
            if (!pd) continue;
            admissible++;
            if (best == null || cost.compareTo(best) < 0) best = cost;
        }
        return new Oracle(regular, admissible, best);
    }

    private static ExactRational determinant(ExactRational[][] matrix, int n) {
        if (n == 1) return matrix[0][0];
        var result = ExactRational.ZERO;
        for (int column = 0; column < n; column++) {
            var minor = new ExactRational[n - 1][n - 1];
            for (int row = 1; row < n; row++) {
                int out = 0;
                for (int j = 0; j < n; j++) if (j != column) minor[row - 1][out++] = matrix[row][j];
            }
            var term = matrix[0][column].multiply(determinant(minor, n - 1));
            result = column % 2 == 0 ? result.add(term) : result.subtract(term);
        }
        return result;
    }
}
