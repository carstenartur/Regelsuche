package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Factors;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Infers S_(n+1)/S_n from independent constant and π coordinates, followed by exact interpolation. */
final class MomentScaleSearch {
    private MomentScaleSearch() {}

    static Optional<List<BigInteger>> fit(RationalMoments moments, List<BigInteger> a, List<BigInteger> b,
                                         Factors weight, Factors step, int degree) {
        var older = moments.moment(weight, step, 0);
        var previous = moments.moment(weight, step, 1);
        var row = new BigInteger[degree + 2];
        for (int n = 1; n <= degree + 1; n++) {
            var current = moments.moment(weight, step, n + 1);
            var pivot = current.determinant(older);
            if (pivot.isZero()) return Optional.empty();
            var scale = previous.determinant(older)
                    .multiply(ExactRational.integer(PositiveMomentIdentities.evaluate(a, n))).divide(pivot);
            if (!admissible(scale)) return Optional.empty();
            row[n] = scale.numerator();
            // Independently solve for the preceding scale with the coefficient b(n).
            var precedingPivot = current.determinant(previous);
            if (precedingPivot.isZero()) return Optional.empty();
            var preceding = older.determinant(previous)
                    .multiply(ExactRational.integer(PositiveMomentIdentities.evaluate(b, n)))
                    .divide(scale.multiply(precedingPivot));
            if (!admissible(preceding) || (n > 1 && !row[n - 1].equals(preceding.numerator()))) {
                return Optional.empty();
            }
            row[n - 1] = preceding.numerator();
            older = previous;
            previous = current;
        }
        return polynomial(row, degree);
    }

    private static boolean admissible(ExactRational value) {
        return value.signum() > 0 && value.denominator().equals(BigInteger.ONE) && value.numerator().bitLength() <= 512;
    }

    /** Convert the Newton forward formula with nodes 0..degree to integer monomial coefficients. */
    private static Optional<List<BigInteger>> polynomial(BigInteger[] row, int degree) {
        var sum = new ExactRational[degree + 1];
        Arrays.fill(sum, ExactRational.ZERO);
        var base = new BigInteger[degree + 1];
        Arrays.fill(base, BigInteger.ZERO);
        base[0] = BigInteger.ONE;
        var factorial = BigInteger.ONE;
        for (int k = 0; k <= degree; k++) {
            var term = new ExactRational(row[0], factorial);
            for (int j = 0; j <= k; j++) sum[j] = sum[j].add(term.multiply(ExactRational.integer(base[j])));
            for (int i = 0; i < row.length - k - 1; i++) row[i] = row[i + 1].subtract(row[i]);
            if (k < degree) {
                for (int j = k + 1; j > 0; j--) {
                    base[j] = base[j - 1].subtract(BigInteger.valueOf(k).multiply(base[j]));
                }
                base[0] = BigInteger.valueOf(-k).multiply(base[0]);
                factorial = factorial.multiply(BigInteger.valueOf(k + 1L));
            }
        }
        if (row[0].signum() != 0) return Optional.empty();
        var result = new ArrayList<BigInteger>();
        for (var coefficient : sum) {
            if (!coefficient.denominator().equals(BigInteger.ONE) || coefficient.numerator().abs().bitLength() > 512) {
                return Optional.empty();
            }
            result.add(coefficient.numerator());
        }
        while (result.size() > 1 && result.getLast().signum() == 0) result.removeLast();
        return Optional.of(List.copyOf(result));
    }
}
