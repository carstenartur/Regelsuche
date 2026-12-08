package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;

/** Independent polynomial identity check for a product of first-order shift operators on positive indices. */
public final class RecurrenceFactorization {
    private RecurrenceFactorization() {}

    /** The operator E - numerator(n)/denominator(n), with ascending polynomial coefficients. */
    public record Factor(List<BigInteger> numerator, List<BigInteger> denominator) {
        public Factor {
            numerator = checked(numerator);
            denominator = checked(denominator);
        }
    }

    /**
     * Verifies the complete operator identity, normalized by the leading coefficient.
     * Factors are supplied in application order (the rightmost factor first).
     * A shifted nonnegative-coefficient test proves that divisions are defined at every integer n >= 1.
     */
    public static boolean verify(List<List<BigInteger>> operator, List<Factor> factors) {
        var original = operator.stream().map(RecurrenceFactorization::checked).toList();
        var product = List.copyOf(factors);
        int order = product.size();
        if (order == 0 || order > 12 || original.size() != order + 1) {
            throw new IllegalArgumentException("expected one through twelve first-order factors");
        }
        if (!positiveOnPositiveIntegers(original.getLast())) return false;
        int bound = original.stream().mapToInt(row -> row.size() - 1).max().orElseThrow();
        for (int i = 0; i < order; i++) {
            Factor factor = product.get(i);
            if (!positiveOnPositiveIntegers(factor.denominator())) return false;
            // In each expanded term the ith factor is shifted by 0 through order-i-1.
            bound += (order - i) * (Math.max(factor.numerator().size(), factor.denominator().size()) - 1);
        }
        if (bound > 4096) throw new IllegalArgumentException("polynomial identity exceeds replay bound");
        for (int n = 1; n <= bound + 1; n++) {
            ExactRational[] actual = expandedAt(product, n);
            var index = BigInteger.valueOf(n);
            BigInteger leading = at(original.getLast(), index);
            for (int j = 0; j <= order; j++) {
                if (!actual[j].equals(new ExactRational(at(original.get(j), index), leading))) return false;
            }
        }
        return true;
    }

    private static ExactRational[] expandedAt(List<Factor> factors, int n) {
        int order = factors.size();
        var previous = new ExactRational[order + 1][];
        for (int shift = 0; shift <= order; shift++) previous[shift] = new ExactRational[] {ExactRational.ONE};
        for (int i = 0; i < order; i++) {
            Factor factor = factors.get(i);
            var next = new ExactRational[order - i][i + 2];
            for (int shift = 0; shift < next.length; shift++) {
                var index = BigInteger.valueOf((long) n + shift);
                var ratio = new ExactRational(at(factor.numerator(), index), at(factor.denominator(), index));
                for (int j = 0; j <= i + 1; j++) {
                    var up = j == 0 ? ExactRational.ZERO : previous[shift + 1][j - 1];
                    var down = j > i ? ExactRational.ZERO : previous[shift][j].multiply(ratio);
                    next[shift][j] = up.subtract(down);
                }
            }
            previous = next;
        }
        return previous[0];
    }

    private static boolean positiveOnPositiveIntegers(List<BigInteger> coefficients) {
        var translated = coefficients.toArray(BigInteger[]::new);
        // Taylor shift by 1: each descending pass adds the current coefficient to its predecessor.
        for (int start = 1; start < translated.length; start++) {
            for (int j = translated.length - 1; j >= start; j--) {
                translated[j - 1] = translated[j - 1].add(translated[j]);
            }
        }
        if (translated[0].signum() <= 0) return false;
        for (BigInteger coefficient : translated) if (coefficient.signum() < 0) return false;
        return true;
    }

    private static List<BigInteger> checked(List<BigInteger> values) {
        if (values.isEmpty() || values.size() > 256) throw new IllegalArgumentException("polynomial length outside 1..256");
        return List.copyOf(values);
    }

    private static BigInteger at(List<BigInteger> coefficients, BigInteger n) {
        var result = BigInteger.ZERO;
        for (BigInteger c : coefficients.reversed()) result = result.multiply(n).add(c);
        return result;
    }
}
