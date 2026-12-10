package de.regelsuche.sdk.optimization;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Explicit field semantics inside the ordinary typed computation IR. Java int/byte kinds
 * alone never declare a field. Every operation binds degree, polynomial and representation.
 */
public final class BinaryFieldExpressions {
    private BinaryFieldExpressions() { }
    public enum Representation { POLYNOMIAL_LOW_BITS_INT }
    public record Field(int degree, int polynomial, Representation representation) {
        public Field {
            Objects.requireNonNull(representation);
            if (degree < 2 || degree > 8 || polynomial < 4 || polynomial > 511
                    || 31 - Integer.numberOfLeadingZeros(polynomial) != degree)
                throw new IllegalArgumentException("BINARY_FIELD_DESCRIPTOR_RANGE");
        }
        public int mask() { return (1 << degree) - 1; }
    }

    /** Normalize any signed int by retaining its low degree polynomial coefficients. */
    public static Expr normalize(Field field, Expr value) { return operation(field, NumericOperation.FIELD_NORMALIZE, value); }
    public static Expr multiply(Field field, Expr left, Expr right) { return operation(field, NumericOperation.FIELD_MULTIPLY, left, right); }
    public static Expr square(Field field, Expr value) { return operation(field, NumericOperation.FIELD_SQUARE, value); }
    /** Public nonnegative exponent; exponent zero returns one, including for the zero operand. */
    public static Expr power(Field field, Expr value, int exponent) {
        if (exponent < 0 || exponent > 4095) throw new IllegalArgumentException("BINARY_FIELD_EXPONENT_RANGE");
        return operation(field, NumericOperation.FIELD_POWER, value, JavaExpressions.literal(exponent));
    }
    /** Total convention: zero maps to zero. A partial inverse is deliberately a different, unsupported operation. */
    public static Expr inverseOrZero(Field field, Expr value) { return operation(field, NumericOperation.FIELD_INVERSE_OR_ZERO, value); }

    static Expr linearMap(Field field, Expr value, List<Integer> columns) {
        long packed = 0;
        for (int bit = 0; bit < columns.size(); bit++) packed |= (long) columns.get(bit) << (8 * bit);
        return operation(field, NumericOperation.FIELD_LINEAR_MAP, value, JavaExpressions.literal(packed));
    }
    static Expr pack(Field field, List<Expr> values) { return operation(field, NumericOperation.FIELD_PACK, values.toArray(Expr[]::new)); }
    static Expr packedMultiply(Field field, Expr scalar, Expr values, int lanes, long selectionMask) {
        return operation(field, NumericOperation.FIELD_PACKED_MULTIPLY, scalar, values,
            JavaExpressions.literal(lanes), JavaExpressions.literal(selectionMask));
    }
    static Expr lane(Field field, Expr packed, int index) { return operation(field, NumericOperation.FIELD_LANE, packed, JavaExpressions.literal(index)); }
    private static Expr operation(Field field, NumericOperation operation, Expr... values) {
        Objects.requireNonNull(field);
        var arguments = new ArrayList<>(List.of(values));
        arguments.add(JavaExpressions.literal(field.degree())); arguments.add(JavaExpressions.literal(field.polynomial()));
        arguments.add(JavaExpressions.literal(field.representation().ordinal()));
        return JavaExpressions.operation(resultKind(operation), operation, arguments.toArray(Expr[]::new));
    }

    static boolean accepts(NumericOperation operation) { return operation != null && operation.name().startsWith("FIELD_"); }
    static boolean isField(Expr expression) { return accepts(JavaExpressions.operationOf(expression).orElse(null)); }
    static NumericKind resultKind(NumericOperation operation) {
        return operation == NumericOperation.FIELD_PACK || operation == NumericOperation.FIELD_PACKED_MULTIPLY
            ? NumericKind.LONG : NumericKind.INT;
    }
    record Decoded(Field field, NumericOperation operation, List<Expr> values) {
        Decoded { values = List.copyOf(values); }
        int integer(int index) { return intLiteral(values.get(index)); }
        long word(int index) { return longLiteral(values.get(index)); }
        List<Integer> columns() {
            var columns = new ArrayList<Integer>();
            long bits = word(1);
            for (int i = 0; i < field.degree(); i++) columns.add((int) ((bits >>> (8 * i)) & 255));
            return List.copyOf(columns);
        }
    }

