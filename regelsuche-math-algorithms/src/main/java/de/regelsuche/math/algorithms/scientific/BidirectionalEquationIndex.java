package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Coarse-to-fine semantic hash join; every bucket hit still needs a full numerical check. */
final class BidirectionalEquationIndex {
    static final int MAX_BUCKET_TERMS = 8;
    record Term(ScientificFormula formula, double[] values, double[] direction) {}
    private record Key(int resolution, int shift, long first, long second, long third, long fourth) {}
    private static final double[] RESOLUTIONS = {1e-8, 1e-4, .04};
    private final Map<Key, List<Term>> buckets = new HashMap<>();
    private long bucketDrops;

    void add(Term term) {
        for (var key : keys(term.direction)) {
            var bucket = buckets.computeIfAbsent(key, ignored -> new ArrayList<>());
            // Multiple formula sizes remain available when different trees have similar outputs.
            if (bucket.size() < MAX_BUCKET_TERMS) bucket.add(term);
            else bucketDrops++;
        }
    }

    /** Rejected term/bucket insertions, not distinct formulas; one term can hit several full buckets. */
    long bucketDrops() { return bucketDrops; }

    List<Term> matches(double[] direction) {
        var result = new LinkedHashSet<Term>();
        for (var key : keys(direction)) result.addAll(buckets.getOrDefault(key, List.of()));
        return List.copyOf(result);
    }

    static double[] direction(double[] values) {
        var result = values.clone();
        if (!CoordinateDictionary.unitDirection(result)) return null;
        int pivot = 0;
        for (int i = 1; i < result.length; i++) if (Math.abs(result[i]) > Math.abs(result[pivot])) pivot = i;
        if (result[pivot] < 0) for (int i = 0; i < result.length; i++) result[i] = -result[i];
        return result;
    }

    private static List<Key> keys(double[] direction) {
        var result = new ArrayList<Key>();
        double scale = Math.sqrt(direction.length);
        for (int resolution = 0; resolution < RESOLUTIONS.length; resolution++) {
            double factor = scale / RESOLUTIONS[resolution];
            for (int shift = 0; shift < 2; shift++) {
                result.add(new Key(resolution, shift, quantize(direction[0], factor, shift),
                        quantize(direction[direction.length / 3], factor, shift),
                        quantize(direction[2 * direction.length / 3], factor, shift),
                        quantize(direction[direction.length - 1], factor, shift)));
            }
        }
        return result;
    }

    private static long quantize(double value, double factor, int shift) {
        return (long) Math.floor(value * factor + .5 * shift);
    }
}
