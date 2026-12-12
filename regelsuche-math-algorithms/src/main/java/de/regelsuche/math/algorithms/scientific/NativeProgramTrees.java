package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Strict data conversion for the native runtime language, never display parsing. */
final class NativeProgramTrees {
    private static final String PREFIX = "native_";

    private NativeProgramTrees() {}

    static NativeScalarNode remap(NativeScalarNode node, int[] columns) {
        return switch (node) {
            case NativeScalarNode.Input input -> {
                if (input.column() >= columns.length) throw invalid();
                yield new NativeScalarNode.Input(columns[input.column()]);
            }
            case NativeScalarNode.Literal literal -> literal;
            case NativeScalarNode.Scalar scalar -> new NativeScalarNode.Scalar(scalar.operation(),
                    remap(scalar.left(), columns), scalar.right() == null ? null : remap(scalar.right(), columns));
            case NativeScalarNode.Finite finite -> new NativeScalarNode.Finite(remap(finite.operand(), columns));
            case NativeScalarNode.Denominator denominator -> new NativeScalarNode.Denominator(
                    remap(denominator.sum(), columns), remap(denominator.magnitude(), columns), denominator.requireFinite());
            case NativeScalarNode.LogProduct product -> new NativeScalarNode.LogProduct(product.coefficient(),
                    product.factors().stream().map(f -> new NativeScalarNode.Factor(remap(f.base(), columns), f.exponent(), f.parity())).toList());
        };
    }

    static Expr tree(NativeScalarNode node) {
        return switch (node) {
            case NativeScalarNode.Input input -> new VariableExpr("x" + input.column());
            case NativeScalarNode.Literal literal -> ScientificFormula.literalTree(literal.value());
            case NativeScalarNode.Scalar scalar -> new FunctionExpr(PREFIX + scalar.operation().symbol(), scalar.right() == null
                    ? List.of(tree(scalar.left())) : List.of(tree(scalar.left()), tree(scalar.right())));
            case NativeScalarNode.Finite finite -> new FunctionExpr(PREFIX + "finite", tree(finite.operand()));
            case NativeScalarNode.Denominator denominator -> new FunctionExpr(PREFIX
                    + (denominator.requireFinite() ? "finite_denominator" : "denominator"),
                    List.of(tree(denominator.sum()), tree(denominator.magnitude())));
            case NativeScalarNode.LogProduct product -> productTree(product);
        };
    }

    private static Expr productTree(NativeScalarNode.LogProduct product) {
        var arguments = new ArrayList<Expr>();
        arguments.add(ScientificFormula.literalTree(product.coefficient()));
        for (var factor : product.factors()) {
            String parity = factor.parity() < 0 ? "nonnegative" : factor.parity() == 0 ? "even" : "odd";
            arguments.add(new FunctionExpr(PREFIX + "factor_" + parity,
                    List.of(tree(factor.base()), ScientificFormula.literalTree(factor.exponent()))));
        }
        return new FunctionExpr(PREFIX + "signed_log_product", arguments);
    }

    static NativeScalarNode restore(Expr tree, int columns) {
        return restore(Objects.requireNonNull(tree, "tree"), columns, 0, new int[] {ScientificNativeProgram.MAX_NODES});
    }

