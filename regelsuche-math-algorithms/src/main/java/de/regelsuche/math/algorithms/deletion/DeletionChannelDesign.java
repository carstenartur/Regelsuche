package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Exact design for one independently thinned trace, hidden deletion locations and uniform source priors. */
public final class DeletionChannelDesign {
    private DeletionChannelDesign() {}

    /** An optimum is published only after completing the entire declared finite search. */
    public record Result<T>(Optional<T> optimum, String reason, long work) {}
    public record Codebook(List<String> words, ExactRational success) {
        public Codebook { words = List.copyOf(words); }
    }
    /** Best decoding success among every codebook attaining the maximum minimum distance. */
    public record DistanceBaseline(int minimumDistance, long distanceTies, Codebook strongest) {}
    public record Comparison(long codebooksChecked, Codebook best, DistanceBaseline hamming,
                             DistanceBaseline insertionDeletion) {}

    /**
     * Enumerates the k-subsets of the distinct equal-length source words (one Java char per symbol).
     * On a full tie the first subset in input-index order wins. Both baselines receive the same
     * channel and decoder as the unrestricted objective. All-delete and all-keep are supported.
     */
    public static Result<Comparison> searchCodebooks(List<String> input, int size, ExactRational deletion,
            IterationLimits limits, BooleanSupplier cancellation) {
        return searchCodebooks(input, size, deletion, Long.MAX_VALUE, limits, cancellation);
    }

    public static Result<Comparison> searchCodebooks(List<String> input, int size, ExactRational deletion,
            long maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            List<String> words = TraceTable.catalog(input, deletion, work);
            if (size < 2 || size > words.size()) throw new IllegalArgumentException("INVALID_CODEBOOK_SIZE");
            var traces = TraceTable.build(words, deletion, work, 5L * words.size() + 5L * size);
            var distances = CodebookDistances.build(words, work, traces.retainedCells());
            var result = enumerate(words, size, traces, distances, maximumCandidates, work);
            work.charge(0);
            return new Result<>(Optional.of(result), "COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Comparison enumerate(List<String> words, int size, TraceTable traces,
            CodebookDistances distances, long maximumCandidates, CertificateWork work) {
        int[] selected = new int[size];
        for (int i = 0; i < size; i++) selected[i] = i;
        var hamming = new Ranking();
        var indel = new Ranking();
        var best = new Ranking();
        long checked = 0;
        do {
            work.charge(1);
            if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            var success = successMass(selected, traces, distances.retainedCells(), work);
            best.consider(0, success, selected, work);
            hamming.consider(CodebookDistances.minimum(distances.hamming(), selected, work), success, selected, work);
            indel.consider(CodebookDistances.minimum(distances.insertionDeletion(), selected, work), success, selected, work);
            checked++;
        } while (advance(selected, words.size()));
        var denominator = work.check(traces.denominator().multiply(BigInteger.valueOf(size)));
        return new Comparison(checked, best.finish(words, denominator).strongest(),
                hamming.finish(words, denominator), indel.finish(words, denominator));
    }

    private static BigInteger successMass(int[] selected, TraceTable traces, long reserved, CertificateWork work) {
        // Sum of per-output maximum likelihoods; the empty trace is an ordinary output.
        var maxima = new HashMap<String, BigInteger>();
        for (int index : selected) {
            var row = traces.rows().get(index);
            work.cells(reserved + 4L * (maxima.size() + (long) row.size()));
            work.charge(traces.entryCost() * row.size());
            for (var entry : row.entrySet()) maxima.merge(entry.getKey(), entry.getValue(), BigInteger::max);
        }
        work.charge(traces.entryCost() * maxima.size());
        BigInteger sum = BigInteger.ZERO;
        for (var mass : maxima.values()) sum = sum.add(mass);
        return work.check(sum);
    }

    private static boolean advance(int[] selected, int population) {
        int i = selected.length - 1;
        while (i >= 0 && selected[i] == population - selected.length + i) i--;
        if (i < 0) return false;
        selected[i]++;
        for (int j = i + 1; j < selected.length; j++) selected[j] = selected[j - 1] + 1;
        return true;
    }

    private static final class Ranking {
        private int distance = -1;
        private long ties;
        private BigInteger bestMass = BigInteger.ZERO;
        private int[] witness = new int[0];

        void consider(int candidateDistance, BigInteger mass, int[] selected, CertificateWork work) {
            if (candidateDistance < distance) return;
            if (candidateDistance > distance) {
                distance = candidateDistance;
                ties = 0;
            }
            if (ties == 0 || mass.compareTo(bestMass) > 0) {
                work.charge(selected.length);
                bestMass = mass;
                witness = selected.clone();
            }
            ties++;
        }

        DistanceBaseline finish(List<String> words, BigInteger denominator) {
            var selected = new ArrayList<String>(witness.length);
            for (int index : witness) selected.add(words.get(index));
            var book = new Codebook(selected, new ExactRational(bestMass, denominator));
            return new DistanceBaseline(distance, ties, book);
        }
    }
}
