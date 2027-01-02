package de.regelsuche.math.algorithms.scientific;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;

/** Preserve formula identity across archives, adaptive bases and region compression. */
final class ScriptGraphs {
    private static final int DEPTH = 256;
    private static final int NODES = 500_000;
    private ScriptGraphs() {}

    static final class Writer {
        private final DataOutputStream out;
        private final IdentityHashMap<ScientificFormula,Integer> ids = new IdentityHashMap<>();
        private int nodes;
        Writer(DataOutputStream out) { this.out = out; }

        // An add command builds a fresh parent over two possibly shared evaluators.
        // Flattening it would change the direct cost and the compression tie-break.
        void addition(ScientificFormula f) throws IOException {
            if (++nodes > NODES || ids.put(f, ids.size()) != null) throw new IOException("Unexpected addition");
        }

        void formula(ScientificFormula f) throws IOException { write(f, 0); }

        private void write(ScientificFormula f, int depth) throws IOException {
            if (f == null) { out.writeInt(-1); return; }
            var old = ids.get(f);
            if (old != null) { out.writeInt(old); return; }
            if (depth > DEPTH || ++nodes > NODES) throw new IOException("Formula limit");
            if (f.portableTree().isEmpty()) throw new IOException("Native evaluator requires an in-memory checkpoint");
            out.writeInt(ids.size());
            ids.put(f, ids.size());
            out.writeInt(f.directOperationCount());
            out.writeBoolean(f.split != null);
            if (f.split == null) {
                var graph = SharedFormula.compile(f);
                if (f.directOperationCount() != f.boundedOperationCount() && f.directOperationCount() != graph.operations())
                    throw new IOException("Mixed native costs require an in-memory checkpoint");
                var slots = graph.slots();
                if (slots.size() > NODES - nodes) throw new IOException("Graph limit");
                nodes += slots.size();
                out.writeInt(slots.size());
                for (var s : slots) {
                    out.writeUTF(s.op() == null ? "" : s.op().name());
                    out.writeInt(s.left());
                    out.writeInt(s.right());
                    out.writeLong(s.literalBits());
                }
            } else {
                write(f.split.input(), depth + 1);
                write(f.split.boundary(), depth + 1);
                write(f.split.low(), depth + 1);
                write(f.split.high(), depth + 1);
            }
            out.writeBoolean(f.definitionSource() != null);
            if (f.definitionSource() != null) out.writeUTF(f.definitionSource());
        }
    }

    static final class Reader {
        private final DataInputStream in;
        private final int width;
        private final ArrayList<ScientificFormula> formulas = new ArrayList<>();
        private int nodes;
        Reader(DataInputStream in, int width) { this.in = in; this.width = width; }

        ScientificFormula addition(ScientificFormula a, ScientificFormula b) throws IOException {
            if (++nodes > NODES) throw new IOException("Formula limit");
            var sum = a.add(b);
            formulas.add(sum);
            return sum;
        }

        ScientificFormula formula() throws IOException { return required(0); }
        ScientificFormula optional() throws IOException { return read(0); }

        private ScientificFormula required(int depth) throws IOException {
            var f = read(depth);
            if (f == null) throw new IOException("Missing expression");
            return f;
        }

        private ScientificFormula read(int depth) throws IOException {
            int id = in.readInt();
            if (id == -1) return null;
            if (id < 0 || id > formulas.size() || depth > DEPTH) throw new IOException("Formula reference");
            if (id < formulas.size()) {
                var existing = formulas.get(id);
                if (existing == null) throw new IOException("Cyclic expression");
                return existing;
            }
            if (++nodes > NODES) throw new IOException("Formula limit");
            formulas.add(null);
            int direct = in.readInt();
            int child = depth + 1;
            var f = in.readBoolean() ? ScientificFormula.split(required(child), required(child),
                    required(child), required(child)) : graph();
            if (f.directOperationCount() != direct) f = f.shared();
            if (f.directOperationCount() != direct) throw new IOException("Unrepresentable direct cost");
            if (in.readBoolean()) f = f.withDefinitions(in.readUTF());
            formulas.set(id, f);
            return f;
        }

        private ScientificFormula graph() throws IOException {
            int count = in.readInt();
            if (count < 1 || count > NODES - nodes) throw new IOException("Graph limit");
            nodes += count;
            var slots = new ArrayList<ScientificFormula>(count);
            for (int i = 0; i < count; i++) {
                String name = in.readUTF();
                int left = in.readInt();
                int right = in.readInt();
                long bits = in.readLong();
                if (name.isEmpty()) {
                    if (left < -1 || left >= width) throw new IOException("Column outside data");
                    slots.add(left == -1 ? ScientificFormula.literal(Double.longBitsToDouble(bits)) : ScientificFormula.input(left));
                } else {
                    var op = ScientificFormula.Op.valueOf(name);
                    var a = slots.get(left);
                    slots.add(op.key.equals(op.symbol) ? a.unary(op) : a.binary(op, slots.get(right)));
                }
            }
            return slots.getLast();
        }
    }
}
