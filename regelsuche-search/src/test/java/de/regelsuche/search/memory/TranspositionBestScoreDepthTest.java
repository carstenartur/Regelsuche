package de.regelsuche.search.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TranspositionBestScoreDepthTest {

    private static TranspositionEntry entry(int score, int depth, String path) {
        return new TranspositionEntry("h", "x", score, depth, path, Set.of("r"), 1,
            Instant.EPOCH, Instant.EPOCH);
    }

    @Test
    void scoreAndDepthRemainAssociatedForAllObservationOrders() {
        var observations = new TranspositionEntry[]{
            entry(10, 1, "shallow-worse"), entry(5, 10, "deep-best"), entry(5, 2, "shorter-best")};
        for (int first = 0; first < observations.length; first++) {
            for (int second = 0; second < observations.length; second++) {
                if (first == second) {
                    continue;
                }
                var table = new InMemoryTranspositionTable();
                table.record(observations[first]);
                table.record(observations[second]);
                var result = table.record(observations[3 - first - second]);
                assertEquals(5, result.bestScore());
                assertEquals(2, result.bestScoreDepth());
                assertEquals(1, result.minDepthSeen());
                assertEquals("shorter-best", result.bestKnownPathId());
                assertEquals(3, result.visitCount());
            }
        }
    }

    @Test
    void legacyDepthIsUnknownAndMissingPathNeverInheritsWorseScore() {
        var legacy = new TranspositionEntry("h", "x", 5, 1, "old", Set.of("r"), 7,
            Instant.EPOCH, Instant.EPOCH);
        assertEquals(-1, legacy.bestScoreDepth());
        var refreshed = legacy.merge(entry(5, 8, "known"));
        assertEquals(8, refreshed.bestScoreDepth());
        assertEquals(1, refreshed.minDepthSeen());
        assertEquals("known", refreshed.bestKnownPathId());
        assertEquals(8, refreshed.visitCount());
        var better = refreshed.merge(entry(3, 10, null));
        assertEquals(3, better.bestScore());
        assertEquals(10, better.bestScoreDepth());
        assertTrue(better.bestKnownPathId().isEmpty());
        assertEquals("filled", better.merge(entry(3, 10, "filled")).bestKnownPathId());
    }

    @Test
    void mergedSummaryCannotPassItsGlobalMinimumOffAsBestScoreDepth() {
        var aggregate = entry(5, 10, "deep").merge(entry(10, 1, "shallow"));
        assertEquals("shorter", entry(5, 2, "shorter").merge(aggregate).bestKnownPathId());
        assertEquals(10, entry(10, 1, "shallow").merge(aggregate).bestScoreDepth());
        assertThrows(IllegalArgumentException.class, () -> new TranspositionEntry(
            "h", "x", 5, 3, 2, "wrong", Set.of(), 1, Instant.EPOCH, Instant.EPOCH));
    }
}
