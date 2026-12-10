package de.regelsuche.sdk.optimization.polynomial;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import java.util.List;

/** Checked common-polynomial denominator schedules, including their executable shared inversion. */
public final class RationalDenominatorSdk {
    private RationalDenominatorSdk() {}

    public static RationalDenominatorSearch.Result search(RationalDenominatorSearch.Request source,
            OptimizationBudget budget, CancellationToken cancellation) {
        return RationalDenominatorSearch.search(source, limits(budget), cancellation::isCancelled);
    }

    public static RationalDenominatorSearch.Result inferAndSearch(List<Coefficient> squareDenominator,
            List<Coefficient> cubeDenominator, OptimizationBudget budget, CancellationToken cancellation) {
        return RationalDenominatorSearch.inferAndSearch(squareDenominator, cubeDenominator,
            limits(budget), cancellation::isCancelled);
    }

    public static RationalDenominatorSearch.Result verify(RationalDenominatorSearch.Request expected,
            RationalDenominatorPlan plan, OptimizationBudget budget, CancellationToken cancellation) {
        return RationalDenominatorSearch.verify(expected, plan, limits(budget), cancellation::isCancelled);
    }

    public static RationalDenominatorSearch.Evaluation evaluate(RationalDenominatorSearch.Verified verified,
            Coefficient point, OptimizationBudget budget, CancellationToken cancellation) {
        return RationalDenominatorSearch.evaluate(verified, point, limits(budget), cancellation::isCancelled);
    }

    private static IterationLimits limits(OptimizationBudget budget) {
        return new IterationLimits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }
}
