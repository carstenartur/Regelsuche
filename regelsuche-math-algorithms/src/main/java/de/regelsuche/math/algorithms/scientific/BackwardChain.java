package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.ArrayList;

/**
 * Meet an existing graph term by undoing two operations at one observation.
 * Inverses and quantization only generate proposals. Every observation must
 * pass a forward replay before the caller can extend the graph. The fitting
 * and independent confirmation checks remain the caller's responsibility.
 */
final class BackwardChain {
    interface Builder {
        boolean spend(int rows);
        int extend(Op op, int left, int right);
    }

    private static final int MAX_OPERANDS = 20;
    private static final int MAX_PROBES = 16;

    private BackwardChain() {}

    /**
     * A unary operation has no operand. A square reuses the unknown term.
     * For binary operations reverse means that the known operand is on the left.
     * Periodic alternatives apply to the anchor only. Other rows can cross
     * branches freely because they are checked in the forward direction.
     */
    private record Step(Op op, int operand, boolean reverse, double shift) {
        double inverse(double wanted, ExpressionGraph graph, int anchor) {
            double b = operand < 0 ? 0 : graph.get(operand).values[anchor];
            return switch (op) {
                case ADD -> wanted - b;
                case SUBTRACT -> reverse ? b - wanted : wanted + b;
                case MULTIPLY -> operand >= 0 ? wanted / b : (reverse ? -1 : 1) * Math.sqrt(wanted);
                case DIVIDE -> reverse ? b / wanted : b == 0 ? Double.NaN : wanted * b;
                case SIN -> shift + (reverse ? -1 : 1) * Math.asin(wanted);
                case COS -> shift + (reverse ? -1 : 1) * Math.acos(wanted);
                case TAN -> shift + Math.atan(wanted);
                case EXP -> Math.log(wanted);
                case LOG -> Math.exp(wanted);
                case SQRT -> wanted < 0 ? Double.NaN : wanted * wanted;
                default -> throw new IllegalStateException("unknown inverse");
            };
        }

        double forward(double a, ExpressionGraph graph, int i) {
            if (operand < 0) return op.evaluate(a, a);
            double b = graph.get(operand).values[i];
            return reverse ? op.evaluate(b, a) : op.evaluate(a, b);
        }

        int build(int child, Builder builder) {
            if (operand < 0) return builder.extend(op, child, op == MULTIPLY ? child : -1);
            return reverse ? builder.extend(op, operand, child) : builder.extend(op, child, operand);
        }
    }

    private static Step[] steps(FormulaLanguage language, int[] operands) {
        var list = new ArrayList<Step>();
        for (Op op : new Op[]{EXP, LOG, SQRT, SIN, COS, TAN, MULTIPLY}) {
            if (!language.allows(GraphSearch.operator(op))) continue;
            list.add(new Step(op, -1, false, 0));
            if (op == COS || op == MULTIPLY) list.add(new Step(op, -1, true, 0));
            if (op == SIN || op == TAN) {
                list.add(new Step(op, -1, op == SIN, Math.PI));
                list.add(new Step(op, -1, op == SIN, -Math.PI));
            }
        }
        for (int i = 0; i < Math.min(MAX_OPERANDS, operands.length); i++) {
            for (Op op : new Op[]{ADD, SUBTRACT, MULTIPLY, DIVIDE}) {
                if (!language.allows(GraphSearch.operator(op))) continue;
                list.add(new Step(op, operands[i], false, 0));
                if (op == SUBTRACT || op == DIVIDE) list.add(new Step(op, operands[i], true, 0));
            }
        }
        return list.toArray(Step[]::new);
    }

    // Keep the sign, exponent and 20 fraction bits. Merge very small residuals
    // around zero so a rounded cancellation can still produce a proposal.
    private static int key(double value) {
        return Math.abs(value) < 1e-12 ? 0 : (int) (Double.doubleToRawLongBits(value) >>> 32);
    }

    private static boolean matches(ExpressionGraph graph, double[] target, double[] values, Step outer, Step inner) {
        for (int i = 0; i < target.length; i++) {
            double intermediate = inner.forward(values[i], graph, i);
            if (!Double.isFinite(intermediate)) return false;
            double actual = outer.forward(intermediate, graph, i);
            if (!Double.isFinite(actual)
                    || Math.abs(target[i] - actual) > 1e-11 * Math.abs(target[i]) + 32 * Math.ulp(target[i])) {
                return false;
            }
        }
        return true;
    }

    static int search(ExpressionGraph graph, double[] target, FormulaLanguage language,
                      int[] operands, int[] pool, Builder builder) {
        int n = target.length;
        if (n == 0 || pool.length == 0 || !builder.spend(n)) return 0;
        Step[] choices = steps(language, operands);
        if (choices.length == 0) return 0;
        int anchor = 0;
        for (int i = 1; i < n; i++) {
            if (target[i] != 0 && (target[anchor] == 0
                    || Math.abs(Math.getExponent(target[i])) < Math.abs(Math.getExponent(target[anchor])))) anchor = i;
        }
        int[] head = new int[Integer.highestOneBit(pool.length) << 1];
        int shift = 32 - Integer.numberOfTrailingZeros(head.length);
        int[] next = new int[pool.length];
        // Earlier pool entries win ties in crowded buckets.
        for (int i = pool.length - 1; i >= 0; i--) {
            if (!builder.spend(n)) return 0;
            int bin = (key(graph.get(pool[i]).values[anchor]) * 0x9e3779b9) >>> shift;
            next[i] = head[bin];
            head[bin] = i + 1;
        }
        int found = 0;
        for (Step outer : choices) {
            if (!builder.spend(n)) return found;
            double middle = outer.inverse(target[anchor], graph, anchor);
            if (!Double.isFinite(middle)) continue;
            for (Step inner : choices) {
                if (!builder.spend(n)) return found;
                double wanted = inner.inverse(middle, graph, anchor);
                if (!Double.isFinite(wanted)) continue;
                int key = key(wanted);
                for (int delta = 0; delta < 3; delta++) {
                    int neighbour = key + (delta == 0 ? 0 : delta == 1 ? -1 : 1);
                    int bin = (neighbour * 0x9e3779b9) >>> shift;
                    int probes = 0;
                    for (int j = head[bin]; j != 0 && probes++ < MAX_PROBES; j = next[j - 1]) {
                        if (!builder.spend(n)) return found;
                        Probe result = probe(graph, target, pool[j - 1], anchor, neighbour, outer, inner, builder);
                        if (result == Probe.EXHAUSTED) return found;
                        if (result == Probe.MATCH) found++;
                    }
                }
            }
        }
        return found;
    }

    private enum Probe { MISS, MATCH, EXHAUSTED }

    private static Probe probe(ExpressionGraph graph, double[] target, int id, int anchor, int neighbour,
                               Step outer, Step inner, Builder builder) {
        double[] values = graph.get(id).values;
        if (key(values[anchor]) != neighbour) return Probe.MISS;
        if (!builder.spend(2 * target.length)) return Probe.EXHAUSTED;
        if (!matches(graph, target, values, outer, inner)) return Probe.MISS;
        if (!builder.spend(target.length)) return Probe.EXHAUSTED;
        int child = inner.build(id, builder);
        if (child < 0) return Probe.MISS;
        if (!builder.spend(target.length)) return Probe.EXHAUSTED;
        return outer.build(child, builder) >= 0 ? Probe.MATCH : Probe.MISS;
    }
}
