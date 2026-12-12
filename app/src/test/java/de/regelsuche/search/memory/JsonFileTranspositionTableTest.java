package de.regelsuche.search.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonFileTranspositionTableTest {

    @Test
    void roundTripPersistsEntries(@TempDir Path dir) throws Exception {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        try (var first = noop()) { /* placeholder */ }
        JsonFileTranspositionTable a = new JsonFileTranspositionTable(dir);
        a.record(new TranspositionEntry(
            "h1", "(x+1)^2", 30, 2, "path-1",
            Set.of("rule_a", "rule_b"), 1, t0, t0));
        a.record(new TranspositionEntry(
            "h2", "9 + 6*x + x^2", 22, 4, "path-2",
            Set.of("rule_c"), 1, t0, t0.plusSeconds(2)));
        assertTrue(Files.exists(dir.resolve(JsonFileTranspositionTable.STORAGE_FILE)));

        // Re-open the table from the same directory.
        JsonFileTranspositionTable b = new JsonFileTranspositionTable(dir);
        assertEquals(2, b.size());
        TranspositionEntry h1 = b.lookup("h1").orElseThrow();
        assertEquals("(x+1)^2", h1.canonicalExpression());
        assertEquals(30, h1.bestScore());
        assertEquals(2, h1.minDepthSeen());
        assertEquals("path-1", h1.bestKnownPathId());
        assertTrue(h1.reachedByRuleIds().contains("rule_a"));
        assertTrue(h1.reachedByRuleIds().contains("rule_b"));
    }

    @Test
    void bestScoreDepthSurvivesReopenIndependentlyOfGlobalMinimum(@TempDir Path dir) {
        var now = Instant.EPOCH;
        var first = new JsonFileTranspositionTable(dir);
        first.record(new TranspositionEntry("h", "x", 10, 1, "shallow-worse", Set.of("r"), 1, now, now));
        first.record(new TranspositionEntry("h", "x", 5, 10, "deep-best", Set.of("r"), 1, now, now));
        var reopened = new JsonFileTranspositionTable(dir);
        assertEquals(10, reopened.lookup("h").orElseThrow().bestScoreDepth());
        reopened.record(new TranspositionEntry("h", "x", 5, 2, "shorter-best", Set.of("r"), 1, now, now));
        var result = new JsonFileTranspositionTable(dir).lookup("h").orElseThrow();
        assertEquals(1, result.minDepthSeen());
        assertEquals(2, result.bestScoreDepth());
        assertEquals("shorter-best", result.bestKnownPathId());
    }

    @Test
    void legacyAggregateDoesNotInventDepthForBestScore(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve(JsonFileTranspositionTable.STORAGE_FILE), """
            {"schemaVersion":1,"entries":[{"canonicalHash":"h","canonicalExpression":"x",
            "bestScore":5,"minDepthSeen":1,"bestKnownPathId":"old","reachedByRuleIds":["r"],
            "visitCount":7,"firstSeen":"1970-01-01T00:00:00Z","lastSeen":"1970-01-01T00:00:00Z"}]}
            """);
        var table = new JsonFileTranspositionTable(dir);
        assertEquals(TranspositionEntry.UNKNOWN_BEST_SCORE_DEPTH, table.lookup("h").orElseThrow().bestScoreDepth());
        var now = Instant.EPOCH;
        table.record(new TranspositionEntry("h", "x", 5, 4, "known", Set.of("r"), 1, now, now));
        var result = new JsonFileTranspositionTable(dir).lookup("h").orElseThrow();
        assertEquals(1, result.minDepthSeen());
        assertEquals(4, result.bestScoreDepth());
        assertEquals("known", result.bestKnownPathId());
        assertEquals(8, result.visitCount());
    }

    private static AutoCloseable noop() {
        return () -> { };
    }
}
