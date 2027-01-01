package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Topological binary64 program. Identical subtrees share a slot; no algebraic reassociation. */
final class SharedFormula {
    record Slot(ScientificFormula.Op op, int left, int right, double literal) {}
    private final Map<Expr, Integer> index = new HashMap<>();
    private final List<Slot> code = new ArrayList<>();
    private int operations;

    private int intern(Expr e) {
        Integer known = index.get(e);
        if (known != null) return known;
        Slot slot;
        if (e instanceof VariableExpr v) {
            slot = new Slot(null, Integer.parseInt(v.name().substring(1)), -1, 0);
        } else {
            var fn = (FunctionExpr) e;
            if (ScientificFormula.isLiteral(fn)) {
                slot = new Slot(null, -1, -1, ScientificFormula.literalValue(fn));
            } else {
                int a = intern(fn.argument());
                int b = fn.arguments().size() == 1 ? a : intern(fn.arguments().get(1));
                slot = new Slot(ScientificFormula.operation(fn), a, b, 0);
                operations++;
            }
        }
        int id = code.size();
        index.put(e, id);
        code.add(slot);
        return id;
    }

    static SharedFormula compile(ScientificFormula f) {
        if (f.portableTree().isEmpty() || f.depth() > 128 || f.operationCount() > 8192)
            throw new IllegalArgumentException("Expected a bounded portable expression");
        var program = new SharedFormula();
        program.intern(f.tree());
        return program;
    }

    int width() { return code.stream().filter(s -> s.op == null).mapToInt(s -> s.left + 1).max().orElse(0); }
    List<Slot> slots() { return List.copyOf(code); }
    int nodes() { return code.size(); }
    int operations() { return operations; }

    String source() { return source("", Map.of(), new java.util.BitSet()); }

    String source(String definitions, Map<Integer, String> calls, java.util.BitSet fused) {
        var out = new StringBuilder("search replay : Search := by\n  budget 37000\n");
        if (operations > 1024) out.append("  limit ").append(operations).append('\n');
        out.append(definitions);
        for (int i = 0; i < code.size(); i++) {
            if (fused.get(i)) continue;
            var s = code.get(i);
            out.append("  let t").append(i).append(" : Real := ");
            if (calls.containsKey(i)) {
                out.append(calls.get(i));
            } else if (s.op == null) {
                if (s.left >= 0) out.append('x').append(s.left);
                else out.append("f64_").append(Long.toHexString(Double.doubleToRawLongBits(s.literal)));
            } else if (s.op.symbol.equals(s.op.key)) {
                out.append(s.op.key).append("(t").append(s.left).append(')');
            } else {
                out.append('t').append(s.left).append(' ').append(s.op == ScientificFormula.Op.POWER ? "^" : s.op.symbol)
                        .append(" t").append(s.right);
            }
            out.append('\n');
        }
        return out.append("  offer t").append(code.size() - 1).append('\n').toString();
    }

    double evaluate(double[] row) {
        double[] slots = new double[code.size()];
        for (int i = 0; i < slots.length; i++) {
            var step = code.get(i);
            if (step.op == null) slots[i] = step.left < 0 ? step.literal : row[step.left];
            else slots[i] = step.op.evaluate(slots[step.left], slots[step.right]);
        }
        return slots[slots.length - 1];
    }
}
