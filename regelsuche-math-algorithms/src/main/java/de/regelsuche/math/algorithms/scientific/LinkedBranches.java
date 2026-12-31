package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;

/**
 * Test roots joining two prospective children without adding the whole
 * Cartesian product to the DAG. Siblings built with the same pivot occur
 * close together. The shared index also permits joins across pivots.
 */
final class LinkedBranches {
    private static final int FANOUT = 6;
    private static final int MAX = 32768;
    private final ExpressionGraph graph;
    private final double[] target;
    private final BackwardChain.Builder builder;
    private final int anchor;
    private final Op[] operations;
    private final int[] heads;
    private final int[] previous;
    private final int[] left;
    private final int[] right;
    private final Op[] operation;
    private final double[] values;
    private final int shift;
    private int size;
    private boolean stopped;
    private int found;

    private LinkedBranches(ExpressionGraph graph, double[] target, Op[] operations,
                           BackwardChain.Builder builder, int capacity) {
        this.graph = graph;
        this.target = target;
        this.builder = builder;
        this.operations = operations;
        int pivot = 0;
        for (int i = 1; i < target.length; i++) {
            double t = Math.abs(target[i]);
            if (t > 0 && (target[pivot] == 0 || Math.abs(Math.log(t)) < Math.abs(Math.log(Math.abs(target[pivot]))))) {
                pivot = i;
            }
        }
        anchor = pivot;
        int n = Math.min(MAX, Integer.highestOneBit(Math.max(256, capacity)) << 1);
        shift = 32 - Integer.numberOfTrailingZeros(n);
        heads = new int[n];
        previous = new int[n + 1];
        left = new int[n + 1];
        right = new int[n + 1];
        operation = new Op[n + 1];
        values = new double[n + 1];
    }

    static int search(ExpressionGraph graph, double[] target, Op[] operations, int[] pivots, int end,
                      BackwardChain.Builder builder, StructureTrace trace) {
        if (target.length == 0 || operations.length == 0 || end == 0 || pivots.length == 0
                || !builder.spend(target.length)) return 0;
        var index = new LinkedBranches(graph, target, operations, builder, Math.min(MAX, end * 24));
        index.generate(pivots, end);
        if (trace != null) trace.virtualNodes += index.size;
        return index.found;
    }

    private boolean spend(int work) {
        if (!stopped && !builder.spend(work)) stopped = true;
        return !stopped;
    }

    private void generate(int[] pivots, int end) {
        for (int i = 0; i < end; i++) {
            if (!spend(1)) return;
            put(null, i, -1, graph.get(i).values[anchor]);
        }
        // A shared pivot can connect siblings far apart in the frontier.
        // Cover long spans for a small leading group before rotating through
        // all the other candidates in short blocks.
        int leading = Math.min(3, pivots.length);
        int span = Math.min(1024, end);
        for (int i = 0; i < leading && !stopped; i++) block(pivots[i], 0, span);
        for (int start = 0; start < end && !stopped; start += 96) {
            for (int i = 0; i < pivots.length && !stopped; i++) {
                int from = i < leading ? Math.max(start, span) : start;
                block(pivots[i], from, Math.min(end, start + 96));
            }
        }
    }

    private void block(int pivot, int start, int end) {
        double a = graph.get(pivot).values[anchor];
        for (int id = start; id < end; id++) {
            if (size == heads.length) stopped = true;
            if (stopped) return;
            if (graph.get(id).depth != 3) continue;
            if (!spend(6 * (1 + 6 * (1 + FANOUT)))) return;
            double b = graph.get(id).values[anchor];
            for (Op op : operations) {
                put(op, pivot, id, op.evaluate(a, b));
                if (op == SUBTRACT || op == DIVIDE) put(op, id, pivot, op.evaluate(b, a));
            }
        }
    }

    private int slot(double x) {
        // The hash is only a candidate generator. A rounded boundary can
        // miss a solution, but a bucket collision can never certify a root.
        int bits = (int) (Double.doubleToLongBits(x) >>> 35);
        return (bits * 0x9e3779b9) >>> shift;
    }

    private void put(Op op, int a, int b, double value) {
        if (stopped || size == heads.length || !Double.isFinite(value)) return;
        int id = ++size;
        left[id] = a;
        right[id] = b;
        operation[id] = op;
        values[id] = value;
        int bucket = slot(value);
        previous[id] = heads[bucket];
        heads[bucket] = id;
        if (op == null) return;
        double y = target[anchor];
        for (Op root : operations) {
            switch (root) {
                case ADD -> find(id, root, false, y - value);
                case MULTIPLY -> find(id, root, false, y / value);
                case SUBTRACT -> {
                    find(id, root, false, value - y);
                    find(id, root, true, y + value);
                }
                case DIVIDE -> {
                    find(id, root, false, value / y);
                    find(id, root, true, y * value);
                }
                default -> throw new IllegalArgumentException("expected a binary arithmetic operator");
            }
        }
    }

    private void find(int id, Op root, boolean reverse, double wanted) {
        if (stopped || !Double.isFinite(wanted)) return;
        int i = heads[slot(wanted)];
        for (int n = 0; i != 0 && n < FANOUT && !stopped; n++, i = previous[i]) {
            int a = reverse ? i : id, b = reverse ? id : i;
            if (!close(root.evaluate(values[a], values[b]), target[anchor])) continue;
            if (!spend(3 * target.length)) return;
            if (!matches(root, a, b)) continue;
            int first = build(a);
            if (first < 0 || stopped) continue;
            int second = build(b);
            if (second < 0 || !spend(target.length)) continue;
            if (builder.extend(root, first, second) >= 0) found++;
        }
    }

    private int build(int id) {
        if (operation[id] == null) return left[id];
        return spend(target.length) ? builder.extend(operation[id], left[id], right[id]) : -1;
    }

    private double value(int id, int row) {
        double a = graph.get(left[id]).values[row];
        return operation[id] == null ? a : operation[id].evaluate(a, graph.get(right[id]).values[row]);
    }

    private boolean matches(Op root, int a, int b) {
        for (int i = 0; i < target.length; i++) {
            double x = value(a, i), y = value(b, i);
            if (!Double.isFinite(x) || !Double.isFinite(y) || !close(root.evaluate(x, y), target[i])) return false;
        }
        return true;
    }

    private static boolean close(double actual, double expected) {
        return Double.isFinite(actual)
                && Math.abs(actual - expected) <= 1e-11 * Math.abs(expected) + 32 * Math.ulp(expected);
    }
}
