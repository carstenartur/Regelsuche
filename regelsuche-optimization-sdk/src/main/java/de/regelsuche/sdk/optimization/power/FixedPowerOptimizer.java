package de.regelsuche.sdk.optimization.power;

import de.regelsuche.sdk.optimization.*;
import java.math.BigInteger;
import java.util.*;

/** Bounded addition-chain synthesis for fixed exponents. Search proposes a schedule without assuming an algebra. */
public final class FixedPowerOptimizer {
    public record SearchResult(Optional<FixedPowerPlan> plan,String reason,long work) { }
    public SearchResult search(BigInteger exponent, OptimizationBudget budget, CancellationToken cancellation) {
        return searchWindowed(exponent, 1, budget, cancellation);
    }

    public SearchResult searchWindowed(BigInteger exponent, int width, OptimizationBudget budget, CancellationToken cancellation) {
        var result = new de.regelsuche.math.algorithms.power.FixedPowerOptimizer().searchWindowed(exponent, width,
                SharedPowerSdk.limits(budget), cancellation::isCancelled);
        return new SearchResult(result.plan().map(FixedPowerPlan::fromCore), result.reason(), result.work());
    }
}
