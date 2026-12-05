package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Sparse integer masses. Every trace from a length-n source has common denominator q^n. */
record TraceTable(List<Map<String, BigInteger>> rows, BigInteger denominator, long retainedCells) {
    static List<String> catalog(List<String> input, ExactRational deletion, CertificateWork work) {
        Objects.requireNonNull(input);
        work.check(deletion);
        if (deletion.signum() < 0 || deletion.compareTo(ExactRational.ONE) > 0) {
            throw new IllegalArgumentException("INVALID_DELETION_PROBABILITY");
        }
        if (input.size() < 2) throw new IllegalArgumentException("AT_LEAST_TWO_WORDS_REQUIRED");
        work.cells(4L * input.size());
        work.charge(input.size());
        var words = List.copyOf(input);
        int length = words.getFirst().length();
        var distinct = new HashSet<String>();
        for (String word : words) {
            work.charge(1L + word.length());
            if (word.length() != length || !distinct.add(word)) {
                throw new IllegalArgumentException("DISTINCT_EQUAL_LENGTH_WORDS_REQUIRED");
            }
        }
        return words;
    }

    static TraceTable build(List<String> words, ExactRational deletion, CertificateWork work,
                            long reserved) {
        int length = words.getFirst().length();
        work.cells(reserved + words.size() + length + 1L);
        BigInteger denominator = BigInteger.ONE;
        for (int i = 0; i < length; i++) {
            denominator = work.check(denominator.multiply(deletion.denominator()));
        }
        var kept = deletion.denominator().subtract(deletion.numerator());
        var rows = new ArrayList<Map<String, BigInteger>>(words.size());
        long retained = reserved + words.size() + 8L;
        long cellsPerTrace = 6L + length;
        for (String word : words) {
            Map<String, BigInteger> prefix = Map.of("", BigInteger.ONE);
            for (int i = 0; i < length; i++) {
                // Old and new frontier coexist; each old trace has at most two successors.
                work.cells(retained + 3 * cellsPerTrace * prefix.size());
                prefix = extend(prefix, word.charAt(i), deletion.numerator(), kept, work);
            }
            retained += cellsPerTrace * prefix.size();
            rows.add(prefix);
        }
        return new TraceTable(rows, denominator, retained);
    }

    private static Map<String, BigInteger> extend(Map<String, BigInteger> prefix, char symbol,
            BigInteger deleted, BigInteger kept, CertificateWork work) {
        var result = new HashMap<String, BigInteger>();
        for (var source : prefix.entrySet()) {
            work.charge(1L + source.getKey().length());
            if (deleted.signum() > 0) merge(result, source.getKey(), source.getValue(), deleted, work);
            if (kept.signum() > 0) merge(result, source.getKey() + symbol, source.getValue(), kept, work);
        }
        return result;
    }

    private static void merge(Map<String, BigInteger> target, String trace, BigInteger mass,
                              BigInteger factor, CertificateWork work) {
        BigInteger contribution = work.check(mass.multiply(factor));
        var previous = target.putIfAbsent(trace, contribution);
        if (previous != null) target.put(trace, work.check(previous.add(contribution)));
    }

    /** One unit per mass limb plus the table visit. */
    long entryCost() { return 2L + denominator.bitLength() / Long.SIZE; }
}
