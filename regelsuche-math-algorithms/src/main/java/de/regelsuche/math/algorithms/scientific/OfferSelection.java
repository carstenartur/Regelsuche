package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

/** Maximizes the number of hypotheses guaranteed to be eliminated per cost unit. */
public final class OfferSelection {
    private OfferSelection() {}

    public record Choice(int index, Optional<DiscriminatingMeasurement> forecast) {}

    /** Equal gains retain the first offer. Empty means no forecast guarantees positive gain. */
    public static Optional<Choice> bestPerCost(List<Integer> indices, IntUnaryOperator cost,
            IntFunction<Optional<DiscriminatingMeasurement>> forecast) {
        double bestGain = 0;
        Choice best = null;
        for (int index : indices) {
            int price = cost.applyAsInt(index);
            if (price <= 0) throw new IllegalArgumentException("offer cost must be positive");
            var prediction = forecast.apply(index);
            if (prediction.isEmpty()) continue;
            var measurement = prediction.orElseThrow();
            double gain = (double) (measurement.predictions().size() - measurement.worstCaseRemaining()) / price;
            if (gain > bestGain) {
                best = new Choice(index, prediction);
                bestGain = gain;
            }
        }
        return Optional.ofNullable(best);
    }
}
