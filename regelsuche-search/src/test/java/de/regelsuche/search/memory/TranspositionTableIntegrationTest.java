package de.regelsuche.search.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.search.strategy.SearchState;
import de.regelsuche.search.strategy.TranspositionGate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TranspositionTableIntegrationTest {

    private static SearchState state(String hash, int depth, int score, List<String> rules, String parent) {
        return state(hash, depth, score, rules, parent, List.of());
    }

    private static SearchState state(
        String hash,
        int depth,
        int score,
        List<String> rules,
        String parent,
        List<String> assumptions
    ) {
        de.regelsuche.scoring.ExpressionScore s =
            new de.regelsuche.scoring.ExpressionScore(score, 0, 0, 0, 0);
        return new SearchState(
            "expr", depth, s,
            List.of("root", "expr"),
            rules,
            java.util.Set.copyOf(rules),
            0, hash, parent, rules.isEmpty() ? null : rules.get(0),
            de.regelsuche.transform.RewriteKind.NORMALIZE,
            false, 0, true, 0
        ).withAssumptions(assumptions);
    }

    @Test
    void transpositionTablePreventsSimpleCycles() {
        // Simulate a cycle: the search lands on the SAME canonical state twice.
        SearchMemory memory = new SearchMemory();
        SearchState first = state("hash-cycle", 1, 5, List.of("commute"), "root");
        SearchState second = state("hash-cycle", 3, 5, List.of("commute"), "root");
        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, first, "p1"));
        assertEquals(TranspositionGate.Verdict.PRUNE,
            TranspositionGate.evaluate(memory, second, "p2"),
            "re-visit of the same canonical hash must be pruned");
        boolean sawEqual = memory.decisions().stream()
            .anyMatch(d -> d.reason() == PruningReason.ALREADY_KNOWN_EQUAL
                || d.reason() == PruningReason.ALREADY_KNOWN_BETTER);
        assertTrue(sawEqual,
            "expected ALREADY_KNOWN_* decision, got: " + memory.decisions());
    }

    @Test
    void betterPathUpdatesExistingState() {
        InMemoryTranspositionTable table = new InMemoryTranspositionTable();
        java.time.Instant t0 = java.time.Instant.now();
        TranspositionEntry weak = new TranspositionEntry(
            "h", "expr", /*score*/ 100, /*depth*/ 5, "path-old",
            java.util.Set.of("rule_a"), 1, t0, t0);
        TranspositionEntry strong = new TranspositionEntry(
            "h", "expr", /*score*/ 40, /*depth*/ 3, "path-new",
            java.util.Set.of("rule_b"), 1, t0, t0.plusSeconds(1));
        table.record(weak);
        TranspositionEntry merged = table.record(strong);
        assertEquals("path-new", merged.bestKnownPathId(),
            "better score must replace bestKnownPathId");
        assertEquals(40, merged.bestScore());
        assertEquals(3, merged.minDepthSeen());
        assertEquals(2, merged.visitCount());
        assertTrue(merged.reachedByRuleIds().contains("rule_a"));
        assertTrue(merged.reachedByRuleIds().contains("rule_b"));
    }

    @Test
    void sameScoreShorterPathIsNotComparedWithDepthOfWorseScore() {
        SearchMemory memory = new SearchMemory();
        SearchState shallowWorse = state("h", 1, 10, List.of("r"), "root");
        SearchState deepBest = state("h", 10, 5, List.of("r"), "root");
        SearchState shorterBest = state("h", 2, 5, List.of("r"), "root");

        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, shallowWorse, "shallow-worse"));
        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, deepBest, "deep-best"));
        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, shorterBest, "shorter-best"));
        assertEquals(PruningReason.KEPT_LOWER_DEPTH,
            memory.decisions().getLast().reason());
        TranspositionEntry best = memory.table().lookup("h").orElseThrow();
        assertEquals(1, best.minDepthSeen());
        assertEquals(2, best.bestScoreDepth());
        assertEquals("shorter-best", best.bestKnownPathId());
    }

    @Test
    void equalScoreLegacySummaryWithUnknownDepthIsRetainedWithoutInventingAnImprovement() {
        SearchMemory memory = new SearchMemory();
        SearchState candidate = state("legacy", 4, 5, List.of("r"), "root");
        var now = java.time.Instant.EPOCH;
        memory.table().record(new TranspositionEntry("legacy", "expr",
            candidate.score().weightedTotal(), 1, "old", Set.of("r"), 7, now, now));
        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, candidate, "known"));
        assertEquals(PruningReason.KEPT_UNKNOWN_BEST_SCORE_DEPTH,
            memory.decisions().getLast().reason());
        assertEquals(4, memory.table().lookup("legacy").orElseThrow().bestScoreDepth());
        assertEquals(TranspositionGate.Verdict.PRUNE,
            TranspositionGate.evaluate(memory, state("legacy", 5, 5, List.of("r"), "root"), "deeper"));
    }

    @Test
    void diverseRulePathCanStillBeKept() {
        SearchMemory memory = new SearchMemory();
        java.time.Instant t0 = java.time.Instant.now();
        memory.table().record(new TranspositionEntry(
            "h", "expr", 10, 2, "path-old",
            java.util.Set.of("rule_a"), 1, t0, t0));
        SearchState reVisit = state("h", 2, 10, List.of("rule_b"), "parent");
        TranspositionGate.Verdict verdict = TranspositionGate.evaluate(memory, reVisit, "path-new");
        assertEquals(TranspositionGate.Verdict.KEEP, verdict);
        PruningDecision decision = memory.decisions().get(memory.decisions().size() - 1);
        assertEquals(PruningReason.KEPT_NEW_RULE_COMBO, decision.reason());
        assertNotNull(decision.explanation());
    }

    @Test
    void assumptionsArePartOfTranspositionIdentity() {
        SearchMemory memory = new SearchMemory();
        SearchState withoutAssumption = state("hash-x-div-x", 1, 5, List.of("r"), "root");
        SearchState withAssumption = state("hash-x-div-x", 1, 5, List.of("r"), "root", List.of("x != 0"));

        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, withoutAssumption, "p1"));
        assertEquals(TranspositionGate.Verdict.KEEP,
            TranspositionGate.evaluate(memory, withAssumption, "p2"));
        assertEquals(2, memory.table().size(),
            "same canonical expression under different assumptions must not collide");
    }

    @Test
    void legacyIdentityMigrationPreservesBestStateAcrossLaterLookups() {
        SearchMemory memory = new SearchMemory();
        java.time.Instant firstSeen = java.time.Instant.parse("2026-01-01T00:00:00Z");
        java.time.Instant lastSeen = java.time.Instant.parse("2026-01-02T00:00:00Z");
        memory.table().record(new TranspositionEntry(
            "legacy-hash",
            "expr",
            10,
            2,
            "legacy-best-path",
            Set.of("rule_a"),
            7,
            firstSeen,
            lastSeen
        ));

        SearchState firstRevisit = state("value-v1:new-hash", 5, 20, List.of("rule_a"), "parent");
        assertEquals(
            TranspositionGate.Verdict.PRUNE,
            TranspositionGate.evaluate(
                memory,
                firstRevisit,
                "current-path-1",
                List.of("legacy-hash")));

        TranspositionEntry migrated = memory.table().lookup("value-v1:new-hash").orElseThrow();
        assertEquals(10, migrated.bestScore());
        assertEquals(2, migrated.minDepthSeen());
        assertEquals("legacy-best-path", migrated.bestKnownPathId());
        assertEquals(Set.of("rule_a"), migrated.reachedByRuleIds());
        assertEquals(8, migrated.visitCount());
        assertEquals(firstSeen, migrated.firstSeen());

        SearchState laterRevisit = state("value-v1:new-hash", 4, 15, List.of("rule_a"), "parent");
        assertEquals(
            TranspositionGate.Verdict.PRUNE,
            TranspositionGate.evaluate(
                memory,
                laterRevisit,
                "current-path-2",
                List.of("legacy-hash")),
            "later lookups must still compare against the legacy best score");

        TranspositionEntry afterLaterVisit = memory.table().lookup("value-v1:new-hash").orElseThrow();
        assertEquals(10, afterLaterVisit.bestScore());
        assertEquals(2, afterLaterVisit.minDepthSeen());
        assertEquals("legacy-best-path", afterLaterVisit.bestKnownPathId());
        assertEquals(9, afterLaterVisit.visitCount());
    }
}
