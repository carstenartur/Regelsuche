package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.TreeMap;

/**
 * Invocation-local, fitting-only size/error archive. It retains distinct syntax rather than
 * claiming symbolic or semantic equivalence from sampled values. Inspired by the shared
 * archive in HybridSR (Voigt et al., arXiv:2612.12051v1, sections 3.1–3.2).
 */
final class FittingFormulaArchive {
    record Entry(ScientificFormula formula, double error) {}
    private static final Comparator<Entry> ORDER = Comparator
            .comparingDouble((Entry entry) -> Math.max(1e-24, entry.error()))
            .thenComparingInt(entry -> entry.formula().boundedOperationCount())
            .thenComparing(entry -> entry.formula().expression());

    private FittingFormulaArchive() {}

    /** Best size/error front first, then up to three distinct alternatives at each size. */
    static List<Entry> select(List<Entry> candidates, int limit) {
        if (limit < 0) throw new IllegalArgumentException("negative archive limit");
        if (limit == 0) return List.of();
        var sizes = new TreeMap<Integer, List<Entry>>();
        var seen = new HashSet<Expr>();
        candidates.stream().filter(entry -> Double.isFinite(entry.error()) && entry.error() >= 0)
                .sorted(ORDER).filter(entry -> seen.add(entry.formula().tree()))
                .forEach(entry -> {
                    var bucket = sizes.computeIfAbsent(entry.formula().boundedOperationCount(), ignored -> new ArrayList<>());
                    if (bucket.size() < 3) bucket.add(entry);
                });
        var front = new ArrayList<Entry>();
        double best = Double.POSITIVE_INFINITY;
        for (var bucket : sizes.values()) {
            var first = bucket.getFirst();
            if (first.error() < best) {
                front.add(first);
                best = first.error();
            }
        }
        var result = boundedFront(front, limit);
        var alternatives = sizes.values().stream().flatMap(List::stream).sorted(ORDER).toList();
        for (var entry : alternatives) {
            if (result.size() >= limit) break;
            if (!result.contains(entry)) result.add(entry);
        }
        return List.copyOf(result);
    }

    private static ArrayList<Entry> boundedFront(List<Entry> front, int limit) {
        if (front.size() <= limit) return new ArrayList<>(front);
        if (limit == 1) return new ArrayList<>(List.of(front.getLast()));
        var result = new ArrayList<Entry>(limit);
        for (int slot = 0; slot < limit; slot++) result.add(front.get(slot * (front.size() - 1) / (limit - 1)));
        return result;
    }

    static List<ScientificFormula> seeds(List<Entry> fitted, List<ScientificFormula> unscored, int limit) {
        var result = new ArrayList<ScientificFormula>();
        var seen = new HashSet<Expr>();
        for (var entry : select(fitted, limit)) {
            result.add(entry.formula());
            seen.add(entry.formula().tree());
        }
        for (var formula : unscored) {
            if (result.size() >= limit) break;
            if (seen.add(formula.tree())) result.add(formula);
        }
        return List.copyOf(result);
    }
}
