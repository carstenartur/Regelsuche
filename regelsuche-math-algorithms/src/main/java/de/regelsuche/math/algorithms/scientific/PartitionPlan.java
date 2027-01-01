package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** Best-first regression tree, exposing prefixes as ordinary piecewise scalar formulas. */
final class PartitionPlan {
    private static final Set<FormulaOperator> REQUIRED = Set.of(FormulaOperator.SIGN, FormulaOperator.ADD,
            FormulaOperator.SUBTRACT, FormulaOperator.MULTIPLY);
    private final Sample data;
    private final EquationSearchDeadline clock;
    private final PriorityQueue<Node> pending = new PriorityQueue<>(Comparator
            .comparingDouble((Node n) -> -n.gain).thenComparingInt(n -> n.serial));
    private int sequence;
    private int singletons;

    private PartitionPlan(Sample data, EquationSearchDeadline clock) {
        this.data = data;
        this.clock = clock;
    }

    private final class Node {
        final int serial = sequence++;
        final int depth;
        final double mean;
        int axis;
        double threshold;
        double gain = -1;
        int cut;
        Integer[] order;
        Node left;
        Node right;

        Node(Integer[] rows, int depth) {
            this.depth = depth;
            mean = Arrays.stream(rows).mapToDouble(i -> data.y()[i]).average().orElseThrow();
            if (rows.length == 1) singletons++;
            if (Arrays.stream(rows).allMatch(i -> data.y()[i] == mean)) return;
            for (int j = 0; j < data.x()[0].length && !clock.stopRequested(); j++) consider(rows, j);
            if (order != null) pending.add(this);
        }

        private void consider(Integer[] rows, int j) {
            double[][] x = data.x();
            Arrays.sort(rows, Comparator.comparingDouble(i -> x[i][j]));
            double sum = 0;
            int n = rows.length;
            for (int k = 1; k < n; k++) {
                sum += data.y()[rows[k - 1]] - mean;
                double a = x[rows[k - 1]][j], b = x[rows[k]][j];
                if (!(a < b)) continue;
                // Prefer balanced cuts on equal gain, including interactions with zero marginal gain.
                double score = sum * sum * (1.0 / k + 1.0 / (n - k));
                if (!Double.isFinite(score) || score < gain ||
                        (score == gain && Math.abs(2 * k - n) >= Math.abs(2 * cut - n))) continue;
                axis = j;
                gain = score;
                cut = k;
                double middle = a * 0.5 + b * 0.5;
                threshold = middle >= a && middle < b ? middle : a;
                order = rows.clone();
            }
        }

        void expand() {
            left = new Node(Arrays.copyOf(order, cut), depth + 1);
            right = new Node(Arrays.copyOfRange(order, cut, order.length), depth + 1);
            order = null;
        }

        ScientificFormula emit() {
            var pendingNodes = new java.util.ArrayDeque<Node>();
            var results = new java.util.IdentityHashMap<Node,ScientificFormula>();
            pendingNodes.push(this);
            while (!pendingNodes.isEmpty()) {
                var node = pendingNodes.peek();
                if (node.left == null) results.put(node,ScientificFormula.literal(node.mean));
                else if (!results.containsKey(node.left)) { pendingNodes.push(node.left); continue; }
                else if (!results.containsKey(node.right)) { pendingNodes.push(node.right); continue; }
                else results.put(node,ScientificFormula.split(ScientificFormula.input(node.axis),
                        ScientificFormula.literal(node.threshold),results.get(node.left),results.get(node.right)));
                pendingNodes.pop();
            }
            return results.get(this);
        }
    }

    static void run(Sample data, EquationSearchDeadline clock, FormulaLanguage language, int limit,
                    BiConsumer<String, ScientificFormula> retain) {
        if (!language.allowedOperators().containsAll(REQUIRED)) {
            SearchTrace.record("partition", "GRAMMAR", null, Double.NaN);
            return;
        }
        new PartitionPlan(data, clock).grow(limit, retain);
    }

    private void grow(int limit, BiConsumer<String, ScientificFormula> retain) {
        var root = new Node(IntStream.range(0, data.y().length).boxed().toArray(Integer[]::new), 0);
        // Each split expands to 15 operations, at most ten after sharing its selector.
        int max = data.y().length - 1;
        for (int i = 1; i <= max && !pending.isEmpty() && !clock.stopRequested(); i++) {
            var n = pending.remove();
            n.expand();
            SearchTrace.record("partition/" + i, "GAIN", null, n.gain);
            if (!pending.isEmpty() && i != max && i != limit / 10 && i != 102 && (i & (i + 1)) != 0) continue;
            var f = root.emit().shared();
            String stage = "partition/" + (i + 1);
            SearchTrace.record(stage, "SINGLETONS", f, singletons);
            SearchTrace.record(stage, "SHARED_OPS", f, f.directOperationCount());
            if (f.directOperationCount() > limit) {
                SearchTrace.record(stage, "OPERATION_LIMIT", f, limit);
                break;
            }
            if (!data.domain().accepts(f, limit)) SearchTrace.record(stage, "DOMAIN", f, Double.NaN);
            else retain.accept(stage, f);
        }
        if (!pending.isEmpty()) SearchTrace.record("partition", clock.stopRequested() ? "BUDGET" : "SIZE_LIMIT", null, pending.size());
    }
}
