package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;

/** Compile A(n, lags) x + B(n, lags) = 0 with exact division at each step. */
final class SparseLagLoda {
    private SparseLagLoda() {}

    static Optional<String> export(SparseLagRecurrences.Relation relation, int first, List<BigInteger> initial) {
        var monomials = relation.monomials();
        int target = -1;
        boolean index = false;
        for (int i = 0; i < monomials.size(); i++) {
            var term = monomials.get(i);
            if (term.degreeInUnknown() == 2) return Optional.empty();
            if (term.degreeInUnknown() == 1 && target < 0) target = i;
            index |= term.left() == -1 || term.right() == -1;
        }
        if (target < 0 || initial.isEmpty() || initial.size() != relation.order()) return Optional.empty();
        var out = LodaRecurrences.startWindow(first, initial, index ? (long) first + initial.size() : 0L);
        int sign = relation.coefficients().get(target).signum();
        sum(out, relation, initial.size(), 0, 1, -sign);
        sum(out, relation, initial.size(), 1, 3, sign);
        LodaRecurrences.exactDivision(out);
        return Optional.of(LodaRecurrences.endWindow(out, initial.size(), index));
    }

    private static void sum(StringBuilder out, SparseLagRecurrences.Relation relation, int order,
                            int degree, int destination, int sign) {
        boolean initialized = false;
        for (int i = 0; i < relation.monomials().size(); i++) {
            var term = relation.monomials().get(i);
            if (term.degreeInUnknown() != degree) continue;
            var coefficient = relation.coefficients().get(i).multiply(BigInteger.valueOf(sign));
            int register = initialized ? 5 + order : destination;
            emitProduct(out, register, term, initialized ? coefficient.abs() : coefficient, order);
            if (initialized) emit(out, coefficient.signum() < 0 ? "sub" : "add", destination, "$" + register);
            initialized = true;
        }
        if (!initialized) emit(out, "mov", destination, 0);
    }

    private static void emitProduct(StringBuilder out, int register, SparseLagRecurrences.Monomial term,
                                    BigInteger coefficient, int order) {
        boolean hasValue = !BigInteger.ONE.equals(coefficient);
        if (hasValue) emit(out, "mov", register, coefficient);
        for (int factor : new int[]{term.left(), term.right()}) {
            if (factor == -2 || factor == 0) continue;
            int source = factor == -1 ? 2 : 5 + order - factor;
            emit(out, hasValue ? "mul" : "mov", register, "$" + source);
            hasValue = true;
        }
        if (!hasValue) emit(out, "mov", register, 1);
    }
}
