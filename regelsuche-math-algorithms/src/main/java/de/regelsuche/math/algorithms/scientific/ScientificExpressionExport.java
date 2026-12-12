package de.regelsuche.math.algorithms.scientific;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Whether the actual native operation tree can be represented by the ordinary ordered
 * formula language. This is not a certificate for a symbolic engine that simplifies
 * expressions or a different implementation of transcendental functions.
 */
public record ScientificExpressionExport(Optional<ScientificFormula> orderedFormula, Set<Limitation> limitations) {
    public enum Limitation {
        OPAQUE_PREDICTOR, NONFINITE_LITERAL, FINITE_GUARD, DENOMINATOR_GUARD,
        SIGNED_LOG_PRODUCT, CBRT, LOG1P, NEGATE, EXPM1
    }

    public ScientificExpressionExport {
        Objects.requireNonNull(orderedFormula, "orderedFormula");
        limitations = Set.copyOf(limitations);
        if (orderedFormula.isPresent() == !limitations.isEmpty()) {
            throw new IllegalArgumentException("a formula projection must have no omitted native operations");
        }
    }

    /** Inspects the executing predictor, never parsing its display expression. */
    public static ScientificExpressionExport inspect(EquationModel model) {
        return Objects.requireNonNull(model, "model").nativeProgram()
                .map(ScientificNativeProgram::expressionExport)
                .orElseGet(() -> new ScientificExpressionExport(Optional.empty(), Set.of(Limitation.OPAQUE_PREDICTOR)));
    }

    static ScientificExpressionExport project(NativeScalarNode root) {
        var limitations = EnumSet.noneOf(Limitation.class);
        var formula = project(root, limitations);
        return new ScientificExpressionExport(Optional.ofNullable(formula), limitations);
    }

    private static ScientificFormula project(NativeScalarNode node, EnumSet<Limitation> limitations) {
        return switch (node) {
            case NativeScalarNode.Input input -> ScientificFormula.input(input.column());
            case NativeScalarNode.Literal literal -> literal(literal.value(), limitations);
            case NativeScalarNode.Scalar scalar -> scalar(scalar, limitations);
            case NativeScalarNode.Finite finite -> {
                limitations.add(Limitation.FINITE_GUARD);
                project(finite.operand(), limitations);
                yield null;
            }
            case NativeScalarNode.Denominator denominator -> {
                limitations.add(Limitation.DENOMINATOR_GUARD);
                project(denominator.sum(), limitations);
                project(denominator.magnitude(), limitations);
                yield null;
            }
            case NativeScalarNode.LogProduct product -> {
                limitations.add(Limitation.SIGNED_LOG_PRODUCT);
                for (var factor : product.factors()) project(factor.base(), limitations);
                yield null;
            }
        };
    }

    private static ScientificFormula literal(double value, EnumSet<Limitation> limitations) {
        if (Double.isFinite(value)) return ScientificFormula.literal(value);
        limitations.add(Limitation.NONFINITE_LITERAL);
        return null;
    }

    private static ScientificFormula scalar(NativeScalarNode.Scalar scalar, EnumSet<Limitation> limitations) {
        var left = project(scalar.left(), limitations);
        var right = scalar.right() == null ? null : project(scalar.right(), limitations);
        var unsupported = switch (scalar.operation()) {
            case CBRT -> Limitation.CBRT;
            case LOG1P -> Limitation.LOG1P;
            case NEGATE -> Limitation.NEGATE;
            case EXPM1 -> Limitation.EXPM1;
            default -> null;
        };
        if (unsupported != null) limitations.add(unsupported);
        if (unsupported != null || left == null || scalar.right() != null && right == null) return null;
        var operation = ScientificFormula.Op.valueOf(scalar.operation().name());
        return right == null ? left.unary(operation) : left.binary(operation, right);
    }
}
