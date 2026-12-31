package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;
import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Index short expressions at a single training coordinate. A table hit
 * must survive all screening rows before it can create graph nodes.
 */
final class ScalarJoin {
    private static final int LIMIT = 1 << 17;
    private static final class Table {
        final double[] value = new double[LIMIT];
        final int[] heads = new int[LIMIT * 2];
        final int[] link = new int[LIMIT];
        final int[] left = new int[LIMIT];
        final int[] right = new int[LIMIT];
        final Op[] operator = new Op[LIMIT];
        // A nonzero generation separates calls without a full-table clear.
        private static final int LOW = (LIMIT << 1) - 1;
        private int generation;

        void clear() {
            generation += LIMIT << 1;
            if (generation == 0) {
                Arrays.fill(heads, 0);
                generation = LIMIT << 1;
            }
        }

        int head(int bucket) {
            int v = heads[bucket];
            return (v & ~LOW) == generation ? v & LOW : 0;
        }
    }

    // Do not pin a large buffer to every thread in a caller's executor.
    // Tables contain primitives and enum references only, never training arrays.
    private static final AtomicReferenceArray<Table> FREE = new AtomicReferenceArray<>(4);

    private static Table acquire() {
        for (int i = 0; i < FREE.length(); i++) {
            var table = FREE.getAndSet(i, null);
            if (table != null) return table;
        }
        return new Table();
    }

    private static void release(Table table) {
        for (int i = 0; i < FREE.length(); i++) {
            if (FREE.compareAndSet(i, null, table)) return;
        }
    }

    private final Table t = acquire();
    private final ExpressionGraph graph;
    private final double[] target;
    private final Op[] roots;
    private final BackwardChain.Builder builder;
    private final int anchor;
    private final int base;
    private int size;
    private boolean stop;
    private int pending;
    private int bound;

    private ScalarJoin(ExpressionGraph graph, double[] target, Op[] roots, BackwardChain.Builder builder) {
        this.graph = graph;
        this.target = target;
        this.roots = roots;
        this.builder = builder;
        base = size = graph.size();
        t.clear();
        int a = 0;
        for (int i = 1; i < target.length; i++) {
            double q = Math.abs(target[i]);
            if (q > 0 && (target[a] == 0 || Math.abs(Math.getExponent(q)) < Math.abs(Math.getExponent(target[a])))) a = i;
        }
        anchor = a;
    }

    static void search(ExpressionGraph graph, double[] target, Op[] roots, Op[] unary, int d,
                       BackwardChain.Builder builder, StructureTrace trace) {
        if (target.length == 0 || roots.length == 0 || !builder.spend(target.length + graph.size())) return;
        var index = new ScalarJoin(graph, target, roots, builder);
        try {
            index.enumerate(d, unary);
            if (trace != null) trace.virtualNodes += index.size - index.base;
        } finally {
            release(index.t);
        }
    }

    // Pay in advance for blocks, including every inspected collision.
    private boolean work(int charge) {
        if (stop) return false;
        if (pending < charge) {
            int n = Math.max(256, charge);
            if (!builder.spend(n)) {
                n = charge - pending;
                if (!builder.spend(n)) {
                    stop = true;
                    return false;
                }
            }
            pending += n;
        }
        pending -= charge;
        return true;
    }

    private int indexAxes(int d, int[] axes) {
        int k = 0;
        for (int i = 0; i < base; i++) {
            var v = graph.get(i);
            t.value[i] = v.values[anchor];
            if (v.variables != 0) insert(i);
            if (i < d || v.op != null && v.right < 0) axes[k++] = i;
        }
        return k;
    }

    private void enumerate(int d, Op[] unary) {
        int[] axes = new int[base];
        int k = indexAxes(d, axes);
        bound = Math.min(LIMIT, 24576);
        for (int i = d + 4; i < base && !stop; i++) {
            for (Op op : unary) offer(op, i, -1);
            for (int j = 0; j < d; j++) pair(i, j);
        }
        int stems = size;
        for (int i = d; i < k && !stop; i++) {
            for (int j = d; j <= i && !stop; j++) pair(axes[i], axes[j]);
        }
        int layer = size;
        bound = LIMIT;
        for (int i = base; i < stems && !stop; i++) {
            for (Op op : unary) offer(op, i, -1);
        }
        combineStems(axes, k, stems);
        for (int i = stems; i < layer && !stop; i++) {
            for (int j = 0; j < k && !stop; j++) pair(axes[j], i);
        }
    }

