package de.regelsuche.math.algorithms.power;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** One request ledger covers all synthesis, independent replay, scoring and transport. */
final class FixedPowerPortfolio {
    private FixedPowerPortfolio() {}

    static FixedPowerOptimizer.SelectionResult select(BigInteger exponent, int maximumWidth,
            FixedPowerCostModel costs, boolean monoid, IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumWidth < 1 || maximumWidth > 6) {
            throw new IllegalArgumentException("window width must be 1..6");
        }
        Objects.requireNonNull(costs);
        var work = new PowerWork(limits, cancellation);
        var compared = new ArrayList<FixedPowerOptimizer.CandidateCost>();
        FixedPowerPlan selected = null;
        FixedPowerOptimizer.CandidateCost selectedCost = null;
        // Reserve bounded result metadata and its optional SDK view, not all past DAGs.
        long resultCells = 32L + 24L * maximumWidth;
        try {
            work.exponent(exponent);
            if (!monoid) {
                throw new PowerWork.Unavailable("TOTAL_ASSOCIATIVE_MULTIPLICATION_WITH_IDENTITY_REQUIRED");
            }
            requireCells(resultCells, work);
            work.charge(4L * maximumWidth);
            for (int width = 1; width <= maximumWidth; width++) {
                work.charge(1);
                long retained = selected == null ? 0 : planCells(selected);
                requireCells(resultCells + retained
                        + FixedPowerOptimizer.maximumSynthesisCells(exponent, width), work);
                var candidate = width == 1 ? FixedPowerOptimizer.synthesize(exponent, work)
                        : FixedPowerOptimizer.windowed(exponent, width, work);
                // Replay and liveness arrays are sequential. The retained winner and the
                // candidate coexist; previously rejected DAGs do not remain in the result.
                requireCells(resultCells + retained + planCells(candidate)
                        + candidate.multiplications().size() + 2L, work);
                FixedPowerVerifier.check(exponent, candidate, true, work);
                var measured = inspect(width, candidate, costs, work);
                work.charge(1);
                compared.add(measured);
                if (selectedCost == null || measured.score().compareTo(selectedCost.score()) < 0) {
                    selected = candidate;
                    selectedCost = measured;
                }
            }
            work.charge(0);
            return result(selected, selectedCost, compared, true, "VERIFIED_COST_PORTFOLIO", work.used);
        } catch (PowerWork.Unavailable stop) {
            return result(selected, selectedCost, compared, false, stop.getMessage(), work.used);
        }
    }

    private static FixedPowerOptimizer.SelectionResult result(FixedPowerPlan plan,
            FixedPowerOptimizer.CandidateCost cost, ArrayList<FixedPowerOptimizer.CandidateCost> compared,
            boolean complete, String reason, long work) {
        return new FixedPowerOptimizer.SelectionResult(Optional.ofNullable(plan), Optional.ofNullable(cost),
                compared, complete, reason, work);
    }

    private static void requireCells(long cells, PowerWork work) {
        work.charge(0);
        if (cells > work.budget.maximumTerms()) throw new PowerWork.Unavailable("STATE_LIMIT");
    }

    private static long planCells(FixedPowerPlan plan) {
        return 4L + 3L * plan.multiplications().size();
    }

    /** Count the actual straight-line operations and the same reusable cells as CompiledPower.
     * The exponent verifier has already rejected forward references and a wrong result node.
     */
    private static FixedPowerOptimizer.CandidateCost inspect(int width, FixedPowerPlan plan,
            FixedPowerCostModel costs, PowerWork work) {
        int count = plan.multiplications().size();
        work.charge(count + 2L);
        int[] uses = new int[count + 2];
        for (var operation : plan.multiplications()) {
            work.charge(1);
            uses[operation.left()]++;
            uses[operation.right()]++;
        }
        uses[plan.resultIndex()]++;
        int live = (uses[0] == 0 ? 0 : 1) + (uses[1] == 0 ? 0 : 1);
        int peak = 2;
        int squares = 0;
        for (int i = 0; i < count; i++) {
            work.charge(1);
            var operation = plan.multiplications().get(i);
            if (operation.left() == operation.right()) squares++;
            if (--uses[operation.left()] == 0) live--;
            if (--uses[operation.right()] == 0) live--;
            peak = Math.max(peak, ++live);
            if (uses[i + 2] == 0) live--;
        }
        // Four products and their sum use bounded long weights and at most MAX_STEPS.
        work.charge(16);
        return new FixedPowerOptimizer.CandidateCost(width, count - squares, squares, peak,
                costs.score(count - squares, squares, peak));
    }
}
