package de.regelsuche.sdk.optimization.power;

import de.regelsuche.math.algorithms.power.OrderedPowerTrace;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.math.BigInteger;

/** Thin access to exact binary operation traces; supplies no algebraic premise. */
public final class OrderedPowerSdk {
    private OrderedPowerSdk() { }
    public static OrderedPowerTrace.Result specialize(BigInteger exponent, OptimizationBudget budget,
            CancellationToken cancellation) {
        return OrderedPowerTrace.specialize(exponent, SharedPowerSdk.limits(budget), cancellation::isCancelled);
    }
    public static OrderedPowerTrace.Result verify(BigInteger expected, OrderedPowerTrace.Plan plan,
            OptimizationBudget budget, CancellationToken cancellation) {
        return OrderedPowerTrace.verify(expected, plan, SharedPowerSdk.limits(budget), cancellation::isCancelled);
    }
}