    private void combineStems(int[] axes, int k, int stems) {
        // Alternate directions by operator across all pivots rather than
        // consuming the whole frontier for the highest ranked coordinate.
        for (Op op : roots) {
            for (int start = base; start < stems && !stop; start += 32) {
                for (int j = 0; j < k && !stop; j++) {
                    int a = axes[j];
                    for (int i = start; i < Math.min(stems, start + 32) && !stop; i++) {
                        offer(op, a, i);
                        if (op == SUBTRACT || op == DIVIDE) offer(op, i, a);
                    }
                }
            }
        }
    }

    private void pair(int a, int b) {
        for (Op op : roots) {
            offer(op, a, b);
            if ((op == DIVIDE || op == SUBTRACT) && a != b) offer(op, b, a);
        }
    }

    private static int hash(double a) {
        return ((int) (Double.doubleToLongBits(a) >>> 33) * 0x9e3779b9) >>> 14;
    }

    private void insert(int i) {
        int h = hash(t.value[i]);
        t.link[i] = t.head(h);
        t.heads[h] = t.generation | (i + 1);
    }

    private void offer(Op op, int a, int b) {
        if (size >= bound || !work(7)) return;
        double v = op.evaluate(t.value[a], b < 0 ? 0 : t.value[b]);
        if (!Double.isFinite(v)) return;
        int i = size++;
        t.value[i] = v;
        t.left[i] = a;
        t.right[i] = b;
        t.operator[i] = op;
        insert(i);
        double y = target[anchor];
        for (Op root : roots) {
            if (stop) return;
            switch (root) {
                case ADD -> find(i, root, false, y - v);
                case MULTIPLY -> find(i, root, false, y / v);
                case SUBTRACT -> {
                    find(i, root, false, v - y);
                    find(i, root, true, y + v);
                }
                case DIVIDE -> {
                    find(i, root, false, v / y);
                    find(i, root, true, y * v);
                }
                default -> throw new IllegalArgumentException();
            }
        }
        if (size == LIMIT) stop = true;
    }

    private void find(int a, Op root, boolean reverse, double wanted) {
        if (!Double.isFinite(wanted)) return;
        int id = t.head(hash(wanted)) - 1;
        for (int j = 0; id >= 0 && j < 5; j++, id = t.link[id] - 1) {
            if (!work(1)) return;
            int x = reverse ? id : a, y = reverse ? a : id;
            if (!close(root.evaluate(t.value[x], t.value[y]), target[anchor])) continue;
            if (!work(7 * target.length)) return;
            if (!valid(x, y, root)) continue;
            int left = commit(x), right = commit(y);
            if (left < 0 || right < 0 || !work(target.length)) return;
            builder.extend(root, left, right);
            // A screening match can still fail the grammar, size bound
            // or fitting rows. The caller alone knows if a fit survived.
            if (!builder.spend(0)) stop = true;
            if (stop) return;
        }
    }

    private int commit(int id) {
        if (id < base) return id;
        int a = commit(t.left[id]);
        int b = t.right[id] < 0 ? -1 : commit(t.right[id]);
        if (a < 0 || (b < 0 && t.right[id] >= 0) || !work(target.length)) return -1;
        return builder.extend(t.operator[id], a, b);
    }

    private double eval(int i, int row) {
        if (i < base) return graph.get(i).values[row];
        return t.operator[i].evaluate(eval(t.left[i], row), t.right[i] < 0 ? 0 : eval(t.right[i], row));
    }

    private boolean valid(int a, int b, Op root) {
        for (int i = 0; i < target.length; i++) {
            if (!close(root.evaluate(eval(a, i), eval(b, i)), target[i])) return false;
        }
        return true;
    }

    private static boolean close(double a, double b) {
        return Double.isFinite(a) && Math.abs(a - b) <= 1e-11 * Math.abs(b) + 32 * Math.ulp(b);
    }
}
