package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.PowerProductSearch.Factor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/** One elementary function of a measured coordinate or a pairwise arithmetic expression. */
final class ElementaryFactors {
    private static final List<Operation> OPERATIONS = List.of(
            new Operation("sin($)", 1, Math::sin),
            new Operation("cos($)", 1, Math::cos),
            new Operation("exp($)", 1, Math::exp),
            new Operation("log($)", 1, Math::log),
            new Operation("(1-$**2)", 4, v -> 1 - v * v),
            new Operation("(1+$**2)", 4, v -> 1 + v * v));
    private static final List<Operation> PAIR_SHIFTS = List.of(
            new Operation("(1+$)", 2, v -> 1 + v), new Operation("(1-$)", 2, v -> 1 - v));

    private ElementaryFactors() {}

    static List<Factor> forFeatures(int features) {
        var result = new ArrayList<Factor>();
        for (int i = 0; i < features; i++) {
            int index = i;
            transform(result, new Factor("x" + i, 1, row -> row[index]), OPERATIONS);
            for (int j = i + 1; j < features; j++) {
                pair(result, i, j, "+", (a, b) -> a + b);
                pair(result, i, j, "-", (a, b) -> a - b);
                pair(result, i, j, "*", (a, b) -> a * b);
                pair(result, i, j, "/", (a, b) -> a / b);
                pair(result, j, i, "/", (a, b) -> a / b);
            }
        }
        return result;
    }

    private static void pair(List<Factor> result, int i, int j, String operator, DoubleBinaryOperator value) {
        Factor argument = new Factor("(x" + i + operator + "x" + j + ")", 3,
                row -> value.applyAsDouble(row[i], row[j]));
        transform(result, argument, OPERATIONS);
        transform(result, argument, PAIR_SHIFTS);
    }

    private static void transform(List<Factor> result, Factor argument, List<Operation> operations) {
        for (Operation op : operations) {
            result.add(new Factor(op.pattern.replace("$", argument.text()), argument.complexity() + op.cost,
                    row -> {
                        double value = argument.value().applyAsDouble(row);
                        return Double.isFinite(value) ? op.function.applyAsDouble(value) : Double.NaN;
                    }));
        }
    }

    private record Operation(String pattern, int cost, DoubleUnaryOperator function) {}
}
