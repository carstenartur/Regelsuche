package de.regelsuche.sdk.optimization.networks;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.networks.RegularGraphSearch;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

class RegularGraphSdkTest {
    @Test void sdkSynthesizesCertifiesAndBindsTheExactSource() {
        var budget = new OptimizationBudget(5_000_000, 50_000, 32, 20_000);
        var edges = new ArrayList<RegularGraphSearch.Edge>();
        for (int u = 0; u < 4; u++) for (int v = u + 1; v < 4; v++)
            edges.add(new RegularGraphSearch.Edge(u, v, ExactRational.ONE));
        var source = RegularGraphSearch.Problem.strictRamanujan(4, 3, edges);
        var result = RegularGraphSdk.search(source, budget, CancellationToken.NONE);
        assertEquals(RegularGraphSearch.Status.OPTIMAL, result.status(), result.reason());
        var graph = result.graph().orElseThrow();
        assertEquals(ExactRational.integer(6), graph.cost());
        assertTrue(RegularGraphSdk.verify(source, graph, budget, CancellationToken.NONE).valid());
        assertTrue(RegularGraphSdk.verifyOptimality(source, result.enumeration().orElseThrow(), budget, CancellationToken.NONE).valid());
        assertEquals(RegularGraphSearch.Status.FEASIBLE, RegularGraphSdk.certify(source, graph.adjacency(), budget, CancellationToken.NONE).status());
        assertEquals("CANCELLED", RegularGraphSdk.search(source, budget, () -> true).reason());
    }
}
