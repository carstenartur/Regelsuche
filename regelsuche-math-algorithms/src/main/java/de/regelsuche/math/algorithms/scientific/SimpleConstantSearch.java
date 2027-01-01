package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/** Compares a new discrete hypothesis to the same model with freely fitted parameters. */
final class SimpleConstantSearch {
    private static final double PARAMETER_TOLERANCE = 1e-6;
    private static final double VALIDATION_ALLOWANCE = 1e-5;
    private static final double ROUNDOFF = 64 * Math.ulp(1.0);

    private SimpleConstantSearch() {}

    /** Family-specific reconstruction preserves its native arithmetic and domain checks. */
    private record Fit(ToDoubleFunction<double[]> raw, Supplier<EquationModel> variant)
            implements ToDoubleFunction<double[]> {
        @Override public double applyAsDouble(double[] row) { return raw.applyAsDouble(row); }
    }

    static ToDoubleFunction<double[]> underlyingPredictor(ToDoubleFunction<double[]> model) {
        return model instanceof Fit fit ? fit.raw() : model;
    }

    static EquationModel withVariant(EquationModel original, Supplier<EquationModel> variant) {
        return new EquationModel(original.family(), original.expression(), original.complexity(),
                original.fittedParameterCount(), new Fit(original.evaluator(), variant), original.signalComponent());
    }

    static double unit(double value) {
        return Math.abs(Math.abs(value) - 1.0) <= PARAMETER_TOLERANCE ? Math.copySign(1.0, value) : value;
    }

    static SmallRatio exponent(double value) {
        if (!Double.isFinite(value) || Math.abs(value) > 5) return null;
        for (int denominator = 1; denominator <= 4; denominator++) {
            int numerator = (int) Math.rint(value * denominator);
            if (Math.abs(value - (double) numerator / denominator) <= PARAMETER_TOLERANCE) {
                return new SmallRatio(numerator, denominator);
            }
        }
        return null;
    }

    static Optional<RankedEquation> validate(List<RankedEquation> ranked, double[][] x, double[] y,
                                            int[] interior, int[] edge) {
        return EquationSearchResult.lowestRelativeTail(ranked).flatMap(free -> {
            EquationModel model = free.model();
            EquationModel simple = variant(model);
            if (simple == null || !compatible(model, simple, x, y, interior) || !compatible(model, simple, x, y, edge)) {
                return Optional.empty();
            }
            var variant = new EquationModel("simple_constants_" + model.family(), simple.expression(),
                    simple.complexity(), simple.fittedParameterCount(), simple.evaluator());
            return ModelValidation.rank(List.of(variant), x, y, interior, edge).stream().findFirst();
        });
    }

    static EquationModel variant(EquationModel model) {
        if (model.evaluator() instanceof Fit fit) return fit.variant().get();
        return model.formula().isPresent() && model.signalComponent().isEmpty() ? bindFormula(model) : null;
    }

    private static boolean compatible(EquationModel free, EquationModel simple, double[][] x, double[] y, int[] rows) {
        double rawWorst = 0, boundWorst = 0;
        for (int row : rows) {
            rawWorst = Math.max(rawWorst, relative(free.predict(x[row]), y[row]));
            boundWorst = Math.max(boundWorst, relative(simple.predict(x[row]), y[row]));
        }
        // Preserve precision already resolved by the free model, especially on noiseless data.
        return Double.isFinite(boundWorst) && boundWorst <= rawWorst + Math.min(VALIDATION_ALLOWANCE, Math.max(ROUNDOFF, rawWorst));
    }

    private static double relative(double predicted, double actual) {
        if (!Double.isFinite(predicted)) return Double.POSITIVE_INFINITY;
        if (predicted == actual) return 0;
        return actual == 0 ? Double.POSITIVE_INFINITY : Math.abs(predicted / actual - 1);
    }

    private static EquationModel bindFormula(EquationModel model) {
        ScientificFormula original = model.formula().orElseThrow();
        ScientificFormula bound = bindTree(original.tree(), false);
        if (original.tree().equals(bound.tree())) return null;
        return new EquationModel(model.family(), bound.expression(), bound.boundedOperationCount() + 1, bound);
    }

    private static ScientificFormula bindTree(Expr node, boolean isExponent) {
        if (node instanceof VariableExpr variable) return ScientificFormula.input(Integer.parseInt(variable.name().substring(1)));
        var fn = (FunctionExpr) node;
        if (ScientificFormula.isLiteral(fn)) {
            double value = ScientificFormula.literalValue(fn);
            SmallRatio ratio = isExponent ? exponent(value) : null;
            if (ratio != null && ratio.denominator() > 1 && (ratio.value() != value || ratio.denominator() == 3)) {
                return ScientificFormula.literal(ratio.numerator()).divide(ScientificFormula.literal(ratio.denominator()));
            }
            return ScientificFormula.literal(ratio == null ? unit(value) : ratio.value());
        }
        var op = ScientificFormula.operation(fn);
        var left = bindTree(fn.argument(), false);
        return fn.arguments().size() == 1 ? left.unary(op)
                : left.binary(op, bindTree(fn.arguments().get(1), op == ScientificFormula.Op.POWER));
    }
}
