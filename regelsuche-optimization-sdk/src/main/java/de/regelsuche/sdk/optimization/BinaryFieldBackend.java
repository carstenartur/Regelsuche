package de.regelsuche.sdk.optimization;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.search.program.ComputationBackend;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fixed public loops and computed masks; no operand selects a table address. */
final class BinaryFieldBackend {
    private BinaryFieldBackend() { }

    static ComputationBackend.Operation operation(Expr expression) {
        var decoded = BinaryFieldExpressions.decode(expression);
        var arguments = new ArrayList<>(Collections.nCopies(decoded.values().size() + 3, NumericKind.INT.type()));
        switch (decoded.operation()) {
            case FIELD_LINEAR_MAP -> arguments.set(1, NumericKind.LONG.type());
            case FIELD_LANE -> arguments.set(0, NumericKind.LONG.type());
            case FIELD_PACKED_MULTIPLY -> {
                arguments.set(1, NumericKind.LONG.type()); arguments.set(3, NumericKind.LONG.type());
            }
            default -> { }
        }
        int degree = decoded.field().degree();
        long cost = switch (decoded.operation()) {
            case FIELD_NORMALIZE -> 1;
            case FIELD_MULTIPLY, FIELD_SQUARE -> multiplyWork(degree);
            case FIELD_LINEAR_MAP -> squareWork(degree);
            case FIELD_POWER -> powerWork(degree, decoded.integer(1));
            case FIELD_INVERSE_OR_ZERO -> powerWork(degree, (1 << degree) - 2);
            case FIELD_PACK -> 3L * decoded.values().size();
            case FIELD_PACKED_MULTIPLY -> 11L * degree + 3;
            case FIELD_LANE -> 2;
            default -> throw new IllegalArgumentException("BINARY_FIELD_OPERATION");
        };
        return new ComputationBackend.Operation(((FunctionExpr) expression).name(), arguments,
            BinaryFieldExpressions.resultKind(decoded.operation()).type(), cost, 1);
    }

    // Relative operations in this backend, never a measured machine-speed claim.
    static long multiplyWork(int degree) { return 8L * degree + 4; }
    static long squareWork(int degree) { return 4L * degree; }
    private static long powerWork(int degree, int exponent) {
        int bits = Integer.SIZE - Integer.numberOfLeadingZeros(exponent);
        return (bits + Integer.bitCount(exponent)) * multiplyWork(degree) + bits + 1;
    }

    static Object apply(NumericOperation operation, List<Object> arguments) {
        int count = arguments.size() - 3;
        if (count < 1 || count > 8 || ((Integer) arguments.get(count + 2)) != 0)
            throw new IllegalArgumentException("BINARY_FIELD_RUNTIME_LAYOUT");
        var field = new BinaryFieldExpressions.Field((Integer) arguments.get(count),
            (Integer) arguments.get(count + 1), BinaryFieldExpressions.Representation.POLYNOMIAL_LOW_BITS_INT);
        return switch (operation) {
            case FIELD_NORMALIZE -> (Integer) arguments.getFirst() & field.mask();
            case FIELD_MULTIPLY -> multiply(field, (Integer) arguments.getFirst(), (Integer) arguments.get(1));
            case FIELD_SQUARE -> multiply(field, (Integer) arguments.getFirst(), (Integer) arguments.getFirst());
            case FIELD_POWER -> power(field, (Integer) arguments.getFirst(), (Integer) arguments.get(1));
            case FIELD_INVERSE_OR_ZERO -> power(field, (Integer) arguments.getFirst(), (1 << field.degree()) - 2);
            case FIELD_LINEAR_MAP -> linear(field, (Integer) arguments.getFirst(), (Long) arguments.get(1));
            case FIELD_PACK -> pack(field, arguments, count);
            case FIELD_PACKED_MULTIPLY -> packed(field, (Integer) arguments.getFirst(),
                (Long) arguments.get(1), (Long) arguments.get(3));
            case FIELD_LANE -> (int) (((Long) arguments.getFirst() >>> (8 * (Integer) arguments.get(1))) & field.mask());
            default -> throw new IllegalArgumentException("BINARY_FIELD_OPERATION");
        };
    }

    private static int multiply(BinaryFieldExpressions.Field field, int left, int right) {
        int x = left & field.mask(), y = right & field.mask(), result = 0;
        for (int bit = 0; bit < field.degree(); bit++) {
            result ^= x & -(y & 1); y >>>= 1;
            x = ((x << 1) ^ (field.polynomial() & -(x >>> (field.degree() - 1)))) & field.mask();
        }
        return result;
    }

    private static int power(BinaryFieldExpressions.Field field, int value, int exponent) {
        if (exponent < 0 || exponent > 4095) throw new IllegalArgumentException("BINARY_FIELD_EXPONENT_RANGE");
        int result = 1, base = value & field.mask();
        for (int remaining = exponent; remaining != 0; remaining >>>= 1) {
            if ((remaining & 1) != 0) result = multiply(field, result, base);
            base = multiply(field, base, base);
        }
        return result;
    }

    private static int linear(BinaryFieldExpressions.Field field, int value, long columns) {
        int result = 0;
        for (int bit = 0; bit < field.degree(); bit++)
            result ^= (int) ((columns >>> (8 * bit)) & 255) & -((value >>> bit) & 1);
        return result;
    }

    private static long pack(BinaryFieldExpressions.Field field, List<Object> arguments, int count) {
        long result = 0;
        for (int lane = 0; lane < count; lane++) result |= (long) ((Integer) arguments.get(lane) & field.mask()) << (8 * lane);
        return result;
    }

    private static long packed(BinaryFieldExpressions.Field field, int scalar, long values, long selector) {
        long result = 0; int multiple = scalar & field.mask();
        for (int bit = 0; bit < field.degree(); bit++) {
            result ^= ((values >>> bit) & selector) * multiple;
            multiple = ((multiple << 1) ^ (field.polynomial() & -(multiple >>> (field.degree() - 1)))) & field.mask();
        }
        return result;
    }
}
