package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Independent audit of a chosen codebook or marked source population by explicit deletion masks. */
public final class DeletionChannelReplay {
    private DeletionChannelReplay() {}

    public record Scores(ExactRational mapSuccess, ExactRational minimumTotalVariation) {}

    /** Supply the actual transmitted words, including any inserted marker. */
    public static DeletionChannelDesign.Result<Scores> evaluate(List<String> input, ExactRational deletion,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var words = TraceTable.catalog(input, deletion, work);
            Scores scores;
            if (deletion.isZero()) scores = new Scores(ExactRational.ONE, ExactRational.ONE);
            else if (deletion.isOne()) {
                scores = new Scores(new ExactRational(BigInteger.ONE, BigInteger.valueOf(words.size())), ExactRational.ZERO);
            } else scores = evaluateMasks(words, deletion, work);
            work.charge(0);
            return new DeletionChannelDesign.Result<>(Optional.of(scores), "COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new DeletionChannelDesign.Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Scores evaluateMasks(List<String> words, ExactRational deletion, CertificateWork work) {
        int length = words.getFirst().length();
        // Every mask costs at least one unit, and the largest possible budget is Long.MAX_VALUE.
        if (length >= Long.SIZE - 1) throw new CertificateWork.Stop("WORK_LIMIT");
        long retained = 6L * words.size() + 4L * (length + 1L);
        work.cells(retained);
        var denominator = BigInteger.ONE;
        for (int i = 0; i < length; i++) denominator = work.check(denominator.multiply(deletion.denominator()));
        var weights = new BigInteger[length + 1];
        var kept = deletion.denominator().subtract(deletion.numerator());
        for (int count = 0; count <= length; count++) {
            work.charge(length + 1L);
            weights[count] = work.check(kept.pow(count).multiply(deletion.numerator().pow(length - count)));
        }
        var rows = new ArrayList<Map<String, BigInteger>>(words.size());
        var alphabet = new HashMap<String, BigInteger>();
        for (String word : words) {
            var row = masks(word, weights, retained + 4L * alphabet.size(), work);
            rows.add(row);
            retained += (length + 6L) * row.size();
            work.cells(retained + 4L * (alphabet.size() + (long) row.size()));
            work.charge(row.size());
            row.forEach((trace, mass) -> alphabet.merge(trace, mass, BigInteger::max));
        }
        BigInteger correct = BigInteger.ZERO;
        for (var mass : alphabet.values()) correct = work.check(correct.add(mass));
        BigInteger minimum = denominator.shiftLeft(1);
        for (int i = 1; i < rows.size(); i++) {
            for (int j = 0; j < i; j++) {
                BigInteger distance = BigInteger.ZERO;
                work.charge(alphabet.size() * (2L + denominator.bitLength() / Long.SIZE));
                for (String trace : alphabet.keySet()) {
                    var a = rows.get(i).getOrDefault(trace, BigInteger.ZERO);
                    var b = rows.get(j).getOrDefault(trace, BigInteger.ZERO);
                    distance = distance.add(a.subtract(b).abs());
                }
                minimum = minimum.min(distance);
            }
        }
        return new Scores(new ExactRational(correct, work.check(denominator.multiply(BigInteger.valueOf(words.size())))),
                          new ExactRational(minimum, work.check(denominator.shiftLeft(1))));
    }

    private static Map<String, BigInteger> masks(String word, BigInteger[] weights, long retained, CertificateWork work) {
        var row = new HashMap<String, BigInteger>();
        long maskCount = 1L << word.length();
        for (long mask = 0; mask < maskCount; mask++) {
            work.charge(word.length() + 1L);
            work.cells(retained + (word.length() + 6L) * (row.size() + 1L));
            var trace = new StringBuilder(word.length());
            for (int i = 0; i < word.length(); i++) {
                if ((mask & (1L << i)) != 0) trace.append(word.charAt(i));
            }
            var symbol = trace.toString();
            var total = row.getOrDefault(symbol, BigInteger.ZERO).add(weights[trace.length()]);
            row.put(symbol, work.check(total));
        }
        return row;
    }
}
