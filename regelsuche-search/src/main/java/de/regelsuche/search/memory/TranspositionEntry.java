package de.regelsuche.search.memory;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * One entry in the {@link TranspositionTable}: the best path a search ever
 * reached the state with, plus light-weight statistics used to decide whether
 * a re-visit is worth following or should be pruned.
 *
 * <p>{@code reachedByRuleIds} accumulates the union of all distinct atomic
 * rule combinations that have landed on this canonical state. A new path
 * with a so-far unseen rule combination is allowed to re-visit even if its
 * score is not strictly better, so the rule miner gets diverse examples.</p>
 *
 * <p>Global minimum depth and depth at the best score are different statistics.
 * The latter is unknown for legacy aggregated records until a matching or
 * better score is observed with a known depth.</p>
 *
 * @see TranspositionTable
 */
public record TranspositionEntry(
    String canonicalHash,
    String canonicalExpression,
    int bestScore,
    int minDepthSeen,
    int bestScoreDepth,
    String bestKnownPathId,
    Set<String> reachedByRuleIds,
    int visitCount,
    Instant firstSeen,
    Instant lastSeen
) {
    /** The depth of an older aggregated best-score observation is unknown. */
    public static final int UNKNOWN_BEST_SCORE_DEPTH = -1;

    /** Source-compatible constructor for individual observations and legacy summaries. */
    public TranspositionEntry(String canonicalHash, String canonicalExpression, int bestScore,
            int minDepthSeen, String bestKnownPathId, Set<String> reachedByRuleIds,
            int visitCount, Instant firstSeen, Instant lastSeen) {
        this(canonicalHash, canonicalExpression, bestScore, minDepthSeen,
            visitCount == 1 ? minDepthSeen : UNKNOWN_BEST_SCORE_DEPTH, bestKnownPathId,
            reachedByRuleIds, visitCount, firstSeen, lastSeen);
    }

    public TranspositionEntry {
        if (canonicalHash == null || canonicalHash.isBlank()) {
            throw new IllegalArgumentException("canonicalHash must not be blank");
        }
        if (canonicalExpression == null) {
            canonicalExpression = "";
        }
        if (minDepthSeen < 0) {
            throw new IllegalArgumentException("minDepthSeen must not be negative");
        }
        if (bestScoreDepth != UNKNOWN_BEST_SCORE_DEPTH && bestScoreDepth < minDepthSeen) {
            throw new IllegalArgumentException("bestScoreDepth must be unknown or at least minDepthSeen");
        }
        if (visitCount < 1) {
            throw new IllegalArgumentException("visitCount must be >= 1");
        }
        reachedByRuleIds = reachedByRuleIds == null
            ? Set.of()
            : Collections.unmodifiableSet(new LinkedHashSet<>(reachedByRuleIds));
        if (firstSeen == null) {
            firstSeen = Instant.EPOCH;
        }
        if (lastSeen == null) {
            lastSeen = firstSeen;
        }
        if (bestKnownPathId == null) {
            bestKnownPathId = "";
        }
    }

    /** Returns a copy reflecting a new visit by {@code path}. */
    public TranspositionEntry merge(
        int newScore,
        int newDepth,
        String newPathId,
        Set<String> newRuleIds,
        Instant now
    ) {
        return merge(newScore, newDepth, newDepth, newPathId, newRuleIds, now);
    }

    /** Merge a recorded observation without treating its global minimum as its best-score depth. */
    public TranspositionEntry merge(TranspositionEntry observation) {
        if (!canonicalHash.equals(observation.canonicalHash())) {
            throw new IllegalArgumentException("Cannot merge observations of different states");
        }
        return merge(observation.bestScore(), observation.minDepthSeen(), observation.bestScoreDepth(),
            observation.bestKnownPathId(), observation.reachedByRuleIds(), observation.lastSeen());
    }

    private TranspositionEntry merge(int newScore, int newMinDepth, int newBestScoreDepth,
            String newPathId, Set<String> newRuleIds, Instant now) {
        if (newMinDepth < 0) {
            throw new IllegalArgumentException("newMinDepth must not be negative");
        }
        Set<String> merged = new LinkedHashSet<>(reachedByRuleIds);
        if (newRuleIds != null) {
            merged.addAll(newRuleIds);
        }
        int updatedBestScore = Math.min(bestScore, newScore);
        int updatedMinDepth = Math.min(minDepthSeen, newMinDepth);
        String candidatePath = newPathId == null ? "" : newPathId;
        boolean knownDepthImprovement = newBestScoreDepth != UNKNOWN_BEST_SCORE_DEPTH
            && (bestScoreDepth == UNKNOWN_BEST_SCORE_DEPTH || newBestScoreDepth < bestScoreDepth);
        boolean fillsMissingPath = newBestScoreDepth == bestScoreDepth
            && bestKnownPathId.isEmpty() && !candidatePath.isEmpty();
        boolean replaceBest = newScore < bestScore
            || (newScore == bestScore && (knownDepthImprovement || fillsMissingPath));
        int updatedBestScoreDepth = replaceBest ? newBestScoreDepth : bestScoreDepth;
        String updatedBestPath = replaceBest ? candidatePath : bestKnownPathId;
        return new TranspositionEntry(
            canonicalHash,
            canonicalExpression,
            updatedBestScore,
            updatedMinDepth,
            updatedBestScoreDepth,
            updatedBestPath,
            merged,
            visitCount + 1,
            firstSeen,
            now == null || now.isBefore(lastSeen) ? lastSeen : now
        );
    }
}
