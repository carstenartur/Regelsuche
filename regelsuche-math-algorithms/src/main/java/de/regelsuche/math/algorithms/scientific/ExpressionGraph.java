package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.Op.*;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;

/**
 * Append-only, topologically ordered value graph. A node stores one vector
 * even if many other nodes use it. Only a finalist needs a portable syntax tree.
 * Keys are checked exactly. Agreement on a sample never defines an identity.
 */
final class ExpressionGraph {
    static final class Node {
        final Op op;
        final int left;
        final int right;
        final int size;
        final int depth;
        final int variables;
        final double[] values;
        final double literal;
        private ScientificFormula materialized;

        Node(Op op, int left, int right, int size, int depth, int variables, double[] values, double literal) {
            this.op = op;
            this.left = left;
            this.right = right;
            this.size = size;
            this.depth = depth;
            this.variables = variables;
            this.values = values;
            this.literal = literal;
        }
    }

    private final Node[] nodes;
    private final int[] index;
    private final int maxNodes;
    private final int maxDepth;
    private final FormulaLanguage language;
    private int size;
    private int duplicates;

    ExpressionGraph(int capacity, EquationCandidateBudget budget, FormulaLanguage language) {
        this.language = language;
        nodes = new Node[capacity];
        index = new int[Integer.highestOneBit(Math.max(1, capacity - 1)) * 4];
        maxNodes = Math.min(256, budget.maxNodes());
        maxDepth = Math.min(32, budget.maxDepth());
    }

    int size() { return size; }
    int duplicates() { return duplicates; }
    Node get(int i) { return nodes[i]; }

    int leaf(int column, double value, double[] vector) {
        if (size == nodes.length) return -1;
        nodes[size] = new Node(null, column, -1, 1, 1, column < 0 ? 0 : 1 << column, vector, value);
        return size++;
    }

    private boolean number(int id, double value) {
        return nodes[id].op == null && nodes[id].variables == 0 && nodes[id].literal == value;
    }

    private int duplicate(int id) {
        duplicates++;
        return id;
    }

    /** Return a previous ID for proven identities, and -1 for an invalid extension. */
    int intern(Op op, int a, int b) {
        if (size == nodes.length || a < 0 || !language.allows(GraphSearch.operator(op))) return -1;
        if (b < 0) return internCanonical(op, a, b);
        if (op == ADD || op == MULTIPLY) {
            if (b < a) { int tmp = a; a = b; b = tmp; }
            double neutral = op == ADD ? 0 : 1;
            if (number(b, neutral)) return duplicate(a);
            if (number(a, neutral)) return duplicate(b);
        }
        if ((op == DIVIDE && number(b, 1)) || (op == SUBTRACT && number(b, 0))) return duplicate(a);
        return internSigned(op, a, b);
    }

    private int internSigned(Op op, int a, int b) {
        // Negation cannot introduce a pole. Avoid x/x, log(exp(x)) and
        // other rewrites that might erase a domain restriction or overflow.
        if (op == SUBTRACT && number(a, 0) && nodes[b].op == SUBTRACT) {
            int left = nodes[b].left;
            if (number(left, 0)) return duplicate(nodes[b].right);
            a = nodes[b].right;
            b = left;
        }
        if (op == ADD && nodes[b].op == SUBTRACT && number(nodes[b].left, 0)
                && language.allows(FormulaOperator.SUBTRACT)) {
            op = SUBTRACT;
            b = nodes[b].right;
        }
        return internCanonical(op, a, b);
    }

    private int internCanonical(Op op, int a, int b) {
        Node x = nodes[a], y = b < 0 ? null : nodes[b];
        int variables = x.variables | (y == null ? 0 : y.variables);
        int count = 1 + x.size + (y == null ? 0 : y.size);
        int depth = 1 + Math.max(x.depth, y == null ? 0 : y.depth);
        if (variables == 0 || count > maxNodes || depth - 1 > maxDepth) return -1;
        int hash = ((op.ordinal() * 32771 + a) * 65537 + b) * 0x9e3779b9;
        int slot = (hash ^ (hash >>> 16)) & (index.length - 1);
        while (index[slot] != 0) {
            int id = index[slot] - 1;
            Node n = nodes[id];
            if (n.op == op && n.left == a && n.right == b) return duplicate(id);
            slot = (slot + 1) & (index.length - 1);
        }
        double[] values = new double[x.values.length];
        for (int i = 0; i < values.length; i++) {
            double v = op.evaluate(x.values[i], y == null ? 0 : y.values[i]);
            if (!Double.isFinite(v)) return -1;
            values[i] = v;
        }
        nodes[size] = new Node(op, a, b, count, depth, variables, values, Double.NaN);
        index[slot] = size + 1;
        return size++;
    }

    ScientificFormula formula(int id) {
        Node node = nodes[id];
        if (node.materialized == null) {
            if (node.op == null) {
                node.materialized = node.left < 0 ? ScientificFormula.literal(node.literal)
                        : ScientificFormula.input(node.left);
            } else {
                var left = formula(node.left);
                node.materialized = node.right < 0 ? left.unary(node.op) : left.binary(node.op, formula(node.right));
            }
        }
        return node.materialized;
    }

    int shared(int root) {
        int[] parents = new int[root + 1];
        parents[root] = 1;
        int count = 0;
        for (int i = root; i >= 0; i--) {
            Node n = nodes[i];
            if (parents[i] == 0 || n.op == null) continue;
            if (parents[i] > 1) count++;
            parents[n.left]++;
            if (n.right >= 0) parents[n.right]++;
        }
        return count;
    }
}
