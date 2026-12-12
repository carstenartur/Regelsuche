package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;

/** Fits the inverse link on training responses, then validates in the original response units. */
final class OuterFunctionSearch {
    private OuterFunctionSearch() {}

    private enum Link {
        EXP("exp_forward", "exp(", ")", 1, Math::log, Math::exp),
        NEGATIVE_EXP("negative_exp_forward", "-exp(", ")", 2, y -> Math.log(-y), v -> -Math.exp(v)),
        LOG("log_forward", "log(", ")", 1, OuterFunctionSearch::positiveExp, Math::log),
        RECIPROCAL("reciprocal_forward", "(1/(", "))", 2, v -> 1.0 / v, v -> 1.0 / v);

        final String family;
        final String prefix;
        final String suffix;
        final int operators;
        final DoubleUnaryOperator inverse;
        final DoubleUnaryOperator outer;

        Link(String family, String prefix, String suffix, int operators,
             DoubleUnaryOperator inverse, DoubleUnaryOperator outer) {
            this.family = family;
            this.prefix = prefix;
            this.suffix = suffix;
            this.operators = operators;
            this.inverse = inverse;
            this.outer = outer;
        }
    }

    static List<EquationModel> fit(double[][] x, double[] y, EquationSearchOptions.ForwardSearch config) {
        var candidates = new ArrayList<EquationModel>();
        for (Link link : Link.values()) {
            double[] transformed = Arrays.stream(y).map(link.inverse).toArray();
            if (!Arrays.stream(transformed).allMatch(Double::isFinite)) continue;
            var stages = ForwardEquationSearch.fit(x, transformed, config.targetNmse(), config.maxTerms());
            for (int stage = 1; stage < stages.size(); stage++) {
                EquationModel inner = stages.get(stage);
                ToDoubleFunction<double[]> prediction = row -> evaluate(link, inner.predict(row));
                if (inner.nativeProgram().isPresent()) {
                    var argument = inner.nativeProgram().orElseThrow().requireFinite();
                    var output = switch (link) {
                        case EXP -> argument.exp();
                        case NEGATIVE_EXP -> argument.exp().negate();
                        case LOG -> argument.log();
                        case RECIPROCAL -> ScientificNativeProgram.literal(1).divide(argument);
                    };
                    prediction = output.requireFinite();
                }
                candidates.add(new EquationModel(link.family, link.prefix + inner.expression() + link.suffix,
                        inner.complexity() + link.operators, inner.fittedParameterCount(),
                        prediction));
            }
        }
        return candidates;
    }

    /** A logarithm's inverse training transform must remain positive and invertible.
     * Forward exponential predictions instead retain a correctly rounded zero. */
    private static double positiveExp(double x) {
        double value = Math.exp(x);
        return value > 0 && Double.isFinite(value) ? value : Double.NaN;
    }

    private static double evaluate(Link link, double value) {
        if (!Double.isFinite(value)) return Double.NaN;
        double result = link.outer.applyAsDouble(value);
        return Double.isFinite(result) ? result : Double.NaN;
    }
}
