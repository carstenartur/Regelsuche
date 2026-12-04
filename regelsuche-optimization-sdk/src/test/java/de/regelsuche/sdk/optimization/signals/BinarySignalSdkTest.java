package de.regelsuche.sdk.optimization.signals;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.signals.BinarySignalSearch;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class BinarySignalSdkTest {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 1024, 30_000);

    @Test void exposesSourceBoundFiniteOptimaAndRespectsSdkCandidateCeiling() {
        var source = new BinarySignalSearch.Request(5, OptionalInt.empty(), 0, 4, 1);
        var result = BinarySignalSdk.search(source, BUDGET, CancellationToken.NONE);
        assertEquals(BinarySignalSearch.Status.COMPLETE_OPTIMUM, result.status());
        assertTrue(BinarySignalSdk.verify(source, result.certificate().orElseThrow(), BUDGET, CancellationToken.NONE).finiteOptimum());
        var changed = new BinarySignalSearch.Request(5, OptionalInt.empty(), 1, 4, 1);
        assertFalse(BinarySignalSdk.verify(changed, result.certificate().orElseThrow(), BUDGET, CancellationToken.NONE).valid());
        var large = new BinarySignalSearch.Request(11, OptionalInt.empty(), 0, 10, 0);
        var partial = BinarySignalSdk.search(large, BUDGET, CancellationToken.NONE);
        assertEquals(BinarySignalSearch.Status.BEST_SO_FAR, partial.status());
        assertEquals(1024, partial.candidatesChecked());
        assertEquals("CANDIDATE_LIMIT", partial.reason());
        assertFalse(partial.certificate().orElseThrow().complete());
        assertEquals("CANCELLED", BinarySignalSdk.search(source, BUDGET, () -> true).reason());
    }
}
