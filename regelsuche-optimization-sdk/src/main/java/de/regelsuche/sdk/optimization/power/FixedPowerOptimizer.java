package de.regelsuche.sdk.optimization.power;

import de.regelsuche.sdk.optimization.*;
import java.math.BigInteger;
import java.util.*;

/** Bounded addition-chain synthesis for fixed exponents. Search proposes a schedule without assuming an algebra. */
public final class FixedPowerOptimizer {
    public record SearchResult(Optional<FixedPowerPlan> plan,String reason,long work) { }
    public record CandidateCost(int width, int multiplications, int squares, int liveSlots, BigInteger score) { }
    public record SelectionResult(Optional<FixedPowerPlan> plan, Optional<CandidateCost> selectedCost,
            List<CandidateCost> candidates, boolean complete, String reason, long work) {
        public SelectionResult { candidates = List.copyOf(candidates); }
        public int selectedWidth() { return selectedCost.map(CandidateCost::width).orElse(0); }
    }

    /** A thin facade over the checked core portfolio. Binary is compared first and wins
     * ties. maximumCandidates caps the requested widths. A returned partial winner is
     * fully checked, but complete is false and reason preserves the stopping condition.
     */
    public SelectionResult searchBest(BigInteger exponent, int maximumWindowWidth, FixedPowerCostModel costs,
            boolean totalAssociativeMultiplicationWithIdentity, OptimizationBudget budget,
            CancellationToken cancellation) {
        if (maximumWindowWidth < 1 || maximumWindowWidth > 6) {
            throw new IllegalArgumentException("window width must be 1..6");
        }
        int count = Math.min(maximumWindowWidth, budget.maximumCandidates());
        var result = new de.regelsuche.math.algorithms.power.FixedPowerOptimizer().searchBest(exponent, count,
                Objects.requireNonNull(costs).core(), totalAssociativeMultiplicationWithIdentity,
                SharedPowerSdk.limits(budget), cancellation::isCancelled);
        boolean candidateLimit = result.complete() && count < maximumWindowWidth;
        return new SelectionResult(result.plan().map(FixedPowerPlan::fromCore),
                result.selectedCost().map(FixedPowerOptimizer::fromCore),
                result.candidates().stream().map(FixedPowerOptimizer::fromCore).toList(),
                result.complete() && !candidateLimit, candidateLimit ? "CANDIDATE_LIMIT" : result.reason(),
                result.work());
    }

    private static CandidateCost fromCore(de.regelsuche.math.algorithms.power.FixedPowerOptimizer.CandidateCost cost) {
        return new CandidateCost(cost.width(), cost.multiplications(), cost.squares(), cost.liveSlots(), cost.score());
    }

    public SearchResult search(BigInteger exponent, OptimizationBudget budget, CancellationToken cancellation) {
        return searchWindowed(exponent, 1, budget, cancellation);
    }

    public SearchResult searchWindowed(BigInteger exponent, int width, OptimizationBudget budget, CancellationToken cancellation) {
        var result = new de.regelsuche.math.algorithms.power.FixedPowerOptimizer().searchWindowed(exponent, width,
                SharedPowerSdk.limits(budget), cancellation::isCancelled);
        return new SearchResult(result.plan().map(FixedPowerPlan::fromCore), result.reason(), result.work());
    }
}