    private static NativeScalarNode restore(Expr tree, int columns, int depth, int[] remaining) {
        visit(depth, remaining);
        if (tree instanceof VariableExpr variable) return input(variable, columns);
        if (!(tree instanceof FunctionExpr function)) throw invalid();
        if (ScientificFormula.isLiteral(function)) return new NativeScalarNode.Literal(literal(function));
        String name = function.name();
        if (name.equals(PREFIX + "signed_log_product")) return product(function, columns, depth, remaining);
        if (name.equals(PREFIX + "finite")) {
            arity(function, 1);
            return new NativeScalarNode.Finite(restore(function.argument(), columns, depth + 1, remaining));
        }
        if (name.equals(PREFIX + "denominator") || name.equals(PREFIX + "finite_denominator")) {
            arity(function, 2);
            return new NativeScalarNode.Denominator(restore(function.argument(), columns, depth + 1, remaining),
                    restore(function.arguments().get(1), columns, depth + 1, remaining), name.equals(PREFIX + "finite_denominator"));
        }
        if (!name.startsWith(PREFIX)) throw invalid();
        NativeScalarNode.Operation operation;
        try { operation = NativeScalarNode.Operation.valueOf(name.substring(PREFIX.length()).toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { throw invalid(); }
        if (!name.equals(PREFIX + operation.symbol())) throw invalid();
        arity(function, operation.arity);
        var left = restore(function.argument(), columns, depth + 1, remaining);
        var right = operation.arity == 1 ? null : restore(function.arguments().get(1), columns, depth + 1, remaining);
        return new NativeScalarNode.Scalar(operation, left, right);
    }

    private static NativeScalarNode product(FunctionExpr function, int columns, int depth, int[] remaining) {
        if (function.arguments().isEmpty()) throw invalid();
        visit(depth + 1, remaining);
        double coefficient = literal(function.argument());
        var factors = new ArrayList<NativeScalarNode.Factor>();
        for (int i = 1; i < function.arguments().size(); i++) {
            visit(depth + 1, remaining);
            if (!(function.arguments().get(i) instanceof FunctionExpr factor)) throw invalid();
            arity(factor, 2);
            int parity = switch (factor.name()) {
                case "native_factor_nonnegative" -> -1;
                case "native_factor_even" -> 0;
                case "native_factor_odd" -> 1;
                default -> throw invalid();
            };
            var base = restore(factor.argument(), columns, depth + 2, remaining);
            visit(depth + 2, remaining);
            double exponent = literal(factor.arguments().get(1));
            factors.add(new NativeScalarNode.Factor(base, exponent, parity));
        }
        return new NativeScalarNode.LogProduct(coefficient, factors);
    }

    static NativeScalarNode formula(Expr tree) {
        return formula(tree, 0, new int[] {ScientificNativeProgram.MAX_NODES});
    }

    private static NativeScalarNode formula(Expr tree, int depth, int[] remaining) {
        visit(depth, remaining);
        if (tree instanceof VariableExpr variable) return input(variable, ScientificNativeProgram.MAX_COLUMNS);
        if (!(tree instanceof FunctionExpr function)) throw invalid();
        if (ScientificFormula.isLiteral(function)) return new NativeScalarNode.Literal(literal(function));
        var operation = NativeScalarNode.Operation.valueOf(ScientificFormula.operation(function).name());
        arity(function, operation.arity);
        return new NativeScalarNode.Scalar(operation, formula(function.argument(), depth + 1, remaining),
                operation.arity == 1 ? null : formula(function.arguments().get(1), depth + 1, remaining));
    }

    private static NativeScalarNode input(VariableExpr variable, int columns) {
        String name = variable.name();
        if (name.length() < 2 || name.length() > 3 || name.charAt(0) != 'x') throw invalid();
        int index;
        try { index = Integer.parseInt(name.substring(1)); }
        catch (NumberFormatException ex) { throw invalid(); }
        if (index < 0 || index >= columns || !name.equals("x" + index)) throw invalid();
        return new NativeScalarNode.Input(index);
    }

    private static double literal(Expr tree) {
        if (!(tree instanceof FunctionExpr function) || !ScientificFormula.isLiteral(function)) throw invalid();
        try {
            double value = ScientificFormula.literalValue(function);
            if (!ScientificFormula.literalTree(value).equals(function)) throw invalid();
            return value;
        } catch (IllegalArgumentException ex) { throw invalid(); }
    }

    private static void visit(int depth, int[] remaining) {
        if (depth > ScientificNativeProgram.MAX_DEPTH || --remaining[0] < 0) throw invalid();
    }

    private static void arity(FunctionExpr function, int arity) {
        if (function.arguments().size() != arity) throw invalid();
    }

    private static IllegalArgumentException invalid() { return new IllegalArgumentException("invalid bounded native program"); }
}
