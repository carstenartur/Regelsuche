package de.regelsuche.search.strategy;

import de.regelsuche.search.memory.PruningDecision;
import de.regelsuche.search.memory.PruningReason;
import de.regelsuche.search.memory.SearchMemory;
import de.regelsuche.search.memory.TranspositionEntry;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Records durable value observations and provides the legacy summary-based
 * verdict for direct callers.
 *
 * <p>Returns a {@link Verdict#KEEP keep verdict} if the state should be
 * expanded, or a {@link Verdict#PRUNE prune verdict} if not. When
 * {@code memory} is non-null, the helper records a {@link PruningDecision}
 * for revisits (and other non-first-sighting cases) to keep pruning decisions
 * explainable. Strategies that pass {@code null} memory behave exactly as
 * before – no lookup, no recording.</p>
 */
public final class TranspositionGate {

    public enum Verdict { KEEP, PRUNE }

    private TranspositionGate() {
    }

    /**
     * Evaluate a candidate state against the {@link SearchMemory}. The
     * helper:
     * <ul>
     *   <li>Records the visit in the {@link
     *       de.regelsuche.search.memory.TranspositionTable} (so subsequent
     *       lookups see it).</li>
     *   <li>Returns {@link Verdict#KEEP KEEP} for first sightings, states
     *       with strictly better score, states reached at lower depth, or
     *       states whose applied rule set adds at least one previously
     *       unseen rule id.</li>
     *   <li>Otherwise returns {@link Verdict#PRUNE PRUNE} and emits a
     *       matching {@link PruningDecision}.</li>
     * </ul>
     *
     * @param memory may be {@code null} – {@link Verdict#KEEP} is returned
     *               unconditionally in that case.
     * @param state candidate state about to be expanded.
     * @param pathId stable identifier of the path leading to {@code state}.
     */
    public static Verdict evaluate(SearchMemory memory, SearchState state, String pathId) {
        return evaluate(memory, state, pathId, List.of());
    }

    /**
     * Migration-aware variant. The state is always recorded under its current
     * identity hash, while {@code compatibleIdentityHashes} are consulted for
     * entries persisted by an older identity scheme. Assumption fingerprints
     * are composed identically for current and compatibility hashes.
     */
    public static Verdict evaluate(
            SearchMemory memory,
            SearchState state,
            String pathId,
            List<String> compatibleIdentityHashes) {
        return evaluate(memory, state, pathId, compatibleIdentityHashes, true);
    }

    static void observe(
            SearchMemory memory,
            SearchState state,
            String pathId,
            List<String> compatibleIdentityHashes) {
        evaluate(memory, state, pathId, compatibleIdentityHashes, false);
    }

    private static Verdict evaluate(
            SearchMemory memory,
            SearchState state,
            String pathId,
            List<String> compatibleIdentityHashes,
            boolean pruneFromHistory) {
        if (memory == null) {
            return Verdict.KEEP;
        }
        String identityHash = identityHash(state.canonicalHash(), state);
        TranspositionEntry existing = memory.table().lookup(identityHash).orElse(null);
        if (existing == null) {
            existing = migrateCompatibleEntry(
                    memory,
                    state,
                    identityHash,
                    compatibleIdentityHashes == null ? List.of() : compatibleIdentityHashes);
        }

        Set<String> ruleIds = new LinkedHashSet<>(state.appliedRuleIds());
        int score = state.score().weightedTotal();
        Instant now = Instant.now();
        TranspositionEntry candidate = new TranspositionEntry(
            identityHash,
            state.expression(),
            score,
            state.depth(),
            pathId == null ? "" : pathId,
            ruleIds,
            1,
            now,
            now
        );

        if (!pruneFromHistory || existing == null) {
            memory.table().record(candidate);
            return Verdict.KEEP;
        }
        // Better score wins.
        if (score < existing.bestScore()) {
            memory.table().record(candidate);
            memory.recordDecision(new PruningDecision(
                state.expression(), identityHash,
                PruningReason.REPLACED_WORSE_PATH));
            return Verdict.KEEP;
        }
        // Compare depth at the same score, not the global minimum from a worse path.
        boolean unknownDepth = existing.bestScoreDepth() == TranspositionEntry.UNKNOWN_BEST_SCORE_DEPTH;
        if (score == existing.bestScore()
                && (unknownDepth || state.depth() < existing.bestScoreDepth())) {
            memory.table().record(candidate);
            PruningReason reason = unknownDepth && state.depth() >= existing.minDepthSeen()
                ? PruningReason.KEPT_UNKNOWN_BEST_SCORE_DEPTH : PruningReason.KEPT_LOWER_DEPTH;
            memory.recordDecision(new PruningDecision(state.expression(), identityHash, reason));
            return Verdict.KEEP;
        }
        // New rule combination is interesting for the miner even at equal score.
        boolean hasNewRules = !existing.reachedByRuleIds().containsAll(ruleIds);
        if (hasNewRules) {
            memory.table().record(candidate);
            memory.recordDecision(new PruningDecision(
                state.expression(), identityHash,
                PruningReason.KEPT_NEW_RULE_COMBO));
            return Verdict.KEEP;
        }
        // Otherwise: prune, but record under the current key so migration is lazy.
        memory.table().record(candidate);
        PruningReason reason = score > existing.bestScore()
            ? PruningReason.ALREADY_KNOWN_BETTER
            : PruningReason.ALREADY_KNOWN_EQUAL;
        memory.recordDecision(new PruningDecision(
            state.expression(), identityHash, reason));
        return Verdict.PRUNE;
    }

    private static TranspositionEntry migrateCompatibleEntry(
            SearchMemory memory,
            SearchState state,
            String identityHash,
            List<String> compatibleIdentityHashes) {
        for (String compatibleHash : compatibleIdentityHashes) {
            if (compatibleHash == null || compatibleHash.isBlank()) {
                continue;
            }
            String composed = identityHash(compatibleHash, state);
            if (composed.equals(identityHash)) {
                continue;
            }
            TranspositionEntry compatible = memory.table().lookup(composed).orElse(null);
            if (compatible != null) {
                return memory.table().record(rekey(compatible, identityHash, state.expression()));
            }
        }
        return null;
    }

    private static TranspositionEntry rekey(
            TranspositionEntry existing,
            String identityHash,
            String expression) {
        return new TranspositionEntry(
                identityHash,
                expression,
                existing.bestScore(),
                existing.minDepthSeen(),
                existing.bestScoreDepth(),
                existing.bestKnownPathId(),
                existing.reachedByRuleIds(),
                existing.visitCount(),
                existing.firstSeen(),
                existing.lastSeen());
    }

    private static String identityHash(String baseHash, SearchState state) {
        String assumptions = state.assumptionFingerprint();
        if (assumptions.isBlank()) {
            return baseHash;
        }
        return baseHash + "\u0001assumptions:" + assumptions;
    }
}
