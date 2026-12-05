package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Weighted greedy set cover for the same finite states, probes, closed error boxes and cost bound. */
public final class MeasurementGreedyBaseline {
    private MeasurementGreedyBaseline() {}

    public record Step(int probe, int newlySeparatedPairs) {}
    public record Choice(List<Step> steps, MeasurementDesign.Plan plan, int requiredPairs, int remainingPairs) {
        public Choice { steps = List.copyOf(steps); }
    }
    public record Result(Optional<Choice> choice, String reason, long work) {}
    private record PairRows(MeasurementDesign.State first, MeasurementDesign.State second) {}
    private record Coverage(List<PairRows> pairs, BitSet[] probes) {}

    /**
     * Pick the affordable probe maximizing newly separated physical pairs per cost unit.
     * Equal ratios favor the lower input index. A stalled choice is specific to this heuristic.
     */
    public static Result search(MeasurementDesign.Source source, int maximumCost, ExactRational error,
                                IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCost < 0 || error.signum() < 0) throw new IllegalArgumentException("INVALID_DESIGN_REQUEST");
        var work = new CertificateWork(limits, cancellation);
        try {
            var table = source.prepare(work);
            var coverage = build(table, work.add(error, error), work);
            var choice = select(table, maximumCost, coverage, work);
            work.charge(0);
            return new Result(Optional.of(choice), choice.remainingPairs() == 0 ? "GREEDY_COVER" : "GREEDY_STALLED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Coverage build(MeasurementDesign.Table table, ExactRational threshold, CertificateWork work) {
        int columns = table.probes().size();
        long reserved = table.cells() + 3L * table.states().size() + 10L * columns + 16;
        work.cells(reserved);
        var cover = new BitSet[columns];
        for (int i = 0; i < columns; i++) cover[i] = new BitSet();
        var groups = new HashMap<String, List<MeasurementDesign.State>>();
        var pairs = new ArrayList<PairRows>();
        for (var state : table.states()) {
            var group = groups.computeIfAbsent(state.baseline(), ignored -> new ArrayList<>());
            work.charge(1);
            for (var prior : group) {
                work.charge(1);
                if (prior.target().equals(state.target())) continue;
                int pair = pairs.size();
                long bitsetWords = 1L + pair / Long.SIZE;
                work.cells(reserved + 4L * (pair + 1L) + 2L * (columns + 2L) * bitsetWords);
                pairs.add(new PairRows(prior, state));
                for (int i = 0; i < columns; i++) {
                    var gap = work.sub(prior.readings().get(i), state.readings().get(i)).abs();
                    if (gap.compareTo(threshold) > 0) cover[i].set(pair);
                }
            }
            group.add(state);
        }
        return new Coverage(pairs, cover);
    }

    private static Choice select(MeasurementDesign.Table table, int maximumCost, Coverage coverage, CertificateWork work) {
        var remaining = new BitSet(coverage.pairs().size());
        remaining.set(0, coverage.pairs().size());
        var steps = new ArrayList<Step>();
        int cost = 0;
        while (!remaining.isEmpty()) {
            var best = next(table, coverage, remaining, maximumCost - cost, work);
            if (best == null) break;
            steps.add(best);
            cost += table.probes().get(best.probe()).cost();
            remaining.andNot(coverage.probes()[best.probe()]);
        }
        var columns = steps.stream().map(Step::probe).sorted().toList();
        var plan = readMargin(columns, cost, coverage.pairs(), work);
        return new Choice(steps, plan, coverage.pairs().size(), remaining.cardinality());
    }

    private static Step next(MeasurementDesign.Table table, Coverage coverage, BitSet remaining,
                             int budget, CertificateWork work) {
        Step best = null;
        int bestPrice = 1;
        for (int column = 0; column < coverage.probes().length; column++) {
            work.charge(1);
            int price = table.probes().get(column).cost();
            if (price > budget) continue;
            work.charge(1L + 3L * ((remaining.length() + 63L) / Long.SIZE));
            var common = (BitSet) remaining.clone();
            common.and(coverage.probes()[column]);
            int gain = common.cardinality();
            if (gain > 0 && (best == null || (long) gain * bestPrice > (long) best.newlySeparatedPairs() * price)) {
                best = new Step(column, gain);
                bestPrice = price;
            }
        }
        return best;
    }

    private static MeasurementDesign.Plan readMargin(List<Integer> columns, int cost, List<PairRows> pairs,
                                                   CertificateWork work) {
        ExactRational smallest = null;
        MeasurementDesign.Pair witness = null;
        for (var pair : pairs) {
            work.charge(1);
            var gap = ExactRational.ZERO;
            for (int i : columns) {
                var difference = work.sub(pair.first().readings().get(i), pair.second().readings().get(i)).abs();
                if (difference.compareTo(gap) > 0) gap = difference;
            }
            if (smallest == null || gap.compareTo(smallest) < 0) {
                smallest = gap;
                witness = new MeasurementDesign.Pair(pair.first().id(), pair.second().id());
            }
        }
        return new MeasurementDesign.Plan(columns, cost, Optional.ofNullable(smallest), Optional.ofNullable(witness));
    }
}
