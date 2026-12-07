package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;

import static de.regelsuche.math.algorithms.sequence.LodaRecurrences.emit;

/** Standalone encodings use the quotient and remainder of a decreasing nonnegative register. */
final class RadixValueLoda {
    private RadixValueLoda() {}

    static String export(RadixValueLaws.Relation relation, int first, RadixValueLaws.Encoding encoding) {
        var out = new StringBuilder("#offset ").append(first).append('\n');
        int base = relation.base();
        if (relation.kind() == RadixValueLaws.Kind.CARRYLESS_ADD && base == 2 && encoding == RadixValueLaws.Encoding.SHORTEST) {
            // Each output bit is (input bit + constant bit) mod 2.
            emit(out, "bxo", 0, relation.parameter());
            return out.toString();
        }
        switch (relation.kind()) {
            case CARRYLESS_ADD -> carryless(out, base, relation.parameter());
            case CONCAT_SUCCESSOR -> {
                emit(out, "mov", 1, "$0");
                emit(out, "add", 1, 1);
                emit(out, "mov", 2, "$1");
                out.append("lpb $2\n");
                emit(out, "div", 2, base);
                emit(out, "mul", 0, base);
                out.append("lpe\n");
                emit(out, "add", 0, "$1");
            }
            case DIGIT_POWER_SUM, RECODE -> {
                boolean sum = relation.kind() == RadixValueLaws.Kind.DIGIT_POWER_SUM;
                if (!sum) emit(out, "mov", 3, 1);
                out.append("lpb $0\n");
                emit(out, "mov", 2, "$0");
                emit(out, "mod", 2, base);
                if (sum && relation.parameter() > 1) emit(out, "pow", 2, relation.parameter());
                if (!sum) emit(out, "mul", 2, "$3");
                emit(out, "add", 1, "$2");
                if (!sum) emit(out, "mul", 3, relation.parameter());
                emit(out, "div", 0, base);
                out.append("lpe\n");
                emit(out, "mov", 0, "$1");
                if (!BigInteger.ONE.equals(relation.scale())) emit(out, "mul", 0, relation.scale());
                if (relation.bias().signum() != 0) emit(out, "add", 0, relation.bias());
            }
        }
        return out.toString();
    }

    private static void carryless(StringBuilder out, int base, int addend) {
        emit(out, "mov", 1, "$0");
        emit(out, "add", 1, addend);
        emit(out, "mov", 2, addend);
        emit(out, "mov", 3, base);
        out.append("lpb $0\n");
        emit(out, "mov", 4, "$0");
        emit(out, "mod", 4, base);
        emit(out, "mov", 5, "$2");
        emit(out, "mod", 5, base);
        emit(out, "add", 4, "$5");
        emit(out, "div", 4, base);
        emit(out, "mul", 4, "$3");
        emit(out, "sub", 1, "$4");
        emit(out, "div", 0, base);
        emit(out, "div", 2, base);
        emit(out, "mul", 3, base);
        out.append("lpe\n");
        emit(out, "mov", 0, "$1");
    }
}
