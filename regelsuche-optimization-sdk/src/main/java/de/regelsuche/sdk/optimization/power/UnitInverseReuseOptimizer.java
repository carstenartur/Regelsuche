package de.regelsuche.sdk.optimization.power;

import de.regelsuche.sdk.optimization.*;
import java.util.Optional;

/** Proposes reuse only under explicit caller-proved domain and original-inverse obligations. */
public final class UnitInverseReuseOptimizer {
    public record SearchResult(Optional<UnitInverseReusePlan> plan,String reason,long work) { }
    public SearchResult search(UnitInverseReusePlan.Premises source, OptimizationBudget budget, CancellationToken cancellation) {
        var result = new de.regelsuche.math.algorithms.power.UnitInverseReuseOptimizer().search(UnitInverseReusePlan.core(source),
                SharedPowerSdk.limits(budget), cancellation::isCancelled);
        return new SearchResult(result.plan().map(p -> new UnitInverseReusePlan(source, FixedPowerPlan.fromCore(p.predecessorPower()))),
                result.reason(), result.work());
    }
}