    /** Decode data, never a proof label. Unsupported representation codes are rejected. */
    static Decoded decode(Expr expression) {
        var operation = JavaExpressions.operationOf(expression).orElseThrow();
        if (!accepts(operation) || !(expression instanceof FunctionExpr function)
                || JavaExpressions.resultKind(expression) != resultKind(operation))
            throw new IllegalArgumentException("BINARY_FIELD_OPERATION_KIND");
        var arguments = function.arguments();
        if (arguments.size() < 4 || arguments.size() > 11) throw new IllegalArgumentException("BINARY_FIELD_ARITY");
        int start = arguments.size() - 3;
        if (intLiteral(arguments.get(start + 2)) != Representation.POLYNOMIAL_LOW_BITS_INT.ordinal())
            throw new IllegalArgumentException("BINARY_FIELD_REPRESENTATION");
        var field = new Field(intLiteral(arguments.get(start)), intLiteral(arguments.get(start + 1)), Representation.POLYNOMIAL_LOW_BITS_INT);
        var decoded = new Decoded(field, operation, arguments.subList(0, start));
        requireShape(decoded);
        return decoded;
    }

    private static void requireShape(Decoded decoded) {
        int count = decoded.values().size();
        int expected = switch (decoded.operation()) {
            case FIELD_NORMALIZE, FIELD_SQUARE, FIELD_INVERSE_OR_ZERO -> 1;
            case FIELD_MULTIPLY, FIELD_POWER, FIELD_LINEAR_MAP, FIELD_LANE -> 2;
            case FIELD_PACKED_MULTIPLY -> 4;
            case FIELD_PACK -> count;
            default -> throw new IllegalArgumentException("BINARY_FIELD_OPERATION");
        };
        if (count != expected || count < 1 || count > 8) throw new IllegalArgumentException("BINARY_FIELD_ARITY");
        switch (decoded.operation()) {
            case FIELD_POWER -> { if (decoded.integer(1) < 0 || decoded.integer(1) > 4095) throw new IllegalArgumentException("BINARY_FIELD_EXPONENT_RANGE"); }
            case FIELD_LINEAR_MAP -> {
                long columns = decoded.word(1);
                if (decoded.field().degree() < 8 && (columns >>> (8 * decoded.field().degree())) != 0)
                    throw new IllegalArgumentException("BINARY_FIELD_COLUMN_LAYOUT");
                for (int column : decoded.columns()) if (column > decoded.field().mask())
                    throw new IllegalArgumentException("BINARY_FIELD_COLUMN_RANGE");
            }
            case FIELD_LANE -> { if (decoded.integer(1) < 0 || decoded.integer(1) > 7) throw new IllegalArgumentException("BINARY_FIELD_LANE_RANGE"); }
            case FIELD_PACKED_MULTIPLY -> {
                if (decoded.integer(2) < 1 || decoded.integer(2) > 8) throw new IllegalArgumentException("BINARY_FIELD_LANE_RANGE");
                decoded.word(3);
            }
            default -> { }
        }
    }
    static int intLiteral(Expr expression) {
        if (!JavaExpressions.isLiteral(expression) || JavaExpressions.resultKind(expression) != NumericKind.INT)
            throw new IllegalArgumentException("BINARY_FIELD_INT_METADATA");
        return (Integer) JavaExpressions.literalValue(expression);
    }
    static long longLiteral(Expr expression) {
        if (!JavaExpressions.isLiteral(expression) || JavaExpressions.resultKind(expression) != NumericKind.LONG)
            throw new IllegalArgumentException("BINARY_FIELD_LONG_METADATA");
        return (Long) JavaExpressions.literalValue(expression);
    }
}
