package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Chooses one common location for an additional distinct symbol that can itself be deleted. */
public final class SynchronizationMarkerSearch {
    private SynchronizationMarkerSearch() {}

    /** The two source words witness the least-separated pair at that position. */
    public record Separation(ExactRational minimumTotalVariation, String first, String second) {}
    /** Position zero precedes the source; the last position follows it. Lowest index wins a full tie. */
    public record Plan(Separation unmarked, List<Separation> byPosition, int bestPosition) {
        public Plan { byPosition = List.copyOf(byPosition); }
    }

    public static DeletionChannelDesign.Result<Plan> search(List<String> input, char marker,
            ExactRational deletion, IterationLimits limits, BooleanSupplier cancellation) {
        return search(input, marker, deletion, Long.MAX_VALUE, limits, cancellation);
    }

    public static DeletionChannelDesign.Result<Plan> search(List<String> input, char marker,
            ExactRational deletion, long maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            List<String> words = TraceTable.catalog(input, deletion, work);
            int length = words.getFirst().length();
            for (String word : words) {
                work.charge(length);
                if (word.indexOf(marker) >= 0) throw new IllegalArgumentException("MARKER_IN_SOURCE_ALPHABET");
            }
            long reserved = 8L * (length + 1L) + words.size() * (length + 8L);
            work.cells(reserved);
            Separation unmarked = evaluate(words, words, deletion, reserved, work);
            var positions = new ArrayList<Separation>(length + 1);
            int best = 0;
            for (int i = 0; i <= length; i++) {
                work.charge(1);
                if (i == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                var marked = insert(words, marker, i, work);
                var score = evaluate(words, marked, deletion, reserved, work);
                positions.add(score);
                if (score.minimumTotalVariation().compareTo(positions.get(best).minimumTotalVariation()) > 0) best = i;
            }
            work.charge(0);
            return new DeletionChannelDesign.Result<>(Optional.of(new Plan(unmarked, positions, best)), "COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new DeletionChannelDesign.Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static List<String> insert(List<String> words, char marker, int position, CertificateWork work) {
        var marked = new ArrayList<String>(words.size());
        for (String word : words) {
            work.charge(1L + word.length());
            marked.add(word.substring(0, position) + marker + word.substring(position));
        }
        return marked;
    }

    private static Separation evaluate(List<String> sources, List<String> transmitted, ExactRational deletion,
            long reserved, CertificateWork work) {
        var traces = TraceTable.build(transmitted, deletion, work, reserved);
        var greatestOverlap = BigInteger.valueOf(-1);
        int first = 0, second = 1;
        for (int high = 1; high < sources.size(); high++) {
            for (int low = 0; low < high; low++) {
                var overlap = overlap(traces.rows().get(low), traces.rows().get(high), traces.entryCost(), work);
                if (overlap.compareTo(greatestOverlap) > 0) {
                    greatestOverlap = overlap;
                    first = low;
                    second = high;
                }
            }
        }
        var minimum = new ExactRational(traces.denominator().subtract(greatestOverlap), traces.denominator());
        return new Separation(minimum, sources.get(first), sources.get(second));
    }

    /** For equally normalized rows TV equals one minus their shared mass. */
    private static BigInteger overlap(Map<String, BigInteger> left, Map<String, BigInteger> right,
                                     long cost, CertificateWork work) {
        work.charge(cost * left.size());
        BigInteger sum = BigInteger.ZERO;
        for (var entry : left.entrySet()) {
            var mass = right.get(entry.getKey());
            if (mass != null) sum = sum.add(mass.min(entry.getValue()));
        }
        return sum;
    }
}
