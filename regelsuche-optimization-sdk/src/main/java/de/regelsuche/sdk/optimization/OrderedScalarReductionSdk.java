package de.regelsuche.sdk.optimization;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;

/** Conditional scheduling only: source consumers must prove guards or explicitly obtain their caller contract. */
public final class OrderedScalarReductionSdk {
    private OrderedScalarReductionSdk() { }

    public static OrderedScalarReduction.Result search(OrderedScalarReduction.Reduction source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return OrderedScalarReduction.search(source, limits(budget), cancellation::isCancelled);
    }

    public static OrderedScalarReduction.Result verify(OrderedScalarReduction.Reduction source, OrderedScalarReduction.Plan plan,
            OptimizationBudget budget, CancellationToken cancellation) {
        return OrderedScalarReduction.verify(source, plan, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
