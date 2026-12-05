package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Uniform event IDs, independent symbol deletions within and between two known-length blocks. */
public final class CoupledMarkerDesign {
    private CoupledMarkerDesign() {}

    public record Assignment(String audio, String light) {}
    public record Plan(List<Assignment> events, ExactRational success) {
        public Plan { events = List.copyOf(events); }
    }
    public record Comparison(Plan best, Plan identical, long codebooks, long pairings) {}
    /** Tied event indices are zero based. An observation of zero total mass has no posterior. */
    public record Decoding(List<Integer> mostLikely, Optional<ExactRational> posteriorPerWinner) {
        public Decoding { mostLikely = List.copyOf(mostLikely); }
    }

    public static DeletionChannelDesign.Result<Comparison> search(List<String> input, int size,
            ExactRational audioLoss, ExactRational lightLoss, long limit, IterationLimits limits,
            BooleanSupplier cancelled) {
        if (limit < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancelled);
        try {
            var words = TraceTable.catalog(input, audioLoss, work);
            TraceTable.catalog(words, lightLoss, work);
            if (size < 2 || size > words.size()) throw new IllegalArgumentException("INVALID_CODEBOOK_SIZE");
            // Each ordered k-tuple corresponds to exactly one subset/permutation pair.
            long count = 1;
            for (int i = 0; i < size; i++) {
                work.charge(1);
                if (count > limit / (words.size() - i)) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                count *= words.size() - i;
            }
            var audio = TraceTable.build(words, audioLoss, work, 8L * (words.size() + size));
            var light = TraceTable.build(words, lightLoss, work, audio.retainedCells());
            var table = new JointTraceTable(audio, light, size, work);
            return new DeletionChannelDesign.Result<>(Optional.of(enumerate(words, size, table, work)), "COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new DeletionChannelDesign.Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Comparison enumerate(List<String> words, int size, JointTraceTable table, CertificateWork work) {
        int[] indices = new int[size];
        for (int i = 0; i < size; i++) indices[i] = i;
        BigInteger bestMass = BigInteger.valueOf(-1), identicalMass = bestMass;
        Plan best = null, identical = null;
        long books = 0, pairings = 0;
        do {
            books++;
            int[] light = indices.clone();
            boolean first = true;
            do {
                BigInteger mass = table.score(indices, light);
                if (first && mass.compareTo(identicalMass) > 0) {
                    identicalMass = mass;
                    identical = plan(words, indices, light, mass, table.denominator);
                }
                if (mass.compareTo(bestMass) > 0) {
                    bestMass = mass;
                    best = plan(words, indices, light, mass, table.denominator);
                }
                first = false;
                pairings++;
            } while (permute(light));
        } while (DeletionChannelDesign.advance(indices, words.size()));
        work.charge(0);
        return new Comparison(best, identical, books, pairings);
    }

    private static Plan plan(List<String> words, int[] a, int[] b, BigInteger mass, BigInteger denominator) {
        var events = new ArrayList<Assignment>();
        for (int i = 0; i < a.length; i++) events.add(new Assignment(words.get(a[i]), words.get(b[i])));
        return new Plan(events, new ExactRational(mass, denominator));
    }

    /** Lexicographic permutation, so the first assignment is exactly the repeated-word control. */
    private static boolean permute(int[] values) {
        int pivot = values.length - 2;
        while (pivot >= 0 && values[pivot] > values[pivot + 1]) pivot--;
        if (pivot < 0) return false;
        int last = values.length - 1;
        while (values[last] < values[pivot]) last--;
        swap(values, pivot, last);
        for (int left = pivot + 1, right = values.length - 1; left < right; left++, right--) swap(values, left, right);
        return true;
    }

    private static void swap(int[] values, int i, int j) {
        int v = values[i]; values[i] = values[j]; values[j] = v;
    }

    /** Independent subsequence DP for the observed block only. Losing all symbols is an ordinary observation. */
    public static DeletionChannelDesign.Result<Decoding> decode(List<Assignment> events,
            String audioTrace, String lightTrace, ExactRational audioLoss, ExactRational lightLoss,
            IterationLimits limits, BooleanSupplier cancelled) {
        var work = new CertificateWork(limits, cancelled);
        try {
            work.cells(5L * events.size() + 1);
            List<Assignment> source = List.copyOf(events);
            TraceTable.catalog(source.stream().map(Assignment::audio).toList(), audioLoss, work);
            TraceTable.catalog(source.stream().map(Assignment::light).toList(), lightLoss, work);
            var winners = new ArrayList<Integer>();
            BigInteger maximum = BigInteger.ZERO, sum = BigInteger.ZERO;
            for (int i = 0; i < source.size(); i++) {
                var a = traceMass(source.get(i).audio(), audioTrace, audioLoss, source.size(), work);
                var b = traceMass(source.get(i).light(), lightTrace, lightLoss, source.size(), work);
                var mass = work.check(a.multiply(b));
                sum = work.check(sum.add(mass));
                if (mass.signum() == 0 || mass.compareTo(maximum) < 0) continue;
                if (mass.compareTo(maximum) > 0) { maximum = mass; winners.clear(); }
                winners.add(i);
            }
            var posterior = sum.signum() == 0 ? Optional.<ExactRational>empty() : Optional.of(new ExactRational(maximum, sum));
            work.charge(0);
            return new DeletionChannelDesign.Result<>(Optional.of(new Decoding(winners, posterior)), "COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new DeletionChannelDesign.Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static BigInteger traceMass(String word, String trace, ExactRational loss, int events, CertificateWork work) {
        if (trace.length() > word.length()) return BigInteger.ZERO;
        work.cells(5L * events + trace.length() + 2L);
        var ways = new BigInteger[trace.length() + 1];
        Arrays.fill(ways, BigInteger.ZERO);
        ways[0] = BigInteger.ONE;
        for (int i = 0; i < word.length(); i++) {
            int high = Math.min(i + 1, trace.length());
            work.charge(high + 1L);
            for (int j = high; j > 0; j--)
                if (word.charAt(i) == trace.charAt(j - 1)) ways[j] = work.check(ways[j].add(ways[j - 1]));
        }
        var result = ways[trace.length()];
        var keep = loss.denominator().subtract(loss.numerator());
        for (int i = 0; i < word.length(); i++)
            result = work.check(result.multiply(i < trace.length() ? keep : loss.numerator()));
        return result;
    }
}
