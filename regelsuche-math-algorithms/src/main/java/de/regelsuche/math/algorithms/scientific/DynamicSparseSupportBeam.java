package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Bounded fitting-only search over sparse supports; actual QR error ranks shortlisted expansions. */
final class DynamicSparseSupportBeam {
    record Limits(int maxTerms, int beamWidth, int maxShortlist) {}
    record Support(List<Integer> indices, ResidualSpectrumSearch.Fit fit) {
        Support { indices = List.copyOf(indices); }
    }
    private record Choice(int index, double correlation) {}

    interface Work {
        boolean reserve(long units);
        boolean stopped();
        ResidualSpectrumSearch.Fit fit(List<Integer> indices);
        void retain(Support support);
    }

    private DynamicSparseSupportBeam() {}

    static void search(double[][] directions, double[] target, Limits limits, Work work) {
        var initial = initial(target, work);
        if (initial == null) return;
        var beam = List.of(initial);
        for (int count = 0; count < limits.maxTerms() && !work.stopped(); count++) {
            var expanded = expand(beam, directions, limits.maxShortlist(), work);
            if (expanded.isEmpty()) return;
            expanded.sort(order(target.length));
            beam = List.copyOf(expanded.subList(0, Math.min(limits.beamWidth(), expanded.size())));
            for (var support : beam) {
                if (work.stopped()) break;
                work.retain(support);
            }
            if (beam.getFirst().fit().sse() <= 1e-24 * target.length) return;
        }
    }

    private static Support initial(double[] target, Work work) {
        if (!work.reserve(5L * target.length)) return null;
        double mean = Arrays.stream(target).average().orElseThrow();
        double[] residual = Arrays.stream(target).map(value -> value - mean).toArray();
        double sse = CoordinateDictionary.dot(residual, residual);
        return new Support(List.of(), new ResidualSpectrumSearch.Fit(new double[0], new double[0], mean, residual, sse));
    }

    private static ArrayList<Support> expand(List<Support> beam, double[][] directions, int shortlist, Work work) {
        var expanded = new ArrayList<Support>();
        var seen = new HashSet<List<Integer>>();
        for (var current : beam) {
            if (work.stopped()) break;
            for (var candidate : shortlist(current, directions, shortlist, work)) {
                if (work.stopped()) break;
                expandOne(current, candidate.index(), seen, expanded, work);
            }
        }
        return expanded;
    }

    private static void expandOne(Support current, int candidate, Set<List<Integer>> seen,
                                  List<Support> expanded, Work work) {
        var indices = new ArrayList<>(current.indices());
        indices.add(candidate);
        indices.sort(Integer::compareTo);
        if (!seen.add(indices)) return;
        var fit = work.fit(indices);
        if (fit == null || !Double.isFinite(fit.sse()) || !(fit.sse() < current.fit().sse())) return;
        expanded.add(new Support(indices, fit));
    }

    private static List<Choice> shortlist(Support support, double[][] directions, int limit, Work work) {
        var candidates = new ArrayList<Choice>();
        var residual = support.fit().residual();
        for (int index = 0; index < directions.length; index++) {
            if (support.indices().contains(index)) continue;
            if (!work.reserve(2L * residual.length)) break;
            double correlation = Math.abs(CoordinateDictionary.dot(directions[index], residual));
            if (Double.isFinite(correlation) && correlation > 0) candidates.add(new Choice(index, correlation));
        }
        candidates.sort(Comparator.comparingDouble(Choice::correlation).reversed().thenComparingInt(Choice::index));
        return List.copyOf(candidates.subList(0, Math.min(limit, candidates.size())));
    }

    private static Comparator<Support> order(int rows) {
        return Comparator.comparingDouble((Support support) -> Math.max(support.fit().sse(), 1e-24 * rows))
                .thenComparing(Support::indices, DynamicSparseSupportBeam::compareIndices);
    }

    private static int compareIndices(List<Integer> left, List<Integer> right) {
        int size = Integer.compare(left.size(), right.size());
        if (size != 0) return size;
        for (int index = 0; index < left.size(); index++) {
            int order = Integer.compare(left.get(index), right.get(index));
            if (order != 0) return order;
        }
        return 0;
    }
}
