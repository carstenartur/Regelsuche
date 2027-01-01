package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.FunctionExpr;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Objects;

/**
 * An immutable proposal ordering learned from a separate corpus of successful formulas.
 * Only operator frequencies and directed operator pairs survive training. The caller
 * must keep evaluation cases out of this corpus. The prior never judges the fit.
 */
public final class CompositionPrior {
    private static final int SIZE = FormulaOperator.values().length;
    private static final int MAX_FORMULAS = 65_536;
    private static final int MAX_OPERATIONS = 1_048_576;
    private static final CompositionPrior EMPTY = new CompositionPrior(new double[0], new double[0][]);

    private final double[] frequency;
    private final double[][] conditional;

    private CompositionPrior(double[] frequency, double[][] conditional) {
        this.frequency = frequency;
        this.conditional = conditional;
    }

    /** Neutral ordering, including when there are no usable successes. */
    public static CompositionPrior empty() { return EMPTY; }

    public boolean isEmpty() { return frequency.length == 0; }

    /**
     * Learn from portable trees of at most 8,192 operations. Leaves and other
     * formulas provide no evidence. Reject oversized corpora rather than training
     * on an order-dependent prefix.
     *
     * @throws IllegalArgumentException above 65,536 formulas or 1,048,576 usable operations
     */
    public static CompositionPrior learn(Iterable<ScientificFormula> successes) {
        double[] counts = new double[SIZE];
        double[][] pairs = new double[SIZE][SIZE];
        int formulas = 0;
        int operations = 0;
        for (var formula : successes) {
            if (++formulas > MAX_FORMULAS) throw new IllegalArgumentException("too many prior formulas");
            if (!usable(formula)) continue;
            operations += formula.boundedOperationCount();
            if (operations > MAX_OPERATIONS) throw new IllegalArgumentException("too many prior operations");
            visit(formula, (parent, child) -> {
                counts[child]++;
                if (parent >= 0) pairs[parent][child]++;
                return 0;
            });
        }
        if (operations == 0) return empty();
        // Add one observation per operator. Each conditional distribution then
        // backs off to the marginal with the weight of a single observation.
        for (int i = 0; i < SIZE; i++) counts[i] = (counts[i] + 1) / (operations + SIZE);
        for (double[] row : pairs) {
            double total = Arrays.stream(row).sum();
            for (int i = 0; i < SIZE; i++) row[i] = (row[i] + counts[i]) / (total + 1);
        }
        return new CompositionPrior(counts, pairs);
    }

    double weight(FormulaOperator parent, FormulaOperator child) {
        return isEmpty() ? 0 : conditional[parent.ordinal()][child.ordinal()];
    }

    /** Mean of the n node and n-1 edge probabilities, independent of leaf identities. */
    double score(ScientificFormula formula) {
        if (isEmpty() || !usable(formula)) return 0;
        double total = visit(formula, (parent, child) ->
                frequency[child] + (parent < 0 ? 0 : conditional[parent][child]));
        return total / (2 * formula.boundedOperationCount() - 1);
    }

    private static boolean usable(ScientificFormula formula) {
        int n = Objects.requireNonNull(formula, "formula").boundedOperationCount();
        return n > 0 && n <= 8192 && formula.portableTree().isPresent();
    }

    @FunctionalInterface
    private interface Observation {
        double add(int parent, int child);
    }

    private record Frame(int parent, FunctionExpr function) { }

    private static double visit(ScientificFormula formula, Observation observation) {
        var pending = new ArrayDeque<Frame>();
        pending.push(new Frame(-1, (FunctionExpr) formula.tree()));
        double total = 0;
        while (!pending.isEmpty()) {
            var frame = pending.pop();
            var function = frame.function();
            int child = FormulaOperator.valueOf(ScientificFormula.operation(function).name()).ordinal();
            total += observation.add(frame.parent(), child);
            for (var argument : function.arguments()) {
                if (argument instanceof FunctionExpr nested && !ScientificFormula.isLiteral(nested)) {
                    pending.push(new Frame(child, nested));
                }
            }
        }
        return total;
    }
}
