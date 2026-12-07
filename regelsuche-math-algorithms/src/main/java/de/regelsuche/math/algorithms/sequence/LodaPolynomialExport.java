package de.regelsuche.math.algorithms.sequence;

import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;
import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Certifies integer-valued polynomial solutions of a recurrence on its entire forward domain. */
final class LodaPolynomialExport {
    private static final int MAX_DEGREE = 6;
    private static final PolynomialRecurrences.Limits PROOF_BUDGET =
            new PolynomialRecurrences.Limits(1, 0, 0, 200_000, 8192);

    private LodaPolynomialExport() {}

    static Optional<String> prove(PolynomialRecurrences.Model model, int first, BigInteger parameter,
                                  List<BigInteger> initial, LodaRecurrences.PolynomialEncoding encoding) {
        // The residual-degree proof samples this many indices using the model's int-index API.
        if ((long) first + model.order() + model.indexDegree() + MAX_DEGREE > Integer.MAX_VALUE)
            return Optional.empty();
        var work = new RecurrenceWork(PROOF_BUDGET);
        try {
            var sample = new ArrayList<>(initial.subList(0, Math.min(initial.size(), MAX_DEGREE + 1)));
            while (sample.size() <= MAX_DEGREE) {
                int start = sample.size() - model.order();
                var leading = model.polynomial(model.order(), first + start, parameter, work);
                if (leading.signum() == 0) return Optional.empty();
                var sum = weightedSum(model, first + start, parameter, sample.subList(start, sample.size()), work);
                var quotient = work.divideWithRemainder(sum.negate(), leading);
                if (quotient[1].signum() != 0) return Optional.empty();
                sample.add(work.check(quotient[0]));
            }
            var newton = differences(sample, work);
            if (!regularForward(model, first, parameter, work)
                    || !satisfiesOperator(model, first, parameter, initial, newton, work)) return Optional.empty();
            var program = horner(newton, first, work);
            if (encoding == LodaRecurrences.PolynomialEncoding.FEWEST_INSTRUCTIONS) {
                program = LodaBinomialExport.shorter(first, newton, sample, program);
            }
            return Optional.of(program);
        } catch (RecurrenceWork.LimitReached exhausted) {
            return Optional.empty();
        }
    }

    private static List<BigInteger> differences(List<BigInteger> samples, RecurrenceWork work) {
        var row = new ArrayList<>(samples);
        var first = new ArrayList<BigInteger>();
        while (!row.isEmpty()) {
            first.add(work.check(row.getFirst()));
            for (int i = 0; i + 1 < row.size(); i++)
                row.set(i, work.add(row.get(i + 1), row.get(i).negate()));
            row.removeLast();
        }
        while (first.size() > 1 && first.getLast().signum() == 0) first.removeLast();
        return first;
    }

    private static boolean regularForward(PolynomialRecurrences.Model model, int first, BigInteger parameter,
                                          RecurrenceWork work) {
        var samples = new ArrayList<BigInteger>();
        for (int k = 0; k <= model.indexDegree(); k++)
            samples.add(model.polynomial(model.order(), first + k, parameter, work));
        int sign = samples.getFirst().signum();
        // In the binomial basis every basis value at an integer t >= 0 is nonnegative, and binom(t,0)=1.
        return sign != 0 && differences(samples, work).stream().allMatch(c -> c.signum() * sign >= 0);
    }

    private static boolean satisfiesOperator(PolynomialRecurrences.Model model, int first, BigInteger parameter,
                                             List<BigInteger> initial, List<BigInteger> newton, RecurrenceWork work) {
        // Substituting P(t+j) into the homogeneous operator gives degree <= indexDegree + degree(P).
        // That degree plus one exact zeros certifies the identity. Matching initial values and a nonzero
        // leading coefficient then give uniqueness by induction, including indices beyond the sample.
        int points = model.indexDegree() + newton.size();
        var values = new ArrayList<BigInteger>();
        var column = new ArrayList<>(newton);
        for (int i = 0; i < points + model.order(); i++) {
            values.add(column.getFirst());
            for (int j = 0; j + 1 < column.size(); j++)
                column.set(j, work.add(column.get(j), column.get(j + 1)));
        }
        if (!values.subList(0, model.order()).equals(initial)) return false;
        for (int t = 0; t < points; t++) {
            var window = values.subList(t, t + model.order() + 1);
            if (weightedSum(model, first + t, parameter, window, work).signum() != 0) return false;
        }
        return true;
    }

    private static BigInteger weightedSum(PolynomialRecurrences.Model model, int index, BigInteger parameter,
                                          List<BigInteger> window, RecurrenceWork work) {
        BigInteger sum = ZERO;
        for (int lag = 0; lag < window.size(); lag++) {
            var coefficient = model.polynomial(lag, index, parameter, work);
            sum = work.add(sum, work.multiply(coefficient, window.get(lag)));
        }
        return sum;
    }

    private static String horner(List<BigInteger> newton, int first, RecurrenceWork work) {
        // Multiply the Newton form by degree! and convert the falling factorials to ordinary powers.
        var powers = List.of(newton.getLast());
        BigInteger denominator = ONE;
        for (int k = newton.size() - 2; k >= 0; k--) {
            denominator = work.multiply(denominator, BigInteger.valueOf(k + 1L));
            var next = new ArrayList<>(Collections.nCopies(powers.size() + 1, ZERO));
            for (int i = 0; i < powers.size(); i++) {
                next.set(i, work.add(next.get(i), work.multiply(powers.get(i), BigInteger.valueOf(-k))));
                next.set(i + 1, powers.get(i));
            }
            next.set(0, work.add(next.getFirst(), work.multiply(denominator, newton.get(k))));
            powers = next;
        }
        BigInteger common = denominator;
        for (var c : powers) common = work.gcd(common, c);
        var code = new StringBuilder("#offset ").append(first).append('\n');
        int degree = powers.size() - 1;
        var leading = powers.getLast().divide(common);
        if (degree == 0) {
            emit(code, "mov", 0, leading);
            return code.toString();
        }
        if (first != 0) emit(code, "sub", 0, first);
        if (degree == 1) {
            emit(code, "mul", 0, leading);
        } else {
            emit(code, "mov", 1, leading);
            for (int i = degree - 1; i > 0; i--) {
                emit(code, "mul", 1, "$0");
                if (powers.get(i).signum() != 0) emit(code, "add", 1, powers.get(i).divide(common));
            }
            // This is the last use of the local index: form the product in the output register.
            emit(code, "mul", 0, "$1");
        }
        if (powers.getFirst().signum() != 0) emit(code, "add", 0, powers.getFirst().divide(common));
        // The integer Newton coefficients prove integrality of the final quotient at every local index.
        denominator = denominator.divide(common);
        if (!denominator.equals(ONE)) emit(code, "div", 0, denominator);
        return code.toString();
    }
}
