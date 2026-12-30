package de.regelsuche.math.algorithms.scientific;

/**
 * Optional invocation-local observation. Contains no reference expressions.
 * A consumer can traverse the append-only graph after the answer is fixed.
 */
final class StructureTrace {
    static final int RANKED = 1;
    static final int CHOSEN = 2;
    static final int FINALIST = 4;
    ExpressionGraph graph;
    byte[] flags;
    int selected = -1;
    int reduced;
    int pairs;
    int phase;
    int rounds;
    int reached;
    int compared;
    int backward;
    int chains;
    int finalists;
    int sweeps;
    int firstFit = -1;
    int virtualNodes;
    int linkedFits;
    int scalarFits;
    boolean cutoff;
    long spent;
    long work;

    void start(ExpressionGraph nodes, int capacity) {
        graph = nodes;
        flags = new byte[capacity];
    }

    void mark(int id) {
        if (id < 0 || (flags[id] & FINALIST) != 0) return;
        flags[id] |= FINALIST;
        var node = graph.get(id);
        if (node.op != null) {
            mark(node.left);
            mark(node.right);
        }
    }
}
