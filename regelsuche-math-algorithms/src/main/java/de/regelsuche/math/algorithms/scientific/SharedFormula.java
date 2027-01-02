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
    record Slot(ScientificFormula.Op op, int left, int right, long literalBits) {
        double literal() { return Double.longBitsToDouble(literalBits); }
    }
    private final List<Slot> code = new ArrayList<>();
    private int operations;

    /** Postorder by object identity first. Only flat slots are hashed structurally. */
    static SharedFormula compile(ScientificFormula f) {
        if (f.portableTree().isEmpty()) throw new IllegalArgumentException("Expected a portable expression");
        return compile(f.tree());
    }

    static SharedFormula compile(Expr root) {
        var program = new SharedFormula();
        var ids = new java.util.IdentityHashMap<Expr,Integer>();
        var intern = new HashMap<Slot,Integer>();
        var stack = new java.util.ArrayDeque<Expr>();
        stack.push(root);
        while (!stack.isEmpty()) {
            Expr node = stack.peek();
            if (ids.containsKey(node)) {
                stack.pop();
                continue;
            }
            Slot slot = readySlot(node,ids,stack);
            if (slot == null) continue;
            int id = intern.computeIfAbsent(slot,k -> {
                if (k.op != null) program.operations++;
                program.code.add(k);
                return program.code.size()-1;
            });
            ids.put(stack.pop(),id);
        }
        return program;
    }

    /** Schedule the first missing operand, otherwise return a complete slot. */
    private static Slot readySlot(Expr node, Map<Expr,Integer> ids, java.util.Deque<Expr> stack) {
        if (node instanceof VariableExpr v) {
            if (!v.name().matches("x(0|[1-9][0-9]*)")) throw new IllegalArgumentException("Unknown input");
            int index = Integer.parseInt(v.name().substring(1));
            if (index == Integer.MAX_VALUE) throw new IllegalArgumentException("Input width exceeds int range");
            return new Slot(null,index,-1,0);
        }
        if (!(node instanceof FunctionExpr fn)) throw new IllegalArgumentException("Unsupported node");
        if (ScientificFormula.isLiteral(fn)) {
            double value = ScientificFormula.literalValue(fn);
            if (!ScientificFormula.literalTree(value).equals(fn)) throw new IllegalArgumentException("Malformed literal");
            return new Slot(null,-1,-1,Double.doubleToRawLongBits(value));
        }
        var op = ScientificFormula.operation(fn);
        int arity = op.symbol.equals(op.key) ? 1 : 2;
        if (!op.key.equals(fn.name()) || fn.arguments().size() != arity)
            throw new IllegalArgumentException("Malformed operation");
        var left = fn.argument();
        var right = fn.arguments().get(arity-1);
        if (!ids.containsKey(left)) stack.push(left);
        else if (!ids.containsKey(right)) stack.push(right);
        else return new Slot(op,ids.get(left),ids.get(right),0);
        return null;
    }

    ScientificFormula substitute(ScientificFormula[] inputs) {
        var values = new ScientificFormula[code.size()];
        for (int i = 0; i < values.length; i++) {
            var s = code.get(i);
            if (s.op == null) values[i] = s.left < 0 ? ScientificFormula.literal(s.literal()) : inputs[s.left];
            else values[i] = s.op.symbol.equals(s.op.key) ? values[s.left].unary(s.op)
                    : values[s.left].binary(s.op,values[s.right]);
        }
        return values[values.length-1];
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
                else out.append("f64_").append(Long.toHexString(s.literalBits));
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
            if (step.op == null) slots[i] = step.left < 0 ? step.literal() : row[step.left];
            else slots[i] = step.op.evaluate(slots[step.left], slots[step.right]);
        }
        return slots[slots.length - 1];
    }
}
