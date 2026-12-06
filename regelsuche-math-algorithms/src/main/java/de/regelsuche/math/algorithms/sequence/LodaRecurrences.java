package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.List;
import java.util.Objects;

/** Compiles a learned polynomial recurrence with integer initial conditions to a standalone LODA program. */
public final class LodaRecurrences {
    private LodaRecurrences() {}

    /** FEWEST_INSTRUCTIONS may use a binomial primitive, whose native timing depends on the interpreter. */
    public enum PolynomialEncoding { FEWEST_INSTRUCTIONS, HORNER }

    public static String export(PolynomialRecurrences.Model model, int first, BigInteger parameter,
                                List<BigInteger> initial) {
        return export(model, first, parameter, initial, PolynomialEncoding.FEWEST_INSTRUCTIONS);
    }

    public static String export(PolynomialRecurrences.Model model, int first, BigInteger parameter,
                                List<BigInteger> initial, PolynomialEncoding encoding) {
        Objects.requireNonNull(encoding);
        Objects.requireNonNull(model);
        Objects.requireNonNull(parameter);
        initial = List.copyOf(initial);
        int order = model.order();
        if (initial.size() != order) throw new IllegalArgumentException("one initial value required per lag");
        var polynomial = LodaPolynomialExport.prove(model, first, parameter, initial, encoding);
        if (polynomial.isPresent()) return polynomial.orElseThrow();
        var output = startWindow(first, initial, first);
        emit(output, "mov", 1, 0);
        for (int i = 0; i < order; i++) {
            coefficient(output, model, i, parameter, true);
            emit(output, "mul", 3, "$" + (5 + i));
            emit(output, "add", 1, "$3");
        }
        coefficient(output, model, order, parameter, false);
        exactDivision(output);
        return endWindow(output, order, true);
    }

    /** $1 holds the output, $2 the absolute loop index, and successive window cells start at $5. */
    static StringBuilder startWindow(int first, List<BigInteger> initial, long index) {
        int order = initial.size();
        var output = new StringBuilder("#offset ").append(first).append('\n');
        // $0 is the requested index, $1 the output, $2 the window index, $3 a coefficient, $4 a scratch cell.
        if (first != 0) emit(output, "sub", 0, first);
        emit(output, "mov", 1, initial.getLast());
        for (int i = 0; i < order; i++) {
            emit(output, "mov", 5 + i, initial.get(i));
            if (initial.get(i).equals(initial.getLast())) continue;
            emit(output, "mov", 4, "$0");
            emit(output, "equ", 4, i);
            emit(output, "mul", 4, initial.get(i).subtract(initial.getLast()));
            emit(output, "add", 1, "$4");
        }
        if (index != 0) emit(output, "mov", 2, index);
        if (order > 1) emit(output, "sub", 0, order - 1);
        output.append("lpb $0\n");
        emit(output, "sub", 0, 1);
        return output;
    }

    static void exactDivision(StringBuilder output) {
        // loda-cpp evaluates a final loop iteration and rolls it back when the counter stops decreasing.
        // In that trial $0 is negative after sub. A divisor of one keeps a later undefined term from
        // rejecting the last requested, defined term. Every committed iteration retains its actual divisor.
        emit(output, "mov", 4, "$0");
        emit(output, "geq", 4, 0);
        emit(output, "mul", 3, "$4");
        emit(output, "equ", 4, 0);
        emit(output, "add", 3, "$4");
        // LODA division truncates. Reject singular and non-integral steps before a truncation can propagate.
        emit(output, "mov", 4, "$1");
        emit(output, "mod", 4, "$3");
        emit(output, "equ", 4, 0);
        emit(output, "div", 1, "$4");
        emit(output, "div", 1, "$3");
    }

    static String endWindow(StringBuilder output, int order, boolean usesIndex) {
        for (int i = 0; i + 1 < order; i++) emit(output, "mov", 5 + i, "$" + (6 + i));
        emit(output, "mov", 4 + order, "$1");
        if (usesIndex) emit(output, "add", 2, 1);
        output.append("lpe\nmov $0,$1\n");
        return output.toString();
    }

    private static void coefficient(StringBuilder output, PolynomialRecurrences.Model model, int lag,
                                    BigInteger parameter, boolean negate) {
        for (int i = model.indexDegree(); i >= 0; i--) {
            BigInteger value = BigInteger.ZERO;
            for (int j = model.parameterDegree(); j >= 0; j--) {
                value = value.multiply(parameter).add(model.coefficient(lag, i, j));
            }
            if (negate) value = value.negate();
            if (i == model.indexDegree()) emit(output, "mov", 3, value);
            else {
                emit(output, "mul", 3, "$2");
                if (value.signum() != 0) emit(output, "add", 3, value);
            }
        }
    }

    static void emit(StringBuilder out, String operation, int destination, Object operand) {
        out.append(operation).append(" $").append(destination).append(',').append(operand).append('\n');
    }
}
